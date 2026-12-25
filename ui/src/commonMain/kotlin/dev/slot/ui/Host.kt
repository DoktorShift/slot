package dev.slot.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import dev.slot.core.model.Spot
import dev.slot.core.platform.PickedFile

enum class Pick { App, Picture, Key, Recovery }

/** Where a file with secrets went. [place] lets slot find it again, where the system allows that. */
class Kept(val spot: Spot, val place: String? = null)

/** What the surrounding system does for slot: file dialogs, links, sharing, notifications. */
interface Host {
    val version: String

    /** Phones share through the system sheet; elsewhere slot copies the link. */
    val hasShareSheet: Boolean

    suspend fun pick(what: Pick, several: Boolean = false): List<PickedFile>

    /** Lets the person choose where to save. False when they cancelled. */
    suspend fun save(name: String, bytes: ByteArray): Boolean

    /**
     * Like [save], for a file that holds secrets: says where it went, or null when the person cancelled. A project folder is refused with
     * [Spot.Project] before anything is written, because what lies there ends up in public sooner or later. [near] is where to begin looking.
     */
    suspend fun keep(name: String, bytes: ByteArray, near: Spot = Spot.Unknown): Kept? = if (save(name, bytes)) Kept(Spot.Unknown) else null

    /** What a person would call the place of this kind that is at hand, such as "iCloud Drive". [keep] starts there. */
    suspend fun near(spot: Spot): String? = null

    /** What a kept file holds now. Null when it isn't there or slot may no longer look. */
    suspend fun kept(place: String): ByteArray? = null

    /** Replaces a kept file where it lies. */
    suspend fun renew(place: String, bytes: ByteArray): Boolean = false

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

/** The largest picture of the person's own, in pixels. More than any phone's camera makes by itself. */
const val OWN_PIXELS = 100_000_000L

/** The largest picture from elsewhere. A small file can unfold into a picture that fills all memory, so its size is read first. */
const val STRANGE_PIXELS = 16_000_000L

/** Decodes any picture the platform understands. Null for one with more than [most] pixels, which is never unfolded. */
expect fun decodePicture(bytes: ByteArray, most: Long = OWN_PIXELS): ImageBitmap?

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
