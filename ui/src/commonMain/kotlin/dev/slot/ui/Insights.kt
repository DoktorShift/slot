package dev.slot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.net.GitHubDownloads
import dev.slot.core.net.GitHubFile
import dev.slot.core.net.Insights
import dev.slot.core.net.Weeks
import dev.slot.ui.res.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun insights(app: SlotApp, conversation: Ui.Conversation): Insights {
    val clock = LocalUi.current.slot.platform
    val read = conversation.feedback
    return remember(app.releases, read) { Insights(app.releases, read, clock.now()) }
}

@Composable
private fun published(n: Int) = if (n == 1) s(Res.string.insight_first) else s(Res.string.insight_many, n)

@Composable
private fun latest(app: SlotApp) = app.live?.publishedAt?.takeIf { it > 0 }?.let {
    s(Res.string.insight_latest, formatDate(it, LocalHost.current.locale()))
}

/** A first release is worth showing even before anybody writes back. */
@Composable
fun InsightsPreview(app: SlotApp, conversation: Ui.Conversation) {
    val ui = LocalUi.current
    val replies = insights(app, conversation).replies
    val trend = replies?.weeks?.takeIf { it.total > 0 && !conversation.failed }
    val colors = MaterialTheme.colorScheme
    Surface({ ui.nav.go(Route.Insights(app.id)) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Sloth(Res.drawable.sloth_grow, 68.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(s(Res.string.insights), style = MaterialTheme.typography.titleLarge)
                if (trend == null) {
                    Text(published(app.releases.size), style = MaterialTheme.typography.titleSmall)
                    latest(app)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                } else {
                    Text(if (trend.recent == 1) s(Res.string.insight_trend_one) else s(Res.string.insight_trend, trend.recent), style = MaterialTheme.typography.titleSmall)
                    Text(s(Res.string.insight_previous, trend.previous), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (trend != null && !LocalCompact.current) {
                val largest = trend.counts.max()
                Row(Modifier.height(36.dp), Arrangement.spacedBy(4.dp), Alignment.Bottom) {
                    trend.counts.forEachIndexed { index, count ->
                        val color = if (index == trend.counts.lastIndex) colors.primary else LocalExtra.current.good
                        Box(Modifier.width(9.dp).fillMaxHeight(count.toFloat() / largest).background(color, CircleShape))
                    }
                }
            }
            Icon(Icons.Forward, null, Modifier.size(18.dp))
        }
    }
}

@Composable
fun InsightsScreen(app: SlotApp, profile: Profile?) {
    val ui = LocalUi.current
    val conversation = ui.conversation(app, profile)
    val data = insights(app, conversation)
    val replies = data.replies
    val active = LocalActive.current
    LaunchedEffect(active, app.isPublished, app.missing) {
        if (active && (!app.isPublished || app.missing)) ui.nav.back()
    }
    fun refresh() {
        conversation.refresh()
        ui.run { ui.slot.refresh(app.id, 0) }
    }
    Page(title = s(Res.string.insights), actions = {
        Quiet(s(Res.string.insight_check), ::refresh, enabled = !conversation.loading)
    }) {
        Card(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Sloth(Res.drawable.sloth_grow, 96.dp)
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Text(app.name, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(published(app.releases.size), style = MaterialTheme.typography.titleMedium)
                    latest(app)?.let { Note(it) }
                }
            }
        }
        if (conversation.loading) Note(s(Res.string.insight_wait))
        else if (conversation.failed) Fact(Icons.CloudOff, s(if (replies == null) Res.string.talk_offline else Res.string.insight_cached), Tone.Warn)
        Activity(data)
        if (replies != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading(s(Res.string.talk_title))
                if (replies.count > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberCard(s(Res.string.insight_comments), replies.count.toString())
                        NumberCard(s(Res.string.insight_profiles), replies.profiles.toString())
                    }
                    VersionComments(app, replies)
                } else {
                    Note(s(Res.string.insight_no_words))
                    Secondary(s(if (ui.host.hasShareSheet) Res.string.share else Res.string.copy_link), {
                        val url = ui.appLink(app.id)
                        if (ui.host.hasShareSheet) ui.host.share(url) else ui.copy(url, said = Res.string.link_copied)
                    }, icon = Icons.Link)
                }
                Note(s(Res.string.insight_scope))
            }
            if (replies.thanks.isNotEmpty()) Group(title = s(Res.string.insight_thanks)) {
                Cell { Fact(Icons.Heart, "${replies.thanks.size}  ·  ${s(Res.string.talk_sats, grouped(replies.sats))}", Tone.Good) }
            }
        }
        Note(s(Res.string.insight_private))
        DeveloperDetails(app)
    }
}

@Composable
private fun RowScope.NumberCard(label: String, value: String) {
    Card(Modifier.weight(1f).semantics(mergeDescendants = true) {}, padding = 16.dp) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

/** Every row has its own label and value, including when there is no bar to draw. */
@Composable
private fun Activity(data: Insights) {
    val comments = data.replies?.weeks
    var showComments by remember(comments != null) { mutableStateOf(comments != null && comments.total > 0) }
    val weeks = if (showComments && comments != null) comments else data.versions
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(s(Res.string.insight_period))
        if (comments != null) Options(listOf(Option(false, s(Res.string.insight_versions)), Option(true, s(Res.string.insight_comments))), showComments, { showComments = it })
        else Note(s(Res.string.insight_versions))
        Chart(weeks)
        if (data.replies != null && comments == null) Note(s(Res.string.insight_limited))
    }
}

@Composable
private fun Chart(weeks: Weeks) {
    val labels = listOf(Res.string.insight_week_four, Res.string.insight_week_three, Res.string.insight_week_two, Res.string.insight_week)
    val largest = weeks.counts.max().coerceAtLeast(1)
    Card(Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            weeks.counts.forEachIndexed { index, count ->
                val current = index == labels.lastIndex
                val color = if (current) MaterialTheme.colorScheme.primary else LocalExtra.current.good
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Text(s(labels[index]), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Box(Modifier.weight(1.2f).height(12.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                        if (count > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / largest).background(color, CircleShape))
                    }
                    Text(count.toString(), Modifier.widthIn(min = 26.dp).wrapContentWidth(Alignment.End), style = MaterialTheme.typography.titleMedium, color = color)
                }
            }
        }
    }
}

@Composable
private fun VersionComments(app: SlotApp, replies: Insights.Replies) {
    var limit by remember(app.id) { mutableIntStateOf(5) }
    val named = app.releases.filter { replies.forVersion(it) > 0 }
    Group(title = s(Res.string.insight_by_version)) {
        for (r in named.take(limit)) VersionRow(r.versionName, replies.forVersion(r))
        if (replies.unassigned > 0) VersionRow(s(Res.string.insight_other), replies.unassigned)
    }
    if (named.size > limit) Quiet(s(Res.string.insight_more), { limit += 10 }, Flush)
}

@Composable
private fun VersionRow(name: String, count: Int) = Cell {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(count.toString(), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DeveloperDetails(app: SlotApp) {
    val live = app.live ?: return
    var open by remember(app.id) { mutableStateOf(false) }
    val section = remember { BringIntoViewRequester() }
    LaunchedEffect(open) { if (open) section.bringIntoView() }
    Group(Modifier.bringIntoViewRequester(section)) {
        Entry(s(Res.string.insight_tech), s(Res.string.version_label, live.versionName), Icons.Box, onClick = { open = !open },
            trailing = { Icon(if (open) Icons.Down else Icons.Forward, null, Modifier.size(18.dp)) })
        if (open) {
            Cell { Detail(s(Res.string.app_id), app.id) }
            if (live.versionCode > 0) Cell { Detail(s(Res.string.insight_build), live.versionCode.toString()) }
            if (live.sha256.isNotBlank()) Cell { Detail(s(Res.string.insight_hash), live.sha256) }
            Cell { Downloads(app.listing.sourceCode) }
        }
    }
}

@Composable
private fun Downloads(source: String) {
    val github = LocalUi.current.github
    val scope = rememberCoroutineScope()
    var link by remember(source) { mutableStateOf(source.takeIf { GitHubDownloads.repository(it) != null }.orEmpty()) }
    var files by remember(link) { mutableStateOf<List<GitHubFile>?>(null) }
    var failed by remember(link) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val valid = GitHubDownloads.repository(link) != null
    var limit by remember(files) { mutableIntStateOf(10) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(s(Res.string.insight_github))
        Note(s(Res.string.insight_github_note))
        Field(link, { link = it.trim() }, s(Res.string.insight_repository), hint = "https://github.com/…", keyboard = KeyboardType.Uri,
            enabled = !busy, error = if (link.isNotEmpty() && !valid) s(Res.string.insight_github_link) else null)
        Secondary(s(Res.string.insight_github_ask), {
            val request = link
            busy = true
            failed = false
            files = null
            scope.launch {
                try {
                    val result = withContext(Dispatchers.Default) { github.check(request) }
                    if (request == link) {
                        failed = result == null
                        files = result
                    }
                } finally {
                    busy = false
                }
            }
        }, enabled = valid && !busy, busy = busy)
        if (failed) Note(s(Res.string.insight_github_failed))
        if (files?.isEmpty() == true) Note(s(Res.string.insight_github_none))
        for (file in files.orEmpty().take(limit)) {
            Line()
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(file.tag, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(grouped(file.downloads), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (files.orEmpty().size > limit) Quiet(s(Res.string.insight_more_files), { limit += 10 }, Flush)
    }
}
