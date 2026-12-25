package dev.slot.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.net.Comment
import dev.slot.core.net.Feedback
import dev.slot.ui.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Comments and thanks from people who use the app, and a way to answer them. */
@Composable
fun Talk(app: SlotApp, profile: Profile?) {
    val ui = LocalUi.current
    var round by remember(app.id) { mutableIntStateOf(0) }
    var loading by remember(app.id) { mutableStateOf(true) }
    var talk by remember(app.id) { mutableStateOf<Feedback?>(null) }
    LaunchedEffect(app.id, round) {
        loading = true
        val new = withContext(Dispatchers.Default) { ui.slot.feedback(app.id) }
        // A failed look never takes away what is already on screen.
        if (new != null) talk = new
        loading = false
    }
    val t = talk
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Heading(s(Res.string.talk_title), Modifier.weight(1f))
            if (loading) LoadingIndicator(Modifier.size(28.dp))
        }
        if (t == null) {
            if (!loading) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.talk_offline)); Quiet(s(Res.string.retry), { round++ }, Flush) }
            return@Column
        }
        if (t.thanksSats > 0) Fact(Icons.Heart, s(Res.string.talk_thanks, grouped(t.thanksSats)), Tone.Good)
        if (t.reports.isNotEmpty()) {
            Fact(Icons.Alert, s(Res.string.talk_reports, t.reports.size), Tone.Warn)
            for (r in t.reports.filter { it.isNotEmpty() }.distinct().take(3)) Text("“${r.take(300)}”", Modifier.padding(start = 31.dp, bottom = 6.dp), style = MaterialTheme.typography.bodyMedium)
        }
        val answers = t.comments.filter { it.fromMe && it.replyTo != null }.groupBy { it.replyTo }
        val open = t.comments.filter { !(it.fromMe && it.replyTo != null) }
        if (open.isEmpty()) Text(s(Res.string.talk_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        open.take(20).forEachIndexed { i, c ->
            if (i > 0) Line()
            Said(app, c, answers[c.id].orEmpty().sortedBy { it.at }, profile) { round++ }
        }
    }
}

@Composable
private fun Said(app: SlotApp, c: Comment, answers: List<Comment>, profile: Profile?, onSent: () -> Unit) {
    val ui = LocalUi.current
    var answering by remember(c.id) { mutableStateOf(false) }
    var text by remember(c.id) { mutableStateOf("") }
    var busy by remember(c.id) { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
        Words(c.author, c.picture, c.event.pubKey, c)
        for (a in answers) Row(Modifier.padding(start = 28.dp)) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Words(profile?.name.orEmpty(), profile?.picture, a.event.pubKey, a) } }
        if (answering) {
            Field(text, { text = it.take(2000) }, s(Res.string.talk_answer_label), lines = 2)
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                Primary(s(Res.string.talk_send), {
                    busy = true
                    ui.run {
                        try {
                            if (ui.slot.reply(app.id, c, text)) { answering = false; text = ""; ui.say(Res.string.talk_sent); onSent() } else ui.say(Res.string.error_unsent)
                        } finally { busy = false }
                    }
                }, enabled = text.isNotBlank(), busy = busy)
                Quiet(s(Res.string.cancel), { answering = false })
            }
        } else if (!c.fromMe && profile != null) Quiet(s(Res.string.talk_answer), { answering = true }, Flush)
    }
}

@Composable
private fun Words(name: String, picture: String?, id: String, c: Comment) {
    val host = LocalHost.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        val image = rememberPicture(null, picture)
        if (image != null) Image(image, null, Modifier.size(26.dp).clip(CircleShape), contentScale = ContentScale.Crop) else Avatar(Profile(id, name), 26.dp)
        Text(name.ifBlank { s(Res.string.talk_someone) }.take(60), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(formatDate(c.at, host.locale()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(c.text.take(2000), style = MaterialTheme.typography.bodyMedium)
}

/** 12 480 with narrow spaces, which reads right in every language slot speaks. */
fun grouped(n: Long) = n.toString().reversed().chunked(3).joinToString("\u202F").reversed()
