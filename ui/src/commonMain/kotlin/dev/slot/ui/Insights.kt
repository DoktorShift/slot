package dev.slot.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.net.GitHubDownloads
import dev.slot.core.net.GitHubFile
import dev.slot.core.net.Insights
import dev.slot.core.net.Weeks
import dev.slot.core.net.conversations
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

/** Two layers of hills behind the same felt sloth on the app page and in Insights. */
@Composable
private fun Grove(small: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val size = if (small) 102.dp else if (LocalCompact.current) 114.dp else 134.dp
    Box(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF123C37), Color(0xFF286250))))) {
        Canvas(Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val unit = size.toPx()
            val x = w - unit * .63f
            drawCircle(Color(0xFFFFD998), unit * .39f, Offset(x + unit * .08f, h * .46f))
            fun hill(start: Float, high: Float, color: Color) {
                val path = Path().apply {
                    moveTo(w - unit * start, h)
                    cubicTo(w - unit, h * .82f, w - .45f * unit, h * high, w, h * high)
                    lineTo(w, h)
                    close()
                }
                drawPath(path, color)
            }
            hill(2.4f, .43f, Color(0xFF568963))
            hill(1.9f, .68f, Color(0xFF396E52))
            hill(1.38f, .84f, Color(0xFF194C43))
            for ((dx, y) in listOf(1.11f to .24f, 1.08f to .54f, .11f to .2f)) {
                val center = Offset(w - dx * unit, h * y)
                val r = 3.dp.toPx()
                drawLine(Color(0xFFFFE6B9), center - Offset(r, 0f), center + Offset(r, 0f), 1.6.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFFFFE6B9), center - Offset(0f, r), center + Offset(0f, r), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
        Sloth(Res.drawable.sloth_grow, size, Modifier.align(Alignment.BottomEnd).padding(end = size * .15f, bottom = 5.dp))
        Column(Modifier.fillMaxWidth().heightIn(min = size + 22.dp).padding(start = 20.dp, end = size * 1.23f, top = 17.dp, bottom = 17.dp),
            Arrangement.spacedBy(4.dp, Alignment.CenterVertically), content = content)
    }
}

@Composable
private fun GroveLabel(text: String, forward: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Chart, null, Modifier.size(18.dp), tint = Color(0xFFFFDB99))
        Text(text, Modifier.weight(1f, fill = false), color = Color(0xFFFFE1A8), style = MaterialTheme.typography.titleSmall)
        if (forward) Icon(Icons.Forward, null, Modifier.size(14.dp), tint = Color.White)
    }
}

@Composable
fun InsightsPreview(app: SlotApp, conversation: Ui.Conversation) {
    val ui = LocalUi.current
    val trend = insights(app, conversation).replies?.weeks?.takeIf { it.recent + it.previous > 0 && !conversation.failed }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
        Surface({ ui.nav.go(Route.Insights(app.id)) }) {
            Grove(true) {
                GroveLabel(s(Res.string.insights), true)
                val title = when {
                    trend == null -> published(app.releases.size)
                    trend.recent == 1 -> s(Res.string.insight_trend_one)
                    else -> s(Res.string.insight_trend, trend.recent)
                }
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                val note = if (trend == null) latest(app) else s(Res.string.insight_then, trend.previous)
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD8EDE3))
            }
        }
        val feedback = conversation.feedback
        val waiting = remember(feedback) { feedback?.conversations()?.sumOf { it.waiting.size } ?: 0 }
        Surface({ ui.nav.go(Route.Comments(app.id)) }, Modifier.fillMaxWidth(), color = LocalExtra.current.sheet) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 2.dp).heightIn(min = 48.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Bubble, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(s(Res.string.insight_comments), style = MaterialTheme.typography.titleSmall)
                    }
                    if (waiting > 0 && !conversation.failed) Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) {
                        ui.nav.go(Route.Comments(app.id, unanswered = true))
                    }, contentAlignment = Alignment.Center) {
                        Pill(s(Res.string.inbox_open) + " · $waiting")
                    }
                }
                Icon(Icons.Forward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
    Page(barTitle = s(Res.string.insights), width = 1050.dp, actions = {
        Quiet(s(Res.string.insight_check), ::refresh, enabled = !conversation.loading)
    }) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 756.dp && LocalDensity.current.fontScale <= 1.4f
            val overview: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.clip(MaterialTheme.shapes.large)) {
                        Grove(false) {
                            GroveLabel(s(Res.string.insights))
                            Text(app.name, style = MaterialTheme.typography.displaySmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(published(app.releases.size), color = Color.White, style = MaterialTheme.typography.titleMedium)
                            latest(app)?.let { Text(it, color = Color(0xFFD8EDE3), style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    if (conversation.loading) Note(s(Res.string.insight_wait))
                    else if (conversation.failed) Fact(Icons.CloudOff, s(if (replies == null) Res.string.talk_offline else Res.string.insight_cached), Tone.Warn)
                    Activity(data)
                }
            }
            val community: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (replies != null) Community(app, replies)
                    var about by remember { mutableStateOf(false) }
                    Group {
                        Entry(s(Res.string.insight_explain), icon = Icons.Info, onClick = { about = true })
                    }
                    if (about) Dialog(s(Res.string.insight_explain), { about = false }) {
                        Lead(s(Res.string.insight_scope))
                        Note(s(Res.string.insight_private))
                    }
                    DeveloperDetails(app)
                }
            }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Box(Modifier.weight(1.24f)) { overview() }
                Box(Modifier.weight(1f)) { community() }
            } else Column(verticalArrangement = Arrangement.spacedBy(18.dp)) { overview(); community() }
        }
    }
}

@Composable
private fun Community(app: SlotApp, replies: Insights.Replies) {
    val ui = LocalUi.current
    Card(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Heading(s(Res.string.talk_title))
            if (replies.count > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(grouped(replies.count.toLong()), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                    Note(if (replies.profiles == 1) s(Res.string.insight_person) else s(Res.string.insight_people, replies.profiles))
                }
                Primary(s(Res.string.inbox_read), { ui.nav.go(Route.Comments(app.id)) }, Modifier.fillMaxWidth(), icon = Icons.Bubble)
            } else {
                Note(s(Res.string.insight_no_words))
                Secondary(s(if (ui.host.hasShareSheet) Res.string.share else Res.string.copy_link), {
                    val url = ui.appLink(app.id)
                    if (ui.host.hasShareSheet) ui.host.share(url) else ui.copy(url, said = Res.string.link_copied)
                }, icon = Icons.Link)
            }
            if (replies.thanks.isNotEmpty()) Fact(Icons.Heart, "${s(Res.string.insight_thanks)} · ${replies.thanks.size} · ${s(Res.string.talk_sats, grouped(replies.sats))}", Tone.Good)
        }
    }
    if (replies.count > 0) {
        var limit by remember(app.id) { mutableIntStateOf(5) }
        val named = app.releases.filter { replies.forVersion(it) > 0 }
        Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.insight_by_version))
            Spacer(Modifier.height(8.dp))
            for (r in named.take(limit)) {
                val count = replies.forVersion(r)
                val name = r.versionName.trim()
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { ui.nav.go(Route.Comments(app.id, version = name)) }
                    .heightIn(min = 54.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Text(name, Modifier.weight(.85f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.weight(1.4f).height(9.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / replies.count).background(LocalExtra.current.good, CircleShape))
                    }
                    Text(count.toString(), style = MaterialTheme.typography.titleMedium)
                    Icon(Icons.Forward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (replies.unassigned > 0) Note(s(Res.string.insight_other) + " · ${replies.unassigned}")
            if (named.size > limit) Quiet(s(Res.string.insight_more), { limit += 10 }, Flush)
        }
    }
}

@Composable
private fun Activity(data: Insights) {
    val comments = data.replies?.weeks
    var showComments by remember(comments != null) { mutableStateOf(comments != null && comments.total > 0) }
    val weeks = if (showComments && comments != null) comments else data.versions
    val c = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), padding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Heading(s(Res.string.insight_period), Modifier.weight(1f))
                Text(weeks.total.toString(), style = MaterialTheme.typography.headlineLarge, color = c.primary)
            }
            if (comments != null) Row(Modifier.fillMaxWidth().background(c.surfaceContainer, CircleShape).padding(4.dp)) {
                for (choice in listOf(true, false)) {
                    val on = choice == showComments
                    Surface({ showComments = choice }, Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = on },
                        shape = CircleShape, color = if (on) c.primary else Color.Transparent, contentColor = if (on) c.onPrimary else c.onSurfaceVariant) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (choice) Icons.Bubble else Icons.Box, null, Modifier.size(18.dp))
                            Text(s(if (choice) Res.string.insight_comments else Res.string.insight_versions), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            } else Note(s(Res.string.insight_versions))
            Chart(weeks)
            if (data.replies != null && comments == null) Note(s(Res.string.insight_limited))
        }
    }
}

/** Equal seven-day windows on a shared zero baseline. Selecting a column reveals its dates. */
@Composable
private fun Chart(weeks: Weeks) {
    val c = MaterialTheme.colorScheme
    val labels = listOf(Res.string.insight_week_1, Res.string.insight_week_2, Res.string.insight_week_3, Res.string.insight_week_4)
    val largest = weeks.counts.max().coerceAtLeast(1)
    var chosen by remember(weeks) { mutableIntStateOf(3) }
    val locale = LocalHost.current.locale()
    val line = LocalExtra.current.hairline
    val spaceForValue = 34.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().padding(top = spaceForValue).height(104.dp)) {
            for (i in 0..3) {
                val y = size.height * i / 3
                drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            weeks.counts.forEachIndexed { index, count ->
                val on = index == chosen
                val color = if (on) c.primary else LocalExtra.current.good
                Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(role = Role.RadioButton) { chosen = index }
                    .semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.height(104.dp + spaceForValue), Arrangement.Bottom, Alignment.CenterHorizontally) {
                        Text(count.toString(), color = color, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(5.dp))
                        if (count > 0) Box(Modifier.fillMaxWidth(.54f).height(104.dp * (count.toFloat() / largest))
                            .background(color, RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp)))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(s(labels[index]), Modifier.background(if (on) c.primaryContainer else Color.Transparent, CircleShape).padding(horizontal = 6.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().background(c.surfaceContainerLow, MaterialTheme.shapes.medium).padding(14.dp)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(weeks.counts[chosen].toString(), style = MaterialTheme.typography.headlineLarge, color = c.primary)
        Column(Modifier.weight(1f)) {
            val range = s(Res.string.insight_selected, formatDate(weeks.start(chosen), locale), formatDate(weeks.end(chosen), locale))
            Text(if (chosen == 3) s(Res.string.insight_week) else s(labels[chosen]), style = MaterialTheme.typography.titleSmall)
            Text(range, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            if (chosen > 0) Text(s(Res.string.insight_then, weeks.counts[chosen - 1]), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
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
