package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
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
            var above by remember(p) { mutableStateOf(false) }
            if (to != null) Popup(remember(p.at) { Beside(p.at) { above = it } }) {
                Box(Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(PointerEventPass.Initial); onCard = e.type != PointerEventType.Exit } } }) { LinkTag(to, above) }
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

/** Hangs from the link by its middle, or stands above it where the window ends. Never on it, so that it stays readable and can be pressed. */
private class Beside(private val at: Rect, private val onAbove: (Boolean) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.left + at.center.x.toInt() - popupContentSize.width / 2).coerceIn(8, maxOf(8, windowSize.width - popupContentSize.width - 8))
        val below = anchorBounds.top + at.bottom.toInt() - 1
        val fits = below + popupContentSize.height <= windowSize.height - 8
        onAbove(!fits)
        return IntOffset(x, if (fits) below else anchorBounds.top + at.top.toInt() - popupContentSize.height - 2)
    }
}

/** What a pointer sees before it presses: a tag that hangs from the link and says where it leads. */
@Composable
private fun LinkTag(to: Destination, above: Boolean) = PaperTag(Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp).widthIn(min = 190.dp, max = 340.dp), cord = if (above) 0.dp else 13.dp, sway = if (above) 0f else 7f, padding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 16.dp)) {
    Column(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
        Text(to.site, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Address(to, 3, TextAlign.Center)
        Verdict(to, Modifier.padding(top = 8.dp))
    }
}

/** The whole address, with the part in bold that says whose it is. */
@Composable
private fun Address(to: Destination, lines: Int, align: TextAlign = TextAlign.Start) {
    val ink = LocalContentColor.current
    val whole = remember(to, ink) {
        buildAnnotatedString {
            // Whatever stands in front of the site is only there to be read first, so a long one is cut there and not at its end.
            append(if (to.before.length > 28) "…" + to.before.takeLast(24) else to.before)
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink)) { append(to.site) }
            append(to.path)
        }
    }
    if (whole.length > to.site.length) Text(whole, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.72f), maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align)
}

/** The most telling thing about a link, as a stamp. Nothing for an ordinary one. */
@Composable
private fun Verdict(to: Destination, modifier: Modifier = Modifier) {
    val word = if (to.store) Res.string.stamp_store else when (to.doubts.minByOrNull { listOf(Doubt.NotTheStore, Doubt.Letters, Doubt.Disguised, Doubt.Number, Doubt.Download).indexOf(it) }) {
        Doubt.NotTheStore -> Res.string.stamp_not_store
        Doubt.Letters -> Res.string.stamp_letters
        Doubt.Disguised -> Res.string.stamp_disguised
        Doubt.Number -> Res.string.stamp_number
        Doubt.Download -> Res.string.stamp_download
        null -> return
    }
    Stamp(s(word), to.store, modifier)
}

/**
 * Asked before a stranger's link opens: a sheet from below on a phone. With a doubt it is a window everywhere, where people stop and read.
 * What the words promise stands right above the place they lead to, because the difference is the whole trick.
 */
@Composable
internal fun LinkCheck(to: Destination, onClose: () -> Unit) {
    val ui = LocalUi.current
    val doubtful = to.doubts.isNotEmpty()
    Dialog(
        s(if (doubtful) Res.string.link_doubt_title else Res.string.link_title), onClose, s(if (doubtful) Res.string.link_open_anyway else Res.string.link_open), { ui.host.open(to.url); onClose() },
        danger = doubtful, safe = if (doubtful) s(Res.string.link_leave) else null, peek = doubtful,
    ) {
        Box(Modifier.fillMaxWidth()) {
            RopeLine(Modifier.fillMaxWidth().height(20.dp), 5.dp, pegs = true)
            PaperTag(Modifier.fillMaxWidth().padding(top = 8.dp), cord = 16.dp) {
                val small = MaterialTheme.typography.bodySmall
                val faint = LocalContentColor.current.copy(alpha = 0.72f)
                if (!to.written && to.said.isNotEmpty()) {
                    Text(s(Res.string.link_says), style = small, color = faint)
                    Text(to.said, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(s(Res.string.link_leads), Modifier.padding(top = 12.dp), style = small, color = faint)
                }
                Text(to.site, style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Address(to, 5)
                Verdict(to, Modifier.align(Alignment.End).padding(top = 6.dp))
            }
        }
        if (!to.store) for (d in to.doubts) Text(
            s(when (d) { Doubt.Disguised -> Res.string.link_disguised; Doubt.NotTheStore -> Res.string.link_not_store; Doubt.Letters -> Res.string.link_letters; Doubt.Number -> Res.string.link_number; Doubt.Download -> Res.string.link_download }),
            style = MaterialTheme.typography.bodyLarge,
        )
        Note(s(Res.string.link_never))
        Quiet(s(Res.string.link_copy), { ui.copy(to.url, said = Res.string.link_copied); onClose() }, Flush)
    }
}
