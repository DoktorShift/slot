package dev.slot.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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

internal class Writing(val to: Comment?)

@Composable
fun Talk(app: SlotApp, profile: Profile?, looks: Int = 0) {
    val ui = LocalUi.current
    val read = ui.conversation(app, profile)
    var writing by remember { mutableStateOf<Writing?>(null) }
    val folded = remember(app.id) { mutableStateMapOf<String, Boolean>() }
    val t = read.feedback
    LaunchedEffect(read, looks) { read.refresh() }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(s(Res.string.talk_title), Modifier.weight(1f))
            if (read.loading) LoadingIndicator(Modifier.size(24.dp))
            if (profile != null && t != null) Small(s(Res.string.talk_write), Icons.Pencil) { writing = Writing(null) }
        }
        if (read.failed && !read.loading) FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
            Note(s(if (t == null) Res.string.talk_offline else Res.string.insight_cached))
            Quiet(s(Res.string.retry), read::refresh)
        }
        if (t == null) return@Column
        if (t.thanksSats > 0) Fact(Icons.Heart, s(Res.string.talk_thanks, grouped(t.thanksSats)), Tone.Good)
        if (t.reports.isNotEmpty()) {
            Fact(Icons.Alert, s(Res.string.talk_reports, t.reports.size), Tone.Warn)
            for (r in t.reports.filter { it.isNotEmpty() }.distinct().take(3)) Text("“${r.take(300)}”", Modifier.padding(start = 31.dp, bottom = 6.dp), style = MaterialTheme.typography.bodyMedium)
        }
        if (t.threads.isEmpty()) Card { Note(s(Res.string.talk_none)) }
        else {
            for (said in t.threads.take(2)) key(said.voice.id) {
                Card(Modifier.fillMaxWidth(), padding = 16.dp) {
                    Branch(said, 0, folded, if (profile == null) null else { c -> writing = Writing(c) }, read.drafts, preview = true)
                }
            }
            Secondary(s(Res.string.inbox_show), { ui.nav.go(Route.Comments(app.id)) }, Modifier.fillMaxWidth(), icon = Icons.Bubble)
        }
    }
    writing?.let { ComposeComment(app, it, read) { writing = null } }
}

@Composable
internal fun ComposeComment(app: SlotApp, writing: Writing, read: Ui.Conversation, close: () -> Unit) {
    val to = writing.to
    val id = to?.id.orEmpty()
    Write(app, to, read.drafts[id].orEmpty(), { read.drafts[id] = it }, close) { new ->
        read.drafts.remove(id)
        read.sent(new)
        close()
    }
}

/** A sheet to write in. An answer shows what it answers, so nobody has to remember it. */
@Composable
private fun Write(app: SlotApp, to: Comment?, text: String, onText: (String) -> Unit, onClose: () -> Unit, onSent: (Comment) -> Unit) {
    val ui = LocalUi.current
    var busy by remember { mutableStateOf(false) }
    Dialog(if (to == null) s(Res.string.talk_comment) else s(Res.string.inbox_replying, to.author.ifBlank { s(Res.string.talk_someone) }.take(40)), { if (!busy) onClose() }, s(if (to == null) Res.string.talk_send_comment else Res.string.talk_send), {
        busy = true
        ui.run {
            try {
                val sent = if (to == null) ui.slot.comment(app.id, text) else ui.slot.reply(app.id, to, text)
                if (sent != null) { onSent(sent); ui.say(if (to == null) Res.string.talk_comment_sent else Res.string.talk_sent) } else ui.say(Res.string.error_unsent)
            } finally { busy = false }
        }
    }, enabled = text.isNotBlank(), busy = busy) {
        if (to != null) Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(LocalExtra.current.sheet).thread(LocalExtra.current.good).padding(horizontal = 15.dp, vertical = 11.dp), Arrangement.spacedBy(2.dp)) {
            Text(to.author.ifBlank { s(Res.string.talk_someone) }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(remember(to) { plain(to.text) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Field(text, { onText(it.take(2000)) }, s(if (to == null) Res.string.talk_comment_label else Res.string.talk_answer_label), lines = 4, enabled = !busy)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (LocalCompact.current) Quiet(s(Res.string.close), onClose, Flush, enabled = !busy)
            Spacer(Modifier.weight(1f))
            Text("${text.length} / 2000", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun Modifier.thread(color: Color) = drawBehind { drawRect(color, size = Size(3.dp.toPx(), size.height)) }

@Composable
internal fun Branch(
    said: Said, depth: Int, folded: MutableMap<String, Boolean>, onAnswer: ((Comment) -> Unit)?,
    drafts: Map<String, String>, preview: Boolean = false, parent: String? = null, docked: Boolean = false, target: String? = null,
) {
    val v = said.voice
    val hidden = folded[v.id] ?: (preview && depth == 0)
    val color = if (v is Comment && v.fromMe) MaterialTheme.colorScheme.primary else LocalExtra.current.good
    val shape = MaterialTheme.shapes.medium
    val background = if (v is Comment && v.fromMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val focus = remember { BringIntoViewRequester() }
    LaunchedEffect(target) { if (v.id == target) focus.bringIntoView() }
    val message = Modifier.bringIntoViewRequester(focus)
    val cap = if (LocalCompact.current) 1 else 2
    Column(Modifier.fillMaxWidth()) {
        Box(if (depth == 0) message else message.clip(shape).background(background.copy(alpha = .46f)).thread(color).padding(horizontal = 12.dp, vertical = 6.dp)) {
            Words(said, parent, hidden, !drafts[v.id].isNullOrBlank(), if (docked && (target == null || v.id == target)) null else onAnswer) { folded[v.id] = !hidden }
        }
        if (said.answers.isNotEmpty()) AnimatedVisibility(!hidden) {
            Column(Modifier.padding(start = if (depth < cap) 14.dp else 0.dp, top = 10.dp), Arrangement.spacedBy(10.dp)) {
                for (a in said.answers) key(a.voice.id) {
                    Branch(a, depth + 1, folded, onAnswer, drafts, parent = v.author.ifBlank { s(Res.string.talk_someone) }, docked = docked, target = target)
                }
            }
        }
    }
}

@Composable
private fun Words(said: Said, parent: String?, hidden: Boolean, draft: Boolean, onAnswer: ((Comment) -> Unit)?, onFold: () -> Unit) {
    val ui = LocalUi.current
    val v = said.voice
    val c = MaterialTheme.colorScheme
    val feel = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    val name = v.author.ifBlank { s(Res.string.talk_someone) }.take(60)
    val more = s(Res.string.inbox_more, name)
    val person = { ui.host.open(ui.slot.config.personLink(v.by)); Unit }
    Column(Modifier.fillMaxWidth()
        .pointerInput(v.id) {
            awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; menu = true } } }
        }.pointerInput(v.id) { detectTapGestures(onLongPress = { feel.performHapticFeedback(HapticFeedbackType.LongPress); menu = true }) },
        Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClickLabel = s(Res.string.talk_person), onClick = person)
                .heightIn(min = 48.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Face(v, if (parent == null) 42.dp else 34.dp)
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (v is Comment && v.fromMe) Pill(s(Res.string.talk_you), color = c.primaryContainer, on = c.onPrimaryContainer)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(ago(v.at), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        if (v is Comment) v.version?.let { Pill(it, Modifier.weight(1f, fill = false)) }
                        if (v is ThankYou) {
                            Icon(Icons.Heart, null, Modifier.size(15.dp), tint = LocalExtra.current.good)
                            Text(s(Res.string.talk_sats, grouped(v.sats)), style = MaterialTheme.typography.titleSmall, color = LocalExtra.current.good)
                        }
                    }
                }
            }
            Box {
                IconAction(Icons.More, more, Modifier.size(48.dp)) { menu = true }
                DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.medium, containerColor = LocalExtra.current.sheet) {
                    @Composable fun row(text: String, icon: ImageVector, act: () -> Unit) = DropdownMenuItem({ Text(text, style = MaterialTheme.typography.bodyLarge) }, { menu = false; act() }, Modifier.heightIn(min = 48.dp), leadingIcon = { Icon(icon, null, Modifier.size(20.dp)) })
                    row(s(Res.string.talk_copy), Icons.Copy) { ui.copy((v as? Comment)?.event?.content ?: v.text) }
                    if (v is Comment) row(s(Res.string.copy_link), Icons.Link) { ui.copy(ui.slot.config.commentLink(v), said = Res.string.link_copied) }
                    row(s(Res.string.talk_person), Icons.Person, person)
                }
            }
        }
        if (parent != null) Text(s(Res.string.inbox_to, parent), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Markdown(v.text, color = c.onSurface, maxBlocks = 60, onLink = ui::follow)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            if (v is Comment && onAnswer != null) Small(s(if (draft) Res.string.inbox_draft else Res.string.talk_answer), Icons.Reply,
                color = c.primary) { onAnswer(v) }
            if (said.answers.isNotEmpty()) Small(
                if (!hidden) s(Res.string.talk_hide) else if (said.size == 1) s(Res.string.inbox_one) else s(Res.string.inbox_replies, said.size), Icons.Down,
                color = c.onSurfaceVariant, end = true, turned = !hidden, onClick = onFold)
        }
    }
}

@Composable
internal fun Face(v: Voice, size: Dp) {
    val image = rememberPicture(null, v.picture, size)
    if (image != null) Image(image, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    else Avatar(Profile(v.by, v.author), size)
}

/** A word that stands out a little: a version, a number, who someone is. */
@Composable
internal fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondaryContainer, on: Color = MaterialTheme.colorScheme.onSecondaryContainer) =
    Text(text, modifier.background(color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp), color = on, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** An action that belongs to one line of text. Small to look at, with room for a thumb around it. */
@Composable
private fun Small(text: String, icon: ImageVector, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, end: Boolean = false, turned: Boolean = false, onClick: () -> Unit) =
    Row(
        modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
    ) {
        val sign: @Composable () -> Unit = { Icon(icon, null, Modifier.size(if (end) 14.dp else 16.dp).rotate(if (turned) 180f else 0f), tint = color) }
        if (!end) sign()
        Text(text, color = color, style = MaterialTheme.typography.titleSmall)
        if (end) sign()
    }

/** How long ago, in the words people use. The date once that stops being useful. */
@Composable
internal fun ago(at: Long): String {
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
