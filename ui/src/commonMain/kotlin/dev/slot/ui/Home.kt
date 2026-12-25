package dev.slot.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Checked
import dev.slot.core.model.JobKind
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.publish.LoadNotice
import dev.slot.core.publish.Search
import dev.slot.ui.res.*
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun HomeScreen(state: SlotState) = if (state.apps.isEmpty() && state.checked.isEmpty()) Arrive(state) else Apps(state)

/** Said once, when slot had to go back to an older copy of its own records. */
@Composable
private fun Notice() {
    val ui = LocalUi.current
    val notice by ui.slot.notice.collectAsState()
    val lost = when (notice) { LoadNotice.None -> return; LoadNotice.Lost -> true; LoadNotice.Restored -> false }
    Banner(Tone.Warn, s(if (lost) Res.string.notice_lost_title else Res.string.notice_restored_title), s(if (lost) Res.string.notice_lost else Res.string.notice_restored)) {
        if (lost) Secondary(s(Res.string.open_recovery), ui::openRecovery)
        Quiet(s(Res.string.done), { ui.slot.notice.value = LoadNotice.None })
    }
}

@Composable
private fun Arrive(state: SlotState) {
    val ui = LocalUi.current
    val compact = LocalCompact.current
    val choose: @Composable () -> Unit = { Actions(centered = true) { Primary(s(Res.string.choose_file), ui::addFile, icon = Icons.File); Secondary(packLink(state), { ui.nav.go(Route.Pack()) }) } }
    Page(centered = true, width = 720.dp, back = false, action = choose.takeIf { compact }) {
        Notice()
        HangingSloth(Modifier.fillMaxWidth(), 216.dp)
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            Title(s(Res.string.arrive_title), large = true, align = TextAlign.Center)
            Lead(s(Res.string.arrive_body), Modifier.widthIn(max = 480.dp), align = TextAlign.Center)
            if (canDrop && !compact) Note(s(Res.string.arrive_drop))
        }
        if (!compact) choose()
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (state.profiles.isEmpty()) Note(s(Res.string.arrive_known))
            FlowRow(horizontalArrangement = Arrangement.Center) {
                Quiet(s(Res.string.open_recovery), ui::openRecovery)
                if (state.profiles.isEmpty()) Quiet(s(Res.string.connect_profile), { ui.nav.go(Route.Connect()) })
            }
            // Someone who publishes elsewhere already shouldn't think their apps got lost.
            val searches by ui.slot.searches.collectAsState()
            state.profiles.firstOrNull { searches[it.id] != Search.Done }?.let { SearchLine(it.id, true) }
        }
    }
}

/** For everyone whose app is still a project. */
@Composable
private fun packLink(state: SlotState) = s(if (state.settings.asked == "") Res.string.pack_resume else Res.string.pack_none)

/** The apps, below the profile they belong to as soon as there are several, so nobody has to wonder whose app they are looking at. */
@Composable
private fun Apps(state: SlotState) {
    val ui = LocalUi.current
    val begun = { a: SlotApp -> !a.isPublished && !a.removed && a.releases.isEmpty() }
    val sorted = state.apps.sortedByDescending { maxOf(it.job?.startedAt ?: 0, it.draft?.addedAt ?: 0, it.live?.publishedAt ?: 0) }
    val (open, out) = sorted.partition(begun)
    val owners = out.groupBy { it.profileId }
    Page(
        title = s(Res.string.your_apps), width = 720.dp, back = false,
        fab = if (LocalWide.current) null else ({ expanded ->
            ExtendedFloatingActionButton(
                { Text(s(Res.string.add_app), style = MaterialTheme.typography.labelLarge) }, { Icon(Icons.Plus, if (expanded) null else s(Res.string.add_app), Modifier.size(22.dp)) }, ui::addFile,
                expanded = expanded, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }),
        onRefresh = { for (p in state.profiles) ui.slot.look(p.id, 0); for (a in out) ui.slot.refresh(a.id, 0) },
    ) {
        Notice()
        if (state.recovery.secretsVersion > 0 && !state.recovery.current && state.apps.any { it.isPublished }) Banner(Tone.Warn, s(Res.string.recovery_nudge_title), s(Res.string.recovery_nudge_body)) {
            Secondary(s(Res.string.recovery_save), { ui.nav.go(Route.SaveRecovery) })
        }
        if (open.isNotEmpty() || state.checked.isNotEmpty()) Group(title = s(Res.string.home_begun).takeIf { out.isNotEmpty() }) {
            for (c in state.checked.sortedByDescending { it.addedAt }) CheckedRow(c, state)
            for (a in open) AppRow(a, state)
        }
        for ((owner, apps) in owners) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (owners.size > 1) state.profile(owner)?.let { p ->
                Row(Modifier.semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
                    Avatar(p, 24.dp)
                    Text(p.name.ifBlank { s(Res.string.unnamed) }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Group { for (a in apps) AppRow(a, state) }
        }
        Quiet(packLink(state), { ui.nav.go(Route.Pack()) }, Flush)
    }
}

/** A file whose setup was left before it really began. */
@Composable
private fun CheckedRow(c: Checked, state: SlotState) {
    val ui = LocalUi.current
    Entry(
        c.appName, picture = { AppIcon(state.app(c.packageId)?.icon(), c.appName, c.packageId, 52.dp) }, note = { Status(s(Res.string.checked_note), Tone.Neutral) },
        onClick = { ui.run { ui.slot.reopen(c)?.let { ui.nav.go(Route.Check(it)) } ?: run { ui.slot.drop(c.packageId); ui.say(Res.string.checked_gone) } } },
    )
}

@Composable
private fun AppRow(a: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val p = state.profile(a.profileId)
    Entry(a.name, picture = { AppIcon(a.icon(), a.name, a.id, 52.dp) }, note = { Status(where(a, p), status(a, p).second) }, onClick = { ui.openApp(a) })
}

/** Where an app stands, as a sentence: which version is live, on its way or ready. */
@Composable
fun where(a: SlotApp, p: Profile?): String {
    val job = a.job
    val live = a.live?.versionName?.let { spoken(it) }
    val next = (job?.release?.versionName ?: a.draft?.versionName)?.let { spoken(it) }
    return when {
        job?.finished == true && job.kind != JobKind.Removal -> live?.let { s(Res.string.version_card_live, it) } ?: s(Res.string.status_live)
        job != null && !a.atDoor(p) && job.trouble?.needsPerson != true -> if (job.kind == JobKind.Release && next != null) s(Res.string.home_moving, next) else s(Res.string.status_working)
        job != null || a.missing || a.removed -> s(status(a, p).first)
        a.draft != null -> if (a.isPublished) s(Res.string.home_ready, next.orEmpty()) else s(Res.string.version_unfinished)
        else -> live?.let { s(Res.string.version_card_live, it) } ?: s(Res.string.status_live)
    }
}

/** The same in a few words. Waiting only means waiting once the person has asked. */
fun status(a: SlotApp, p: Profile?) = when {
    a.job?.finished == true && a.job?.kind != JobKind.Removal -> Res.string.status_live to Tone.Good
    a.atDoor(p) -> if (p?.admission?.askedAt == null) Res.string.status_ask to Tone.Warn else Res.string.status_waiting to Tone.Neutral
    a.job?.trouble?.needsPerson == true -> Res.string.status_attention to Tone.Bad
    a.job != null && a.job?.finished == false -> Res.string.status_working to Tone.Neutral
    a.missing -> Res.string.status_missing to Tone.Warn
    a.removed -> Res.string.status_removed to Tone.Neutral
    a.draft != null -> (if (a.isPublished) Res.string.status_update else Res.string.status_draft) to Tone.Neutral
    else -> Res.string.status_live to Tone.Good
}

private const val FRAMES = 18
private const val COLUMNS = 6

/** The sloth on its line, swinging very slightly. One of four places where it appears. */
@Composable
fun HangingSloth(modifier: Modifier = Modifier, height: Dp, moving: Boolean = true) {
    val sheet = imageResource(Res.drawable.sloth_swing)
    val calm = LocalCalm.current || !moving
    var frame by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(calm) { if (!calm) while (true) withInfiniteAnimationFrameMillis { frame = (it % 5200) / 5200f * FRAMES } }
    Box(modifier.height(height), Alignment.TopCenter) {
        val x = LocalExtra.current
        // The claws close around the rope at this share of the frame's height.
        RopeLine(Modifier.fillMaxWidth().height(20.dp).offset(y = height * ROPE_AT - 5.dp))
        val fw = sheet.width / COLUMNS
        val fh = sheet.height / (FRAMES / COLUMNS)
        Canvas(Modifier.size(height * (fw.toFloat() / fh), height)) {
            // Blending neighbouring frames keeps the slow movement fluid with few of them.
            fun frame(i: Int, alpha: Float) = drawImage(sheet, IntOffset(i % COLUMNS * fw, i / COLUMNS * fh), IntSize(fw, fh), dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
            val i = frame.toInt().coerceIn(0, FRAMES - 1)
            frame(i, 1f)
            if (!calm) frame((i + 1) % FRAMES, (frame - i).coerceIn(0f, 1f))
        }
    }
}

const val ROPE_AT = 0.151f

@Composable
fun Sloth(resource: org.jetbrains.compose.resources.DrawableResource, height: Dp, modifier: Modifier = Modifier) = Image(painterResource(resource), null, modifier.height(height))
