package dev.slot.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import dev.slot.core.platform.PickedFile

enum class Pick { App, Picture, Key, Recovery }

/** What the surrounding system does for slot: file dialogs, links, sharing, notifications. */
interface Host {
    val version: String

    /** Phones share through the system sheet; elsewhere slot copies the link. */
    val hasShareSheet: Boolean

    suspend fun pick(what: Pick, several: Boolean = false): List<PickedFile>

    /** Lets the person choose where to save. False when they cancelled. */
    suspend fun save(name: String, bytes: ByteArray): Boolean

    /** False when nothing on this device can open it. */
    fun open(url: String): Boolean
    fun share(text: String)

    /** Copies text. [secret] text is kept out of clipboard histories where the system allows it. */
    fun copy(text: String, secret: Boolean = false)

    /** The clipboard's text, read only when the person presses Paste. */
    suspend fun paste(): String?

    /** Opens BuhoGO's receive screen where it is installed, otherwise the place to get it. */
    fun openBuhoGo() { open(BuhoGo.WEB) }
    fun notify(title: String)

    /** True where slot goes on looking after its window was closed. */
    val carriesOn: Boolean get() = false
    fun locale(): String
}

/** Decodes any picture the platform understands. */
expect fun decodePicture(bytes: ByteArray): ImageBitmap?

/** Accepts files dropped onto the window. Does nothing where that isn't possible. */
@Composable
expect fun Modifier.fileDrop(onHover: (Boolean) -> Unit, onFiles: (List<PickedFile>) -> Unit): Modifier

expect fun formatDate(epochSeconds: Long, locale: String): String

/**
 * The system's own back gesture or button. [onPreview] gets how far the gesture is, where the system tells, and [onCancel] is called when
 * it was called off. [onBack] says whether there is still somewhere to go back to.
 */
@Composable
expect fun BackPress(enabled: Boolean, onPreview: suspend (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Boolean)

/** True when the person asked their system for less motion. */
@Composable
expect fun systemCalm(): Boolean

/** Room for window buttons that float over the content. */
@Composable
expect fun titleBarHeight(): androidx.compose.ui.unit.Dp
