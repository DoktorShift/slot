package dev.slot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.model.Door
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.net.EntryFee
import dev.slot.ui.res.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString

/** After this long an answer is probably waiting on the person's side. */
private const val LATE = 4 * 86_400L

/**
 * The one stretch that depends on a person elsewhere. It says what happens, why, and what comes after, and asks for one thing at a time.
 * Once the request is out there is nothing to press, so the page rests.
 */
@Composable
fun WaitingScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId) ?: return
    val compact = LocalCompact.current
    val asked = profile.admission.askedAt
    val request = remember(app.id, profile.id, app.listing) { ui.slot.accessRequest(app, profile) }
    // Outlives the trip to the browser, even when the phone closes slot meanwhile.
    var opened by rememberSaveable(profile.id) { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var looking by remember { mutableStateOf(false) }

    fun ask() {
        ui.slot.introduce(profile.id)
        if (!ui.host.open(ui.slot.requestLink(request))) ui.copy(request.first + "\n\n" + request.second)
        opened = true
    }
    fun look() = ui.run {
        if (looking) return@run
        looking = true
        try {
            val before = profile.admission.checkedAt
            ui.slot.work(app.id)
            // Long enough to be seen, so that nobody doubts that something happened.
            delay(700)
            val now = withTimeoutOrNull(20_000) { ui.slot.state.first { s -> s.profile(profile.id)?.admission.let { it == null || it.door == Door.Open || it.checkedAt != before } } }
            if (now?.profile(profile.id)?.admission?.door == Door.Closed) ui.say(Res.string.wait_not_yet)
        } finally {
            looking = false
        }
    }

    val quiet = profile.access is Access.OnDevice
    val steps = listOf(
        if (asked != null) Step(s(Res.string.wait_step_asked), s(Res.string.wait_step_asked_on, formatDate(asked, ui.host.locale())), At.Done)
        else Step(s(Res.string.wait_step_ask), s(if (opened) Res.string.wait_step_ask_open else Res.string.wait_step_ask_body), At.Now),
        Step(s(Res.string.wait_step_read), s(Res.string.wait_step_read_body), if (asked != null) At.Now else At.Ahead),
        Step(s(Res.string.wait_step_live, app.name), s(if (quiet) Res.string.wait_step_live_body else Res.string.wait_step_live_approve), At.Ahead),
    )
    val buttons: @Composable () -> Unit = {
        Actions(centered = asked != null) {
            when {
                asked != null -> Secondary(s(Res.string.wait_look), ::look, busy = looking)
                opened -> { Primary(s(Res.string.wait_sent), { ui.run { ui.slot.markAsked(profile.id) } }, icon = Icons.Check); Quiet(s(Res.string.wait_again), ::ask) }
                else -> { Primary(s(Res.string.wait_request), ::ask, icon = Icons.Open); if (!compact) Quiet(s(Res.string.wait_read), { reading = true }) }
            }
        }
    }
    val title = s(if (asked != null) Res.string.wait_asked_title else Res.string.wait_title)
    Page(width = 600.dp, barTitle = app.name, action = buttons.takeIf { compact }) {
        if (asked != null) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            Sloth(Res.drawable.sloth_rest, if (compact) 150.dp else 190.dp)
            Title(title, align = TextAlign.Center)
            Lead(s(if (ui.host.carriesOn) Res.string.wait_asked_body_closed else Res.string.wait_asked_body), Modifier.widthIn(max = 460.dp), align = TextAlign.Center)
        } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(title); Lead(s(Res.string.wait_body)) }

        val now by produceState(ui.slot.platform.now()) { while (true) { delay(20_000); value = ui.slot.platform.now() } }
        if (asked != null && now - asked > LATE) Banner(Tone.Neutral, s(Res.string.wait_late_title), s(Res.string.wait_late_body)) { Secondary(s(Res.string.wait_mine), { ui.host.open(ui.slot.myRequests) }, icon = Icons.Open) }

        Steps(steps)
        if (!compact) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), if (asked != null) Alignment.CenterHorizontally else Alignment.Start) { buttons(); if (asked != null) Looked(now - profile.admission.checkedAt) }
        else if (asked != null) Looked(now - profile.admission.checkedAt)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(28.dp, 24.dp), Alignment.Center) { Icon(Icons.Seal, null, Modifier.size(22.dp), tint = LocalExtra.current.good) }
            Text(s(Res.string.wait_once), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        if (asked == null) Fee()
        Group {
            if (asked != null) Entry(s(Res.string.wait_mine), s(Res.string.wait_mine_note), Icons.Open, onClick = { ui.host.open(ui.slot.myRequests) })
            else if (compact) Entry(s(Res.string.wait_read), icon = Icons.File, onClick = { reading = true })
            // Nothing has reached the store yet, so going back costs nothing.
            Entry(s(Res.string.wait_edit), s(Res.string.wait_edit_note), Icons.Pencil, onClick = { ui.run { ui.slot.cancelJob(app.id) } })
            if (app.releases.isEmpty()) Entry(s(Res.string.wait_other), s(Res.string.wait_other_note), Icons.Person, onClick = { ui.run { ui.slot.cancelJob(app.id); ui.nav.root(Route.Setup(app.id)); ui.nav.go(Route.Connect(app.id)) } })
        }
    }
    if (reading) Dialog(s(Res.string.wait_read), { reading = false }) {
        Card(Modifier.fillMaxWidth()) {
            Text(request.first, style = MaterialTheme.typography.titleSmall)
            Text(request.second, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Actions { Secondary(s(Res.string.wait_copy), { ui.copy(request.first + "\n\n" + request.second); opened = true; reading = false }, icon = Icons.Copy) }
    }
}

/** Shows that slot really is looking. After an hour without a look, slot was closed, and a number would only worry. */
@Composable
private fun Looked(seconds: Long) {
    val minutes = seconds / 60
    if (minutes < 60) Note(if (minutes < 2) s(Res.string.wait_looked_now) else s(Res.string.wait_looked_min, minutes), Modifier.fillMaxWidth(), align = TextAlign.Center)
}

@Composable
private fun Fee() {
    val ui = LocalUi.current
    val fee by produceState<EntryFee?>(null) { value = ui.slot.catalog.entryFee() }
    fee.let { f ->
        if (f == null) FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.wait_terms)); Quiet(s(Res.string.store_terms), { ui.host.open(ui.slot.config.termsPage) }, Flush) }
        else Banner(Tone.Neutral, s(Res.string.wait_fee, "${grouped(f.amount)} ${f.unit}".trim()), null) { f.page?.let { p -> Secondary(s(Res.string.wait_fee_open), { ui.host.open(p) }, icon = Icons.Open) } }
    }
}

enum class At { Done, Now, Ahead }

class Step(val title: String, val text: String?, val at: At)

/** What happens one after the other, knotted into a rope that hangs down. What lies ahead is still pale. */
@Composable
fun Steps(steps: List<Step>, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    steps.forEachIndexed { i, step ->
        val last = i == steps.lastIndex
        val where = s(when (step.at) { At.Done -> Res.string.step_done; At.Now -> Res.string.step_now; At.Ahead -> Res.string.step_ahead })
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = where }.drawBehind {
                val knot = Offset(14.dp.toPx(), 13.dp.toPx())
                if (i > 0) cord(knot.x, 0f, knot.y, if (steps[i - 1].at == At.Done) 1f else PALE, x.rope, x.ropeShade)
                if (!last) cord(knot.x, knot.y, size.height, if (step.at == At.Done) 1f else PALE, x.rope, x.ropeShade)
                when (step.at) {
                    At.Done -> drawCircle(x.good, 13.dp.toPx(), knot)
                    At.Now -> { drawCircle(c.surface, 13.dp.toPx(), knot); drawCircle(c.primary, 11.dp.toPx(), knot, style = Stroke(3.dp.toPx())); drawCircle(c.primary, 4.5.dp.toPx(), knot) }
                    At.Ahead -> { drawCircle(c.surface, 11.dp.toPx(), knot); drawCircle(x.ropeShade, 8.dp.toPx(), knot, style = Stroke(2.dp.toPx())) }
                }
            }.padding(bottom = if (last) 0.dp else 24.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(28.dp, 26.dp), Alignment.Center) { if (step.at == At.Done) Icon(Icons.Check, null, Modifier.size(16.dp), tint = c.surface) }
            Column(Modifier.weight(1f).padding(top = 2.dp), Arrangement.spacedBy(3.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleMedium, color = if (step.at == At.Ahead) c.onSurfaceVariant else c.onSurface)
                step.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
            }
        }
    }
}

private const val PALE = 0.38f

private fun DrawScope.cord(x: Float, from: Float, to: Float, alpha: Float, color: Color, shade: Color) {
    val thick = 5.dp.toPx()
    drawLine(color, Offset(x, from), Offset(x, to), thick, alpha = alpha)
    var y = from + thick
    while (y < to) {
        drawLine(shade, Offset(x - thick * 0.38f, y + thick * 0.34f), Offset(x + thick * 0.38f, y - thick * 0.34f), thick * 0.24f, StrokeCap.Round, alpha = alpha)
        y += thick * 1.7f
    }
}

/** What happened between two states that somebody who isn't looking would like to hear, in words. */
suspend fun news(old: SlotState, new: SlotState): List<Pair<SlotApp, String>> = new.apps.mapNotNull { a ->
    val b = old.app(a.id) ?: return@mapNotNull null
    val p = new.profile(a.profileId)
    val entered = b.atDoor(old.profile(b.profileId)) && p?.admission?.door == Door.Open && old.profile(b.profileId)?.admission?.door != Door.Open
    val needed = a.job?.trouble?.needsPerson == true && b.job?.trouble?.needsPerson != true
    when {
        a.job?.finished == true && b.job?.finished != true -> Res.string.notify_live
        entered -> if (p?.access is Access.OnDevice) Res.string.notify_in else Res.string.notify_in_approve
        // The person's word is all that is missing after a long wait. That deserves better than "needs you".
        needed && a.justIn(p) && p?.access !is Access.OnDevice -> Res.string.notify_in_approve
        needed -> Res.string.notify_attention
        else -> null
    }?.let { a to getString(it, a.name) }
}
