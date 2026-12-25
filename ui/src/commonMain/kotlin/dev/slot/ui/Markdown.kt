package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private val INLINE = Regex("""\*\*(.+?)\*\*|__(.+?)__|\*(\S(?:.*?\S)?)\*|`([^`]+)`|\[([^\]]+)]\([^)\s]+\)""")
private val BULLET = Regex("""^\s*[-*+]\s+(.*)""")
private val NUMBER = Regex("""^\s*(\d{1,3})[.)]\s+(.*)""")
private val HEAD = Regex("""^#{1,6}\s+(.*)""")

private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var at = 0
    for (m in INLINE.findAll(text)) {
        append(text.substring(at, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() || g[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(g[1] + g[2]) }
            g[3].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[3]) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(g[4]) }
            else -> append(g[5])
        }
        at = m.range.last + 1
    }
    append(text.substring(at))
}

/** Shows descriptions and notes the way the store does. Covers what people write there; the rest stays readable text. */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, maxBlocks: Int = 40) {
    // An empty line starts a new thought, so it stays visible as a little more room.
    val lines = remember(text) { text.lines().map { it.trimEnd() }.let { all -> all.indices.filter { all[it].isNotBlank() }.map { i -> all[i] to (i > 0 && all[i - 1].isBlank()) } } }
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        for ((line, fresh) in lines.take(maxBlocks)) {
            if (fresh) Spacer(Modifier.height(2.dp))
            val head = HEAD.find(line)
            val bullet = BULLET.find(line)
            val number = NUMBER.find(line)
            when {
                head != null -> Text(inline(head.groupValues[1]), style = MaterialTheme.typography.titleSmall)
                bullet != null || number != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(number?.let { it.groupValues[1] + "." } ?: "•", style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(inline(bullet?.groupValues?.get(1) ?: number!!.groupValues[2]), style = MaterialTheme.typography.bodyMedium, color = color)
                }
                else -> Text(inline(line), style = MaterialTheme.typography.bodyMedium, color = color)
            }
        }
        if (lines.size > maxBlocks) Text("…", style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
