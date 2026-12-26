package dev.slot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.net.Comment
import dev.slot.core.net.ConversationItem
import dev.slot.core.net.Feedback
import dev.slot.core.net.ThankYou
import dev.slot.core.net.Voice
import dev.slot.core.net.conversations
import dev.slot.ui.res.*

/** A list and its open conversation share a window when they can both fit. */
@Composable
fun CommentsScreen(app: SlotApp, profile: Profile?, route: Route.Comments) {
    val ui = LocalUi.current
    val read = ui.conversation(app, profile)
    val feedback = read.feedback
    val threads = remember(feedback) { feedback?.conversations().orEmpty() }
    var query by rememberSaveable { mutableStateOf("") }
    var pending by rememberSaveable { mutableStateOf(route.unanswered) }
    var version by rememberSaveable { mutableStateOf(route.version) }
    var selectedId by rememberSaveable { mutableStateOf(route.thread) }
    var writing by remember(route) { mutableStateOf<Writing?>(null) }
    val matches = remember(threads, query, pending, version) {
        threads.mapNotNull { thread -> thread.match(query.trim(), pending, version)?.let { thread to it } }
    }
    val active = LocalActive.current
    LaunchedEffect(active, read) {
        if (active) {
            ui.lift = 0.dp
            if (read.feedback == null && !read.failed) read.refresh()
        }
    }
    val reply: ((Comment) -> Unit)? = if (profile == null) null else { comment -> writing = Writing(comment) }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), Alignment.TopCenter) {
        val paneWidth = maxWidth
        val split = maxWidth >= 760.dp && LocalDensity.current.fontScale <= 1.4f
        val inThread = !split && route.thread != null
        val current = matches.find { it.first.thread.voice.id == selectedId } ?: matches.firstOrNull()
        val selected = if (inThread) threads.find { it.thread.voice.id == route.thread } else current?.first
        val target = if (inThread) route.match else current?.second?.id
        val edge = if (split) 24.dp else 16.dp
        val c = MaterialTheme.colorScheme
        Column(Modifier.widthIn(max = if (split) 1120.dp else 680.dp).fillMaxSize().padding(horizontal = edge).padding(bottom = 12.dp), Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Icons.Back, s(Res.string.back), onClick = ui.nav::back)
                Column(Modifier.weight(1f)) {
                    Heading(s(if (inThread) Res.string.inbox_thread else Res.string.insight_comments))
                    Text(app.name, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!inThread) {
                    if (read.loading) LoadingIndicator(Modifier.size(28.dp))
                    else IconAction(Icons.Refresh, s(Res.string.insight_check), onClick = read::refresh)
                    if (profile != null && feedback != null) {
                        if (LocalCompact.current) IconAction(Icons.Pencil, s(Res.string.talk_comment)) { writing = Writing(null) }
                        else Secondary(s(Res.string.talk_comment), { writing = Writing(null) }, icon = Icons.Pencil)
                    }
                }
            }
            if (read.failed && !read.loading) Fact(Icons.CloudOff, s(if (feedback == null) Res.string.talk_offline else Res.string.insight_cached), Tone.Warn)
            if (feedback == null) return@Column
            Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(18.dp)) {
                if (!inThread) {
                    Column(if (split) Modifier.width((paneWidth * .39f).coerceIn(320.dp, 390.dp)) else Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                        Filters(feedback, query, pending, version, { query = it }, { pending = it }, { version = it })
                        if (matches.isEmpty()) {
                            Note(s(when {
                                threads.isEmpty() -> Res.string.talk_none
                                pending && version == null && query.isBlank() -> Res.string.inbox_answered
                                else -> Res.string.inbox_nothing
                            }))
                            if (pending || version != null || query.isNotEmpty()) Quiet(s(Res.string.inbox_reset), { query = ""; version = null; pending = false })
                        }
                        key(query, pending, version) {
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(matches, key = { it.first.thread.voice.id }) { (item, match) ->
                                    ThreadPreview(item, match, split && selected == item, read) {
                                        val id = item.thread.voice.id
                                        selectedId = id
                                        if (!split) ui.nav.go(Route.Comments(app.id, version, id, pending, match.id))
                                    }
                                }
                            }
                        }
                    }
                }
                if ((split || inThread) && selected != null) {
                    key(selected.thread.voice.id) {
                        ThreadPane(selected, target, read, profile, split, reply)
                    }
                } else if (inThread) Note(s(Res.string.inbox_unavailable))
            }
        }
        writing?.let { ComposeComment(app, it, read) { writing = null } }
    }
}

@Composable
private fun Filters(
    feedback: Feedback, query: String, pending: Boolean, version: String?,
    search: (String) -> Unit, pendingOnly: (Boolean) -> Unit, chooseVersion: (String?) -> Unit,
) {
    OutlinedTextField(query, { search(it.take(160)) }, Modifier.fillMaxWidth(), singleLine = true,
        shape = MaterialTheme.shapes.large, label = { Text(s(Res.string.inbox_search), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Search, null) },
        trailingIcon = if (query.isBlank()) null else ({ IconAction(Icons.Close, s(Res.string.remove)) { search("") } }))
    val versions = remember(feedback) { feedback.comments.filterNot { it.fromMe }.mapNotNull { it.version }.distinct() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        FilterChip(!pending, { pendingOnly(false) }, { Text(s(Res.string.inbox_all)) },
            leadingIcon = if (pending) null else ({ Icon(Icons.Check, null, Modifier.size(16.dp)) }))
        FilterChip(pending, { pendingOnly(true) }, { Text(s(Res.string.inbox_open)) },
            leadingIcon = if (!pending) null else ({ Icon(Icons.Check, null, Modifier.size(16.dp)) }))
        if (versions.isNotEmpty() || version != null) Box {
            var open by remember { mutableStateOf(false) }
            FilterChip(version != null, { open = true }, { Text(version ?: s(Res.string.insight_versions), Modifier.widthIn(max = 112.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { Icon(Icons.Down, null, Modifier.size(15.dp)) })
            DropdownMenu(open, { open = false }) {
                for (name in listOf(null) + versions) DropdownMenuItem(
                    text = { Text(name ?: s(Res.string.inbox_any), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    onClick = { chooseVersion(name); open = false },
                    trailingIcon = if (name == version) ({ Icon(Icons.Check, null) }) else null)
            }
        }
    }
}

@Composable
private fun RowScope.ThreadPane(
    selected: ConversationItem, target: String?, read: Ui.Conversation, profile: Profile?, split: Boolean, reply: ((Comment) -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    val folded = remember(target) { mutableStateMapOf<String, Boolean>() }
    Column(Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.large).background(LocalExtra.current.sheet)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(if (split) 22.dp else 14.dp)) {
            Branch(selected.thread, 0, folded, reply, read.drafts, docked = true, target = target)
        }
        val recipient = selected.posts.find { it.id == target } ?: selected.thread.voice
        if (recipient is Comment && profile != null && reply != null) {
            Line()
            Row(Modifier.fillMaxWidth().padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Avatar(profile, 36.dp)
                val draft = read.drafts[recipient.id]
                Surface({ reply(recipient) }, Modifier.weight(1f).heightIn(min = 52.dp), shape = MaterialTheme.shapes.large,
                    color = c.primaryContainer, contentColor = c.onPrimaryContainer) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Icon(Icons.Reply, null, Modifier.size(19.dp))
                        Text(if (draft.isNullOrBlank()) s(Res.string.inbox_replying, recipient.author.ifBlank { s(Res.string.talk_someone) })
                            else s(Res.string.inbox_draft) + " · " + draft, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadPreview(item: ConversationItem, voice: Voice, chosen: Boolean, read: Ui.Conversation, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = voice.author.ifBlank { s(Res.string.talk_someone) }
    Surface(onClick, Modifier.fillMaxWidth().semantics { selected = chosen }, shape = MaterialTheme.shapes.large,
        color = if (chosen) c.primaryContainer else LocalExtra.current.sheet, contentColor = c.onSurface,
        border = if (chosen) androidx.compose.foundation.BorderStroke(1.5.dp, c.primary) else null) {
        Column(Modifier.padding(15.dp), Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Face(voice, 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(if (voice is Comment && voice.fromMe) s(Res.string.talk_you) else name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ago(voice.at), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (voice is Comment) voice.version?.let { Pill(it, Modifier.widthIn(max = 80.dp)) }
                if (voice is ThankYou) Icon(Icons.Heart, s(Res.string.thanks), tint = LocalExtra.current.good)
                Icon(Icons.Forward, null, Modifier.size(16.dp), tint = if (chosen) c.primary else c.onSurfaceVariant)
            }
            Text(remember(voice) { plain(voice.text) }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val replies = item.thread.size
            val draft = !read.drafts[voice.id].isNullOrBlank()
            if (draft || replies > 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (replies > 0) {
                    Icon(Icons.Bubble, null, Modifier.size(16.dp), tint = c.primary)
                    Text(if (replies == 1) s(Res.string.inbox_one) else s(Res.string.inbox_replies, replies), style = MaterialTheme.typography.labelMedium, color = c.primary)
                }
                if (draft) Pill(s(Res.string.inbox_draft), color = LocalExtra.current.warnSoft, on = LocalExtra.current.warn)
            }
        }
    }
}
