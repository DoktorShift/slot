package dev.slot.ui

import dev.slot.core.publish.LoadNotice
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.model.JobKind
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Trouble
import dev.slot.ui.res.*
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun HomeScreen(state: SlotState) = if (state.apps.isEmpty()) Arrive(state) else Apps(state)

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
    Page(centered = true, width = 720.dp, back = false) {
        Notice()
        HangingSloth(Modifier.fillMaxWidth(), 216.dp)
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            Title(s(Res.string.arrive_title), large = true, align = androidx.compose.ui.text.style.TextAlign.Center)
            Lead(s(Res.string.arrive_body), Modifier.widthIn(max = 480.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Primary(s(Res.string.choose_file), ui::addFile, icon = Icons.File)
            if (canDrop) Note(s(Res.string.arrive_drop))
        }
        Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (state.profiles.isEmpty()) Note(s(Res.string.arrive_known))
            FlowRow(horizontalArrangement = Arrangement.Center) {
                Quiet(s(Res.string.open_recovery), ui::openRecovery)
                if (state.profiles.isEmpty()) Quiet(s(Res.string.connect_profile), { ui.nav.go(Route.Connect()) })
            }
        }
    }
}

@Composable
private fun Apps(state: SlotState) {
    val ui = LocalUi.current
    Page(title = s(Res.string.your_apps), width = 760.dp, back = false, actions = { if (!LocalWide.current) Secondary(s(Res.string.add_app), ui::addFile, icon = Icons.Plus) }) {
        Notice()
        if (state.recovery.secretsVersion > 0 && !state.recovery.current && state.apps.any { it.isPublished }) Banner(Tone.Warn, s(Res.string.recovery_nudge_title), s(Res.string.recovery_nudge_body)) {
            Secondary(s(Res.string.recovery_save), { ui.nav.go(Route.SaveRecovery) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (a in state.apps.sortedByDescending { maxOf(it.job?.startedAt ?: 0, it.draft?.addedAt ?: 0, it.live?.publishedAt ?: 0) }) AppCard(a, state)
        }
    }
}

@Composable
private fun AppCard(a: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    Card(Modifier.fillMaxWidth(), onClick = { ui.openApp(a) }, padding = 16.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(a.icon(), a.name, a.id, 60.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(a.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val who = state.profile(a.profileId)?.name?.ifBlank { null }
                val version = (a.draft?.versionName ?: a.live?.versionName)?.let { s(Res.string.version_label, it) }
                Text(listOfNotNull(version, who).joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val (text, tone) = status(a)
            Chip(s(text), tone)
        }
    }
}

fun status(a: SlotApp) = when {
    a.job?.finished == true && a.job?.kind != JobKind.Removal -> Res.string.status_live to Tone.Good
    a.job?.trouble == Trouble.NotAdmitted -> Res.string.status_waiting to Tone.Warn
    a.job?.trouble?.automatic == false -> Res.string.status_attention to Tone.Bad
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
