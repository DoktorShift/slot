package dev.slot.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.net.Comment
import dev.slot.core.net.Said
import dev.slot.core.net.ThankYou
import dev.slot.core.net.Voice
import dev.slot.core.net.commentLink
import dev.slot.core.net.personLink
import dev.slot.ui.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How many conversations stand on the page before one asks for more. */
private const val FIRST = 8

/** What the developer is writing: an answer to [to], or a comment of their own. */
private class Writing(val to: Comment?)

/**
 * What people say, in the order and shape Zapstore gives it: the newest first, every comment with the version it is about, answers
 * below it on a line of their own, and thank-yous that came with words in between.
 */
@Composable
fun Talk(app: SlotApp, profile: Profile?, looks: Int = 0) {
    val ui = LocalUi.current
    var round by remember(app.id) { mutableIntStateOf(0) }
    var loading by remember(app.id) { mutableStateOf(true) }
    var most by remember(app.id) { mutableIntStateOf(FIRST) }
    var writing by remember(app.id) { mutableStateOf<Writing?>(null) }
    // What was typed stays when a sheet closes by a slip of the thumb.
    val words = remember(app.id) { mutableStateMapOf<String, String>() }
    val folded = remember(app.id) { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(app.id, round, looks) {
        loading = true
        // A failed look never takes away what is already on screen.
        withContext(Dispatchers.Default) { ui.slot.feedback(app.id) }?.let { ui.talks[app.id] = it }
        loading = false
    }
    val t = ui.talks[app.id]
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Heading(s(Res.string.talk_title), Modifier.weight(1f, fill = false))
                val count = t?.comments?.size ?: 0
                if (count > 0) {
                    val said = s(Res.string.talk_count, count)
                    Pill("$count", Modifier.semantics { contentDescription = said })
                }
                if (loading) LoadingIndicator(Modifier.size(28.dp))
            }
            if (t != null && profile != null) Small(s(Res.string.talk_write), Icons.Pencil) { writing = Writing(null) }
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
        Group {
            if (t.threads.isEmpty()) Cell { Text(s(Res.string.talk_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            for (said in t.threads.take(most)) key(said.voice.id) { Cell { Branch(said, 0, folded, if (profile == null) null else { c -> writing = Writing(c) }) } }
        }
        if (t.threads.size > most) Quiet(s(Res.string.talk_older), { most += FIRST * 2 }, Flush)
    }
    val w = writing
    if (w != null && profile != null) Write(app, w.to, words[w.to?.id.orEmpty()].orEmpty(), { words[w.to?.id.orEmpty()] = it }, { writing = null }) { new ->
        words.remove(w.to?.id.orEmpty())
        w.to?.let { folded.remove(it.id) }
        ui.talks[app.id]?.let { ui.talks[app.id] = it.with(new) }
        writing = null
    }
}

/** A sheet to write in. An answer shows what it answers, so nobody has to remember it. */
@Composable
private fun Write(app: SlotApp, to: Comment?, text: String, onText: (String) -> Unit, onClose: () -> Unit, onSent: (Comment) -> Unit) {
    val ui = LocalUi.current
    var busy by remember { mutableStateOf(false) }
    Dialog(s(if (to == null) Res.string.talk_comment else Res.string.talk_answer), onClose, s(if (to == null) Res.string.talk_send_comment else Res.string.talk_send), {
        busy = true
        ui.run {
            try {
                val sent = if (to == null) ui.slot.comment(app.id, text) else ui.slot.reply(app.id, to, text)
                if (sent != null) { onSent(sent); ui.say(if (to == null) Res.string.talk_comment_sent else Res.string.talk_sent) } else ui.say(Res.string.error_unsent)
            } finally { busy = false }
        }
    }, enabled = text.isNotBlank(), busy = busy) {
        if (to != null) Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(LocalExtra.current.sheet).thread(tintAt(1)).padding(horizontal = 15.dp, vertical = 11.dp), Arrangement.spacedBy(2.dp)) {
            Text(to.author.ifBlank { s(Res.string.talk_someone) }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(remember(to) { plain(to.text) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Field(text, { onText(it.take(2000)) }, s(if (to == null) Res.string.talk_comment_label else Res.string.talk_answer_label), lines = 4)
    }
}

/** The colour of an answer's line tells how deep in the conversation it is. None of them is red, which would look like a warning. */
private fun tintAt(depth: Int) = LINES[(depth - 1).coerceAtLeast(0) % LINES.size]

private val LINES = listOf(0xFF3E8A7B, 0xFF7E68C4, 0xFF4585B5, 0xFFB07F3D).map { Color(it) }

private fun Modifier.thread(color: Color) = drawBehind { drawRect(color, size = Size(3.dp.toPx(), size.height)) }

@Composable
private fun Branch(said: Said, depth: Int, folded: MutableMap<String, Boolean>, onAnswer: ((Comment) -> Unit)?) {
    val id = said.voice.id
    val hidden = folded[id] == true
    Column {
        Words(said, depth, hidden, onAnswer) { folded[id] = !hidden }
        if (said.answers.isNotEmpty()) AnimatedVisibility(!hidden) {
            // Deep conversations stop moving in, or a phone would have no room left for the words.
            Column(Modifier.padding(start = if (depth < 3) 12.dp else 0.dp, top = 8.dp), Arrangement.spacedBy(8.dp)) {
                for (a in said.answers) key(a.voice.id) { Branch(a, depth + 1, folded, onAnswer) }
            }
        }
    }
}

@Composable
private fun Words(said: Said, depth: Int, hidden: Boolean, onAnswer: ((Comment) -> Unit)?, onFold: () -> Unit) {
    val ui = LocalUi.current
    val v = said.voice
    val c = MaterialTheme.colorScheme
    val feel = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    val more = s(Res.string.more)
    val name = v.author.ifBlank { s(Res.string.talk_someone) }.take(60)
    val color = tintAt(depth)
    val person = { ui.host.open(ui.slot.config.personLink(v.by)); Unit }
    Box {
        Row(
            Modifier.fillMaxWidth().then(if (depth == 0) Modifier else Modifier.clip(MaterialTheme.shapes.extraSmall).background(color.copy(alpha = 0.09f)).thread(color).padding(start = 14.dp, end = 12.dp, top = 11.dp, bottom = 5.dp))
                .pointerInput(v.id) {
                    // With a mouse the same menu opens where everyone looks for one.
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; menu = true } } }
                }.pointerInput(v.id) { detectTapGestures(onLongPress = { feel.performHapticFeedback(HapticFeedbackType.LongPress); menu = true }) }
                .semantics { customActions = listOf(CustomAccessibilityAction(more) { menu = true; true }) },
            Arrangement.spacedBy(10.dp),
        ) {
            Face(v, name, if (depth == 0) 34.dp else 28.dp, person)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Row(Modifier.heightIn(min = 22.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f, fill = false).clickable(onClickLabel = s(Res.string.talk_person), onClick = person), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        when (v) {
                            is ThankYou -> {
                                Icon(Icons.Heart, null, Modifier.size(15.dp), tint = LocalExtra.current.good)
                                Text(s(Res.string.talk_sats, grouped(v.sats)), style = MaterialTheme.typography.labelMedium, color = LocalExtra.current.good, maxLines = 1)
                            }
                            is Comment -> {
                                if (v.fromMe) Pill(s(Res.string.talk_you), color = c.primaryContainer, on = c.onPrimaryContainer)
                                v.version?.takeIf { depth == 0 }?.let {
                                    Text(s(Res.string.talk_on), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                                    Pill(it, Modifier.widthIn(max = 110.dp))
                                }
                            }
                        }
                    }
                    Text(ago(v.at), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
                }
                Markdown(v.text, color = c.onSurface, maxBlocks = 60, onLink = { ui.host.open(it) })
                val answer = (v as? Comment)?.let { x -> onAnswer?.let { { it(x) } } }
                if (answer != null || said.answers.isNotEmpty()) Row(Modifier.fillMaxWidth().offset(x = (-8).dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    if (answer != null) Small(s(Res.string.talk_answer), Icons.Reply, onClick = answer) else Spacer(Modifier)
                    if (said.answers.isNotEmpty()) Small(
                        if (!hidden) s(Res.string.talk_hide) else if (said.size == 1) s(Res.string.talk_show_one) else s(Res.string.talk_show, said.size), Icons.Down,
                        Modifier.offset(x = 16.dp), c.onSurfaceVariant, end = true, turned = !hidden, onClick = onFold,
                    )
                } else Spacer(Modifier.height(5.dp))
            }
        }
        DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.medium, containerColor = LocalExtra.current.sheet) {
            @Composable fun row(text: String, icon: ImageVector, act: () -> Unit) = DropdownMenuItem({ Text(text, style = MaterialTheme.typography.bodyLarge) }, { menu = false; act() }, Modifier.heightIn(min = 48.dp), leadingIcon = { Icon(icon, null, Modifier.size(20.dp)) })
            row(s(Res.string.talk_copy), Icons.Copy) { ui.copy((v as? Comment)?.event?.content ?: v.text) }
            if (v is Comment) row(s(Res.string.copy_link), Icons.Link) { ui.copy(ui.slot.config.commentLink(v), said = Res.string.link_copied) }
            row(s(Res.string.talk_person), Icons.Person, person)
        }
    }
}

@Composable
private fun Face(v: Voice, name: String, size: Dp, onClick: () -> Unit) {
    val image = rememberPicture(null, v.picture)
    Box(Modifier.clip(CircleShape).clickable(onClickLabel = s(Res.string.talk_person), role = Role.Button, onClick = onClick).semantics { contentDescription = name }) {
        if (image != null) Image(image, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop) else Avatar(Profile(v.by, v.author), size)
    }
}

/** A word that stands out a little: a version, a number, who someone is. */
@Composable
private fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondaryContainer, on: Color = MaterialTheme.colorScheme.onSecondaryContainer) =
    Text(text, modifier.background(color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp), color = on, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** An action that belongs to one line of text. Small to look at, with room for a thumb around it. */
@Composable
private fun Small(text: String, icon: ImageVector, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, end: Boolean = false, turned: Boolean = false, onClick: () -> Unit) =
    Row(
        modifier.clip(MaterialTheme.shapes.extraSmall).clickable(role = Role.Button, onClick = onClick).heightIn(min = if (LocalCompact.current) 44.dp else 36.dp).padding(horizontal = 8.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        val sign: @Composable () -> Unit = { Icon(icon, null, Modifier.size(if (end) 14.dp else 16.dp).rotate(if (turned) 180f else 0f), tint = color) }
        if (!end) sign()
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        if (end) sign()
    }

/** How long ago, in the words people use. The date once that stops being useful. */
@Composable
private fun ago(at: Long): String {
    val seconds = (LocalUi.current.slot.platform.now() - at).coerceAtLeast(0)
    val days = seconds / 86_400
    return when {
        seconds < 60 -> s(Res.string.ago_now)
        seconds < 3_600 -> s(Res.string.ago_minutes, seconds / 60)
        days < 1 -> s(Res.string.ago_hours, seconds / 3_600)
        days == 1L -> s(Res.string.ago_day)
        days < 14 -> s(Res.string.ago_days, days)
        else -> formatDate(at, LocalHost.current.locale())
    }
}

/** 12 480 with narrow spaces, which reads right in every language slot speaks. */
fun grouped(n: Long) = n.toString().reversed().chunked(3).joinToString("\u202F").reversed()
