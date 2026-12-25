package dev.slot.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog as ModalWindow
import dev.slot.core.io.readAll
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.publish.Slot
import dev.slot.core.qr.QrCode
import dev.slot.ui.res.Res
import dev.slot.ui.res.cancel
import dev.slot.ui.res.password_hide
import dev.slot.ui.res.password_show
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val LocalSlot = staticCompositionLocalOf<Slot> { error("no slot") }
val LocalHost = staticCompositionLocalOf<Host> { error("no host") }

@Composable fun s(r: StringResource) = stringResource(r)
@Composable fun s(r: StringResource, vararg a: Any) = stringResource(r, *a)

// Text

@Composable
fun Title(text: String, modifier: Modifier = Modifier, large: Boolean = false, align: TextAlign = TextAlign.Start) = Text(
    text, modifier.semantics { heading() }, textAlign = align,
    style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
)

@Composable
fun Lead(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) =
    Text(text, modifier.widthIn(max = 560.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, modifier.widthIn(max = 560.dp), style = MaterialTheme.typography.bodySmall, color = color)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

// Actions. One filled button per screen; everything else is quieter.

@Composable
fun Primary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false, icon: ImageVector? = null) {
    Button(
        onClick = { if (!busy) onClick() }, shapes = ButtonDefaults.shapes(), enabled = enabled, modifier = modifier.heightIn(min = 52.dp),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 14.dp),
    ) {
        if (busy) { LoadingIndicator(Modifier.size(26.dp), color = MaterialTheme.colorScheme.onPrimary); Spacer(Modifier.width(10.dp)) }
        else if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun Secondary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick, shapes = ButtonDefaults.shapes(), enabled = enabled, modifier = modifier.heightIn(min = 48.dp), elevation = null,
        colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(19.dp)); Spacer(Modifier.width(9.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** For a quiet button that stands under text: its words start where the text starts. */
val Flush = Modifier.offset(x = (-12).dp)

@Composable
fun Quiet(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, color: Color = Color.Unspecified) =
    TextButton(
        onClick, modifier.heightIn(min = 48.dp), enabled, contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = if (color != Color.Unspecified) color else if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }

// Surfaces

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerLowest, onClick: (() -> Unit)? = null, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    val border = androidx.compose.foundation.BorderStroke(1.dp, LocalExtra.current.hairline)
    val body: @Composable () -> Unit = { Column(Modifier.padding(padding).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()), content = content) }
    if (onClick != null) Surface(onClick, modifier, shape = MaterialTheme.shapes.large, color = color, border = border, contentColor = MaterialTheme.colorScheme.onSurface, content = body)
    else Surface(modifier, shape = MaterialTheme.shapes.large, color = color, border = border, contentColor = MaterialTheme.colorScheme.onSurface, content = body)
}

enum class Tone { Neutral, Good, Warn, Bad }

@Composable
fun Banner(tone: Tone, title: String?, text: String?, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        Tone.Neutral -> c.secondaryContainer to c.onSecondaryContainer
        Tone.Good -> x.goodSoft to x.good
        Tone.Warn -> x.warnSoft to x.warn
        Tone.Bad -> c.errorContainer to c.onErrorContainer
    }
    Surface(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = MaterialTheme.shapes.medium, color = bg, contentColor = fg) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 15.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (tone == Tone.Bad) fg else c.onSurface) }
            action?.let { FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically, content = it) }
        }
    }
}

@Composable
fun Chip(text: String, tone: Tone = Tone.Neutral, modifier: Modifier = Modifier) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        Tone.Neutral -> c.surfaceContainerHigh to c.onSurfaceVariant
        Tone.Good -> x.goodSoft to x.good
        Tone.Warn -> x.warnSoft to x.warn
        Tone.Bad -> c.errorContainer to c.onErrorContainer
    }
    Surface(modifier, CircleShape, bg, fg) { Text(text, Modifier.padding(horizontal = 11.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

@Composable
fun Fact(icon: ImageVector, text: String, tone: Tone = Tone.Neutral) = Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    val x = LocalExtra.current
    Icon(icon, null, Modifier.padding(top = 1.dp).size(19.dp), tint = when (tone) { Tone.Good -> x.good; Tone.Warn -> x.warn; Tone.Bad -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant })
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun Line() = HorizontalDivider(color = LocalExtra.current.hairline)

/** A row that leads somewhere or changes something. */
@Composable
fun Entry(title: String, text: String? = null, icon: ImageVector? = null, danger: Boolean = false, onClick: () -> Unit, trailing: @Composable () -> Unit = { Icon(Icons.Forward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline) }) {
    Surface(onClick, Modifier.fillMaxWidth().heightIn(min = 60.dp), color = Color.Transparent, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 11.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            icon?.let { Icon(it, null, Modifier.size(22.dp), tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                text?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            trailing()
        }
    }
}

// Input

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, hint: String? = null, lines: Int = 1, secret: Boolean = false,
    error: String? = null, keyboard: KeyboardType = KeyboardType.Text, last: Boolean = false, onDone: () -> Unit = {}, enabled: Boolean = true,
) {
    var shown by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 7.dp), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, enabled = enabled, isError = error != null,
            placeholder = hint?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline) } },
            supportingText = error?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 10, shape = MaterialTheme.shapes.small, textStyle = MaterialTheme.typography.bodyLarge,
            visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, autoCorrectEnabled = !secret && keyboard == KeyboardType.Text, imeAction = if (lines > 1) ImeAction.Default else if (last) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            trailingIcon = if (!secret) null else ({ IconButton({ shown = !shown }) { Icon(if (shown) Icons.EyeOff else Icons.Eye, s(if (shown) Res.string.password_hide else Res.string.password_show), Modifier.size(20.dp)) } }),
        )
    }
}

// Pictures

private val pictureCache = HashMap<String, ImageBitmap>()

/** Loads a picture kept on this device, or its public copy. */
@Composable
fun rememberPicture(file: String?, url: String?): ImageBitmap? {
    val slot = LocalSlot.current
    val key = file ?: url
    val image by produceState(key?.let { pictureCache[it] }, key) {
        if (key == null) { value = null; return@produceState }
        value = pictureCache[key] ?: runCatching {
            val bytes = file?.let { slot.platform.storage.open(it)?.readAll() } ?: url?.takeIf { it.startsWith("https://") || it.startsWith("http://localhost") }?.let { slot.platform.http.get(it).readRawBytes().takeIf { b -> b.size < 8_000_000 } }
            bytes?.let(::decodePicture)
        }.getOrNull()?.also { if (pictureCache.size > 80) pictureCache.clear(); pictureCache[key] = it }
    }
    return image
}

@Composable
fun rememberPicture(p: Picture?) = rememberPicture(p?.file?.name, p?.url)

private val tints = listOf(0xFF2E6F62, 0xFFB5583A, 0xFF5E4B9C, 0xFF2F6690, 0xFF97642A, 0xFF7A3E5C).map { Color(it) }
fun tintFor(id: String): Color = tints[(id.fold(7) { a, c -> a * 31 + c.code } and 0x7fffffff) % tints.size]

@Composable
fun AppIcon(picture: Picture?, name: String, id: String, size: Dp) {
    val image = rememberPicture(picture)
    val shape = RoundedCornerShape(size * 0.235f)
    if (image != null) Image(image, null, Modifier.size(size).clip(shape).border(0.5.dp, LocalExtra.current.hairline, shape), contentScale = ContentScale.Crop)
    else Letter(name, id, size, shape)
}

@Composable
fun Avatar(p: Profile?, size: Dp) {
    val image = rememberPicture(p?.pictureFile, p?.picture)
    if (image != null) Image(image, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    else Letter(p?.name.orEmpty(), p?.id.orEmpty(), size, CircleShape)
}

@Composable
private fun Letter(name: String, id: String, size: Dp, shape: Shape) = Box(Modifier.size(size).clip(shape).background(tintFor(id)), Alignment.Center) {
    Text(name.trim().take(1).uppercase().ifEmpty { "?" }, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(fontSize = (size.value * 0.44f).sp, lineHeight = (size.value * 0.5f).sp))
}

@Composable
fun QrImage(text: String, modifier: Modifier = Modifier, description: String) {
    val code = remember(text) { QrCode.encode(text) }
    Canvas(modifier.clip(MaterialTheme.shapes.medium).background(Color.White).padding(16.dp).semantics { contentDescription = description }) {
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

/** A focused question over the current screen. */
@Composable
fun Dialog(title: String, onClose: () -> Unit, action: String, onAction: () -> Unit, enabled: Boolean = true, busy: Boolean = false, danger: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    ModalWindow(onDismissRequest = onClose, properties = DialogProperties()) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(26.dp), Arrangement.spacedBy(16.dp)) {
                Title(title)
                content()
                FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
                    Quiet(s(Res.string.cancel), onClose)
                    if (danger) Button(onAction, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 50.dp), enabled = enabled && !busy, colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)) { Text(action, style = MaterialTheme.typography.labelLarge) }
                    else Primary(action, onAction, enabled = enabled, busy = busy)
                }
            }
        }
    }
}
