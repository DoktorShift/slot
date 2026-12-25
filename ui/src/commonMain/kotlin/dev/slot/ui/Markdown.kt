package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.slot.core.net.Destination
import dev.slot.core.net.destination

private val INLINE = Regex("""\*\*(.+?)\*\*|__(.+?)__|\*(\S(?:.*?\S)?)\*|`([^`]+)`|!?\[([^\]]*)]\(([^)\s]+)\)|(https?://[^\s<>"'\])]+[^\s<>"'\]).,;:!?])""")
private val BULLET = Regex("""^\s*[-*+]\s+(.*)""")
private val NUMBER = Regex("""^\s*(\d{1,3})[.)]\s+(.*)""")
private val HEAD = Regex("""^#{1,6}\s+(.*)""")

/** [read] tells where a link leads, and [onLink] follows it. Without them a link is only its words. */
private fun inline(text: String, tint: Color, read: (String, String) -> Destination?, onLink: (Destination) -> Unit): AnnotatedString = buildAnnotatedString {
    fun link(words: String, address: String) {
        val to = read(address, words)
        if (to == null) { append(words); return }
        val under = SpanStyle(color = tint, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline)
        withLink(LinkAnnotation.Clickable(address, TextLinkStyles(SpanStyle(color = tint, fontWeight = FontWeight.Medium), under, under)) { onLink(to) }) { append(words) }
    }
    var at = 0
    for (m in INLINE.findAll(text)) {
        append(text.substring(at, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() || g[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(g[1] + g[2]) }
            g[3].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[3]) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(g[4]) }
            g[7].isNotEmpty() -> link(g[7].removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/'), g[7])
            else -> link(g[5].ifBlank { g[6].substringAfterLast('/') }, g[6])
        }
        at = m.range.last + 1
    }
    append(text.substring(at))
}

/**
 * Shows descriptions and notes the way the store does. Covers what people write there; the rest stays readable text. [onLink] makes web
 * addresses work and hears whether a finger pressed them, which has no way to look first.
 */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, maxBlocks: Int = 40, onLink: ((Destination, touch: Boolean) -> Unit)? = null) {
    val tint = MaterialTheme.colorScheme.primary
    val store = LocalSlot.current.config
    val hand = remember { Hand() }
    val follow by rememberUpdatedState(onLink)
    val linked = onLink != null
    val body = MaterialTheme.typography.bodyMedium
    @Composable
    fun Words(text: String, modifier: Modifier = Modifier, style: TextStyle = body, color: Color = Color.Unspecified) {
        val words = remember(text, tint, linked) { inline(text, tint, { to, words -> if (linked) store.destination(to, words) else null }) { follow?.invoke(it, hand.touch) } }
        if (linked && words.hasLinkAnnotations(0, words.length)) LinkedText(words, hand, modifier, style, color) else Text(words, modifier, style = style, color = color)
    }
    // An empty line starts a new thought, so it stays visible as a little more room.
    val lines = remember(text) { text.lines().map { it.trimEnd() }.let { all -> all.indices.filter { all[it].isNotBlank() }.map { i -> all[i] to (i > 0 && all[i - 1].isBlank()) } } }
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        for ((line, fresh) in lines.take(maxBlocks)) {
            if (fresh) Spacer(Modifier.height(2.dp))
            val head = HEAD.find(line)
            val bullet = BULLET.find(line)
            val number = NUMBER.find(line)
            when {
                head != null -> Words(head.groupValues[1], style = MaterialTheme.typography.titleSmall)
                bullet != null || number != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(number?.let { it.groupValues[1] + "." } ?: "•", style = MaterialTheme.typography.bodyMedium, color = color)
                    Words(bullet?.groupValues?.get(1) ?: number!!.groupValues[2], color = color)
                }
                else -> Words(line, color = color)
            }
        }
        if (lines.size > maxBlocks) Text("…", style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** The same words without any marks, for a line or two that only remind of a text. */
internal fun plain(text: String): String = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    .joinToString("\n") { l -> inline(HEAD.find(l)?.groupValues?.get(1) ?: BULLET.find(l)?.let { "• " + it.groupValues[1] } ?: l, Color.Unspecified, { _, _ -> null }) {}.text }
