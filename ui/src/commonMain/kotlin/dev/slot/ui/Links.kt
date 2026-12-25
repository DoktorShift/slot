package dev.slot.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import dev.slot.core.net.Destination
import dev.slot.core.net.Doubt
import dev.slot.core.net.destination
import dev.slot.ui.res.*
import kotlinx.coroutines.delay

/** Remembers whether a finger or a pointer was last on a text. */
class Hand { var touch = false }

/** A link under the pointer: its place in the text, where it leads, and the piece of line it stands on. */
private data class Pointed(val start: Int, val address: String, val words: String, val at: Rect)

/** A text with links. A pointer that rests on one gets a card that says where it leads, long before anything is opened. */
@Composable
internal fun LinkedText(text: AnnotatedString, hand: Hand, modifier: Modifier = Modifier, style: TextStyle, color: Color) {
    val store = LocalSlot.current.config
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var over by remember(text) { mutableStateOf<Pointed?>(null) }
    var shown by remember(text) { mutableStateOf<Pointed?>(null) }
    var onCard by remember { mutableStateOf(false) }
    LaunchedEffect(over, onCard) {
        val o = over
        if (o != null) { delay(if (shown == null) REST else 60); shown = o }
        else if (!onCard) { delay(LEAVE); shown = null }
    }
    Box(modifier) {
        Text(
            text, Modifier.pointerInput(text) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val p = e.changes.firstOrNull() ?: continue
                        hand.touch = p.type == PointerType.Touch
                        over = if (hand.touch || e.type == PointerEventType.Exit) null else layout?.linkAt(p.position, text)
                        // Whoever has decided doesn't need the card any more.
                        if (e.type == PointerEventType.Press) { over = null; shown = null }
                    }
                }
            }, style = style, color = color, onTextLayout = { layout = it },
        )
        shown?.let { p ->
            val to = remember(p.address, p.words) { store.destination(p.address, p.words) }
            if (to != null) Popup(remember(p.at) { Beside(p.at) }) {
                Box(Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(PointerEventPass.Initial); onCard = e.type != PointerEventType.Exit } } }) { LinkCard(to) }
            }
        }
    }
}

private const val REST = 320L
private const val LEAVE = 160L

private fun TextLayoutResult.linkAt(p: Offset, text: AnnotatedString): Pointed? {
    if (text.isEmpty()) return null
    val i = getOffsetForPosition(p).coerceAtMost(text.length - 1)
    // The nearest letter can be far away, as at the end of a line. Only one that is really under the pointer counts.
    val here = listOf(i, i - 1).firstOrNull { it >= 0 && getBoundingBox(it).inflate(1f).contains(p) } ?: return null
    val range = text.getLinkAnnotations(here, here + 1).firstOrNull() ?: return null
    val address = (range.item as? LinkAnnotation.Clickable)?.tag ?: return null
    val line = getLineForOffset(here)
    val from = getBoundingBox(maxOf(range.start, getLineStart(line)))
    val to = getBoundingBox(minOf(range.end, getLineEnd(line, visibleEnd = true)).minus(1).coerceAtLeast(here))
    return Pointed(range.start, address, text.text.substring(range.start, range.end), Rect(minOf(from.left, to.left), from.top, maxOf(from.right, to.right), from.bottom))
}

/** Right below the link, or above it where the window ends. Never on it, so that it stays readable and can be pressed. */
private class Beside(private val at: Rect) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.left + at.left.toInt()).coerceIn(8, maxOf(8, windowSize.width - popupContentSize.width - 8))
        val below = anchorBounds.top + at.bottom.toInt() + 2
        return IntOffset(x, if (below + popupContentSize.height <= windowSize.height - 8) below else anchorBounds.top + at.top.toInt() - popupContentSize.height - 2)
    }
}

/** What a pointer sees before it presses. */
@Composable
private fun LinkCard(to: Destination) {
    val calm = LocalCalm.current
    val come = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { come.animateTo(1f, tween(130)) }
    Surface(
        Modifier.padding(vertical = 4.dp).widthIn(max = 360.dp).graphicsLayer { alpha = come.value; translationY = (1 - come.value) * -4.dp.toPx() }.border(1.dp, LocalExtra.current.hairline, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium, color = LocalExtra.current.sheet, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 10.dp,
    ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), Arrangement.spacedBy(8.dp)) { Where(to, 3) } }
}

/** The place a link leads to: first the part of the address that says whose it is, then all of it. */
@Composable
private fun Where(to: Destination, lines: Int) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val doubtful = to.doubts.isNotEmpty()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (to.store) Icons.Check else if (doubtful) Icons.Alert else Icons.Link, null, Modifier.padding(top = 3.dp).size(20.dp), tint = if (to.store) x.good else if (doubtful) x.warn else c.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(to.site, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val whole = remember(to) {
                buildAnnotatedString {
                    // Whatever stands in front of the site is only there to be read first, so a long one is cut there and not at its end.
                    append(if (to.before.length > 28) "…" + to.before.takeLast(24) else to.before)
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.onSurface)) { append(to.site) }
                    append(to.path)
                }
            }
            if (whole.length > to.site.length) Text(whole, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis)
            if (to.store) Text(s(Res.string.link_store), style = MaterialTheme.typography.bodySmall, color = x.good)
        }
    }
    if (!to.store) for (d in to.doubts) Text(
        s(when (d) { Doubt.Disguised -> Res.string.link_disguised; Doubt.NotTheStore -> Res.string.link_not_store; Doubt.Letters -> Res.string.link_letters; Doubt.Number -> Res.string.link_number; Doubt.Download -> Res.string.link_download }),
        Modifier.padding(start = 32.dp), style = MaterialTheme.typography.bodySmall, color = x.warn,
    )
}

/** Asked before a stranger's link opens: a sheet from below on a phone. With a doubt it is a window everywhere, where people stop and read. */
@Composable
internal fun LinkCheck(to: Destination, onClose: () -> Unit) {
    val ui = LocalUi.current
    val doubtful = to.doubts.isNotEmpty()
    Dialog(s(if (doubtful) Res.string.link_doubt_title else Res.string.link_title), onClose, s(if (doubtful) Res.string.link_open_anyway else Res.string.link_open), { ui.host.open(to.url); onClose() }, danger = doubtful, safe = if (doubtful) s(Res.string.link_leave) else null) {
        Card(Modifier.fillMaxWidth(), padding = 18.dp) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Where(to, 5) } }
        Note(s(Res.string.link_never))
        Quiet(s(Res.string.link_copy), { ui.copy(to.url, said = Res.string.link_copied); onClose() }, Flush)
    }
}
