package dev.slot.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog as ModalWindow
import dev.slot.core.io.readAll
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.model.StoredFile
import dev.slot.core.publish.Slot
import dev.slot.core.qr.QrCode
import dev.slot.ui.res.*
import io.ktor.client.request.get
import dev.slot.core.net.fetch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val LocalSlot = staticCompositionLocalOf<Slot> { error("no slot") }
val LocalHost = staticCompositionLocalOf<Host> { error("no host") }

@Composable fun s(r: StringResource) = stringResource(r)
@Composable fun s(r: StringResource, vararg a: Any) = stringResource(r, *a)

// Text

@Composable
fun Title(text: String, modifier: Modifier = Modifier, large: Boolean = false, align: TextAlign = TextAlign.Start) = Text(
    text, modifier.semantics { heading() }, textAlign = align, overflow = TextOverflow.Ellipsis, maxLines = 4,
    style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
)

@Composable
fun Lead(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) =
    Text(text, modifier.widthIn(max = 560.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, align: TextAlign = TextAlign.Start) =
    Text(text, modifier.widthIn(max = 560.dp), style = MaterialTheme.typography.bodySmall, color = color, textAlign = align)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

// Actions. One filled button per screen; everything else is quieter.

/** True inside [Actions] on a phone, where buttons take the whole width and stand below each other. */
private val LocalStretch = compositionLocalOf { false }

/** The buttons that belong together: side by side where there is room, full width on a phone. */
@Composable
fun Actions(modifier: Modifier = Modifier, centered: Boolean = false, content: @Composable () -> Unit) {
    if (LocalCompact.current) CompositionLocalProvider(LocalStretch provides true) {
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { content() }
    } else FlowRow(
        modifier.then(if (centered) Modifier.fillMaxWidth() else Modifier), Arrangement.spacedBy(10.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start), Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun Modifier.stretch() = if (LocalStretch.current) fillMaxWidth() else this

/** True in the bar at the top of a wide page, where buttons are as flat as the bar allows. */
val LocalToolbar = compositionLocalOf { false }

/** A thumb needs more room than a pointer. */
@Composable
private fun tall(phone: Dp, wide: Dp) = if (LocalToolbar.current) 40.dp else if (LocalCompact.current) phone else wide

@Composable
fun Primary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null, danger: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Button(
        onClick = { if (!busy) onClick() }, shapes = ButtonDefaults.shapes(), enabled = enabled, modifier = modifier.stretch().heightIn(min = tall(56.dp, 48.dp)),
        colors = if (danger) ButtonDefaults.buttonColors(c.error, c.onError) else ButtonDefaults.buttonColors(),
        contentPadding = if (LocalToolbar.current) PaddingValues(horizontal = 18.dp, vertical = 8.dp) else PaddingValues(horizontal = 26.dp, vertical = 12.dp),
    ) {
        if (busy) { LoadingIndicator(Modifier.size(26.dp), color = if (danger) c.onError else c.onPrimary); Spacer(Modifier.width(10.dp)) }
        else if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun Secondary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, busy: Boolean = false) {
    Button(
        { if (!busy) onClick() }, shapes = ButtonDefaults.shapes(), enabled = enabled, modifier = modifier.stretch().heightIn(min = tall(52.dp, 48.dp)), elevation = null,
        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer),
        contentPadding = PaddingValues(horizontal = if (LocalToolbar.current) 14.dp else 18.dp, vertical = 8.dp),
    ) {
        if (busy) { LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onSecondaryContainer); Spacer(Modifier.width(9.dp)) }
        else if (icon != null) { Icon(icon, null, Modifier.size(19.dp)); Spacer(Modifier.width(9.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** For a quiet button that stands under text: its words start where the text starts. */
val Flush = Modifier.offset(x = (-12).dp)

class Item(val text: String, val icon: ImageVector? = null, val danger: Boolean = false, val onClick: () -> Unit)

/** An icon that does something. With a pointer it says what, before one has to try. */
@Composable
fun IconAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 22.dp, onClick: () -> Unit) {
    val button: @Composable () -> Unit = { IconButton(onClick, modifier) { Icon(icon, label, Modifier.size(size)) } }
    if (LocalCompact.current) button()
    else TooltipBox(TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below), { PlainTooltip { Text(label, style = MaterialTheme.typography.labelMedium) } }, rememberTooltipState(), content = button)
}

/** What one does most with a thing, right below its name: a picture with a word, in equal parts. */
@Composable
fun Shortcuts(items: List<Item>) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val c = MaterialTheme.colorScheme
    // With large letters two stand beside each other, so that no word is cut.
    for (row in items.chunked(if (LocalDensity.current.fontScale > 1.2f) 2 else 4)) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
        for (i in row) Surface(i.onClick, Modifier.weight(1f).fillMaxHeight().heightIn(min = 68.dp), shape = MaterialTheme.shapes.medium, color = c.secondaryContainer, contentColor = c.onSecondaryContainer) {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 11.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                i.icon?.let { Icon(it, null, Modifier.size(22.dp)) }
                Text(i.text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What is needed now and then, out of the way behind three dots. */
@Composable
fun More(items: List<Item>) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(Icons.More, s(Res.string.more)) { open = true }
        DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.medium, containerColor = LocalExtra.current.sheet) {
            for (i in items) {
                val color = if (i.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    { Text(i.text, style = MaterialTheme.typography.bodyLarge) }, { open = false; i.onClick() }, Modifier.heightIn(min = 48.dp),
                    leadingIcon = i.icon?.let { { Icon(it, null, Modifier.size(20.dp)) } }, colors = MenuDefaults.itemColors(textColor = color, leadingIconColor = color),
                )
            }
        }
    }
}

@Composable
fun Quiet(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, color: Color = Color.Unspecified) =
    TextButton(
        onClick, modifier.stretch().heightIn(min = 48.dp), enabled, contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = if (color != Color.Unspecified) color else if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }

// Surfaces

/** A sheet of paper for one thing that has to stand on its own, such as a code to scan. Lists use [Group]. */
@Composable
fun Card(modifier: Modifier = Modifier, color: Color = LocalExtra.current.sheet, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier, shape = MaterialTheme.shapes.large, color = color, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(padding).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()), content = content)
    }

private val Between = RoundedCornerShape(5.dp)

/** Rows that belong together. Their outer corners are round, and a narrow gap parts them. */
@Composable
fun Group(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
    title?.let { Text(it, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large), Arrangement.spacedBy(2.dp), content = content)
}

/** A row in a [Group] that holds something of its own. */
@Composable
fun Cell(modifier: Modifier = Modifier, color: Color = LocalExtra.current.sheet, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth(), Between, color, MaterialTheme.colorScheme.onSurface) { Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), content = content) }

enum class Tone { Neutral, Good, Warn, Bad }

/** A stop on the rope: filled when something has been reached, an open ring when it is still ahead. The same mark stands for every state in slot. */
@Composable
fun Mark(tone: Tone, size: Dp = 9.dp) {
    val x = LocalExtra.current
    if (tone == Tone.Neutral) Box(Modifier.size(size).border(size / 4.5f, x.ropeShade, CircleShape))
    else Box(Modifier.size(size).background(when (tone) { Tone.Good -> x.good; Tone.Warn -> x.warn; else -> MaterialTheme.colorScheme.error }, CircleShape))
}

/** A state in words, with its mark in front. */
@Composable
fun Status(text: String, tone: Tone, modifier: Modifier = Modifier) = Row(modifier, Arrangement.spacedBy(8.dp)) {
    // Centred on the small letters of the first line.
    val up = with(LocalDensity.current) { 4.5.sp.roundToPx() }
    Box(Modifier.alignBy { it.measuredHeight / 2 + up }) { Mark(tone) }
    Text(
        text, Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        color = when (tone) { Tone.Good -> LocalExtra.current.good; Tone.Warn -> LocalExtra.current.warn; Tone.Bad -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant },
    )
}

@Composable
fun Banner(tone: Tone, title: String?, text: String?, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        Tone.Neutral -> x.sheet to c.onSurface
        Tone.Good -> x.goodSoft to x.good
        Tone.Warn -> x.warnSoft to x.warn
        Tone.Bad -> c.errorContainer to c.onErrorContainer
    }
    Surface(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = MaterialTheme.shapes.large, color = bg, contentColor = fg) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (tone == Tone.Bad) fg else c.onSurface) }
            action?.let { Actions(Modifier.padding(top = 10.dp), content = it) }
        }
    }
}

@Composable
fun Fact(icon: ImageVector, text: String, tone: Tone = Tone.Neutral) = Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    val x = LocalExtra.current
    Icon(icon, null, Modifier.padding(top = 1.dp).size(19.dp), tint = when (tone) { Tone.Good -> x.good; Tone.Warn -> x.warn; Tone.Bad -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant })
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun Line() = HorizontalDivider(color = LocalExtra.current.hairline)

/** A row in a [Group] that leads somewhere or changes something. */
@Composable
fun Entry(
    title: String, text: String? = null, icon: ImageVector? = null, danger: Boolean = false, onClick: () -> Unit, picture: (@Composable () -> Unit)? = null, note: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = { Icon(Icons.Forward, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.outline) },
) = Surface(onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp), color = LocalExtra.current.sheet, shape = Between) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        picture?.invoke()
        icon?.let { Icon(it, null, Modifier.size(22.dp), tint = if (danger) c.error else c.onSurfaceVariant) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (danger) c.error else c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
            note?.invoke()
        }
        trailing()
    }
}

class Option<T>(val value: T, val title: String, val note: String? = null)

/** A few short answers side by side, of which one applies. */
@Composable
fun <T> Options(options: List<Option<T>>, chosen: T?, onChoose: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val feel = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(MaterialTheme.shapes.medium), Arrangement.spacedBy(2.dp)) {
        for (o in options) {
            val on = o.value == chosen
            val color by animateColorAsState(if (on) c.primaryContainer else LocalExtra.current.sheet)
            Surface(
                { if (!on) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); onChoose(o.value) } }, Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).semantics { selected = on; role = Role.RadioButton },
                shape = Between, color = color, contentColor = if (on) c.onPrimaryContainer else c.onSurface,
            ) {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 11.dp), Arrangement.spacedBy(1.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    Text(o.title, style = if (o.note == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    o.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant, textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

// Input

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, hint: String? = null, lines: Int = 1, secret: Boolean = false,
    error: String? = null, keyboard: KeyboardType = KeyboardType.Text, last: Boolean = false, onDone: () -> Unit = {}, enabled: Boolean = true,
    caps: KeyboardCapitalization = KeyboardCapitalization.Sentences, fill: ContentType? = null, prefix: String? = null,
) {
    var shown by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 7.dp), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label; fill?.let { contentType = it } }, enabled = enabled, isError = error != null,
            placeholder = hint?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f)) } },
            prefix = prefix?.let { { Text("$it ", Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            supportingText = error?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 10, shape = MaterialTheme.shapes.small, textStyle = MaterialTheme.typography.bodyLarge,
            visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = LocalExtra.current.sheet, focusedContainerColor = LocalExtra.current.sheet, errorContainerColor = LocalExtra.current.sheet, unfocusedBorderColor = MaterialTheme.colorScheme.outline),
            keyboardOptions = KeyboardOptions(capitalization = if (secret || keyboard != KeyboardType.Text) KeyboardCapitalization.None else caps, keyboardType = if (secret) KeyboardType.Password else keyboard, autoCorrectEnabled = !secret && keyboard == KeyboardType.Text, imeAction = if (lines > 1) ImeAction.Default else if (last) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            trailingIcon = if (!secret) null else ({ IconButton({ shown = !shown }) { Icon(if (shown) Icons.EyeOff else Icons.Eye, s(if (shown) Res.string.password_hide else Res.string.password_show), Modifier.size(20.dp)) } }),
        )
    }
}

// Pictures

/** Pictures seen lately. What nobody looked at for longest goes first when they take too much room together. */
private object Seen {
    private const val ROOM = 96L * 1024 * 1024
    private val all = LinkedHashMap<String, ImageBitmap>()

    operator fun get(key: String): ImageBitmap? = all.remove(key)?.also { all[key] = it }

    operator fun set(key: String, image: ImageBitmap) {
        all.remove(key)
        all[key] = image
        var taken = all.values.sumOf { 4L * it.width * it.height }
        while (taken > ROOM && all.size > 1) all.remove(all.keys.first())?.let { taken -= 4L * it.width * it.height }
    }
}

/** A picture on its way: not there yet, there, or out of reach. */
class Look(val image: ImageBitmap?, val failed: Boolean = false)

/** At most this many pictures from elsewhere are fetched and unfolded at a time, however many people comment. */
private val gate = Semaphore(3)
private const val STRANGE_BYTES = 6_000_000

/** Loads a picture kept on this device, or its public copy. A small one, as with faces and icons, says how [large] it is shown. */
@Composable
fun rememberPicture(file: String?, url: String?, large: Dp? = null): ImageBitmap? {
    // Two sizes are enough. Every further one would be another copy of the same face in memory.
    val side = large?.let { with(LocalDensity.current) { it.toPx() } }?.let { if (it <= 160) 160 else 512 } ?: 0
    return look(Picture(file?.let { StoredFile(it, 0, "", "") }, url), side).image
}

/** A picture no longer than [side] on its long side, or as it is with 0. Counting up [round] tries again. */
@Composable
fun look(p: Picture, side: Int, round: Int = 0): Look {
    val slot = LocalSlot.current
    val file = p.file?.name
    val url = p.url
    val source = file ?: url
    val key = "$source@$side"
    val look by produceState(Look(source?.let { Seen[key] }), key, round) {
        if (source == null) { value = Look(null); return@produceState }
        value = Look(Seen[key])
        if (value.image != null) return@produceState
        val image = try {
            withContext(Dispatchers.Default) {
                val own = file?.let { slot.platform.storage.open(it)?.readAll() }?.let { decodePicture(it) }
                val image = own ?: url?.takeIf { it.startsWith("https://") || it.startsWith("http://localhost") }?.let { from ->
                    gate.withPermit { slot.platform.http.fetch(from, STRANGE_BYTES)?.let { decodePicture(it, STRANGE_PIXELS) } }
                }
                image?.let { if (side > 0) Pictures.scale(it, side) else it }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        if (image != null) Seen[key] = image
        value = Look(image, failed = image == null)
    }
    return look
}

@Composable
fun rememberPicture(p: Picture?, large: Dp? = null) = rememberPicture(p?.file?.name, p?.url, large)

internal val tints = listOf(0xFF2E6F62, 0xFFB5583A, 0xFF5E4B9C, 0xFF2F6690, 0xFF97642A, 0xFF7A3E5C).map { Color(it) }
fun tintFor(id: String): Color = tints[(id.fold(7) { a, c -> a * 31 + c.code } and 0x7fffffff) % tints.size]

@Composable
fun AppIcon(picture: Picture?, name: String, id: String, size: Dp) {
    val image = rememberPicture(picture, size)
    val shape = RoundedCornerShape(size * 0.235f)
    if (image != null) Image(image, null, Modifier.size(size).clip(shape).border(0.5.dp, LocalExtra.current.hairline, shape), contentScale = ContentScale.Crop)
    else Letter(name, tintFor(id), size, shape)
}

@Composable
fun Avatar(p: Profile?, size: Dp) {
    val image = rememberPicture(p?.pictureFile, p?.picture, size)
    // By order and not by chance, so that two of one's own profiles never look alike.
    val state by LocalSlot.current.state.collectAsState()
    val place = state.profiles.indexOfFirst { it.id == p?.id }
    if (image != null) Image(image, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    else Letter(p?.name.orEmpty(), if (place >= 0) tints[place % tints.size] else tintFor(p?.id.orEmpty()), size, CircleShape)
}

@Composable
private fun Letter(name: String, tint: Color, size: Dp, shape: Shape) = Box(Modifier.size(size).clip(shape).background(tint), Alignment.Center) {
    Text(name.trim().take(1).uppercase().ifEmpty { "?" }, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(fontSize = (size.value * 0.44f).sp, lineHeight = (size.value * 0.5f).sp))
}

@Composable
fun QrImage(text: String, modifier: Modifier = Modifier, description: String, light: Boolean = false) {
    val code = remember(text) { QrCode.encode(text, light) }
    Canvas(modifier.clip(MaterialTheme.shapes.medium).background(Color.White).padding(12.dp).semantics { contentDescription = description }) {
        val cell = size.minDimension / code.size
        for (y in 0 until code.size) {
            var x = 0
            while (x < code.size) {
                if (!code[x, y]) { x++; continue }
                var end = x
                while (end < code.size && code[end, y]) end++
                drawRect(Color(0xFF13211B), Offset(x * cell, y * cell), Size((end - x) * cell + 0.3f, cell + 0.3f))
                x = end
            }
        }
    }
}

@Composable
fun Loading(text: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
    LoadingIndicator(Modifier.size(56.dp), color = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.titleMedium)
}

fun SlotApp.icon() = listing.icon

/**
 * Something that needs a moment over the current page: a sheet from below on a phone, a window elsewhere. A decision that can't be
 * taken back ([danger]) is a window everywhere, because that is where people stop and read.
 */
@Composable
fun Dialog(title: String, onClose: () -> Unit, action: String? = null, onAction: () -> Unit = {}, enabled: Boolean = true, busy: Boolean = false, danger: Boolean = false, safe: String? = null, onSafe: () -> Unit = onClose, peek: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (LocalCompact.current && !danger) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onClose, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().imePadding()) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 20.dp), Arrangement.spacedBy(18.dp)) {
                    Title(title)
                    content()
                }
                // What ends the sheet stays in reach, however long the rest is.
                if (action != null) {
                    if (scroll.canScrollForward) Line()
                    Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { Actions { Primary(action, onAction, enabled = enabled, busy = busy) } }
                }
            }
        }
    } else ModalWindow(onDismissRequest = onClose, properties = DialogProperties()) {
        Box(contentAlignment = Alignment.TopCenter) {
        Surface(Modifier.padding(top = if (peek) PEEK * PEEK_EDGE else 0.dp).widthIn(max = 480.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(26.dp).padding(top = if (peek) 8.dp else 0.dp), Arrangement.spacedBy(18.dp)) {
                Title(title)
                content()
                FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(8.dp, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
                    if (safe != null && action != null) { Quiet(action, onAction, enabled = enabled, danger = danger); Primary(safe, onSafe) }
                    else {
                        Quiet(s(if (action == null) Res.string.close else Res.string.cancel), onClose)
                        if (action != null) Primary(action, onAction, enabled = enabled, busy = busy, danger = danger)
                    }
                }
            }
        }
        if (peek) Sloth(Res.drawable.safe_peek, PEEK)
        }
    }
}

/** The sloth holds on to a window's upper edge and reads along. The edge crosses its picture at this share of the height. */
private val PEEK = 118.dp
private const val PEEK_EDGE = 0.776f
