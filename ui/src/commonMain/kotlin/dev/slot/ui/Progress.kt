package dev.slot.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.model.Job
import dev.slot.core.model.JobKind
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.core.net.EntryFee
import dev.slot.ui.res.*

@Composable
fun ProgressScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val job = app.job
    val active = LocalActive.current
    LaunchedEffect(job == null, active) { if (job == null && active) ui.nav.swap(if (app.draft != null) Route.Setup(app.id) else Route.App(app.id)) }
    if (job == null) return
    when {
        job.finished && job.kind == JobKind.Removal -> LaunchedEffect(active) { if (!active) return@LaunchedEffect; ui.slot.dismissJob(app.id); ui.nav.root(Route.Home); ui.say(Res.string.status_removed) }
        job.finished -> Arrived(app, job, state)
        else -> Travelling(app, job, state)
    }
}

@Composable
private fun Travelling(app: SlotApp, job: Job, state: SlotState) {
    val ui = LocalUi.current
    val sent by ui.slot.publisher.progress.collectAsState()
    val profile = state.profile(app.profileId)
    val asking by ui.slot.signers.waiting.collectAsState()
    val question = asking.values.firstOrNull { it.appId == app.id }?.takeIf { job.stop != Stop.Check && job.stop != Stop.Send }
    val waiting = job.trouble == Trouble.NotAdmitted
    // Only felt when it happens, not each time somebody looks at it.
    val before = remember { job.trouble }
    val feel = LocalHapticFeedback.current
    LaunchedEffect(job.trouble) { if (job.trouble != before && job.trouble?.needsPerson == true) feel.performHapticFeedback(HapticFeedbackType.Reject) }
    val stuck = job.trouble != null && !waiting
    val stops = when (job.kind) {
        JobKind.Release -> listOf(Res.string.stop_sealed, Res.string.stop_admitted, Res.string.stop_sent, Res.string.stop_checked, Res.string.stop_live)
        else -> listOf(Res.string.stop_admitted, Res.string.stop_sent, Res.string.stop_live)
    }.map { s(it) }
    val upload = sent[app.id] ?: 0f
    val (reached, within) = if (job.kind == JobKind.Release) when (job.stop) {
        Stop.Prepare -> 0 to 0.2f
        Stop.Admission -> 0 to 0.55f
        Stop.Approve -> 1 to 0.08f
        Stop.Upload -> 1 to 0.15f + 0.65f * upload
        Stop.Send -> 1 to 0.9f
        Stop.Check -> 2 to 0.5f
        Stop.Done -> 4 to 0f
    } else when (job.stop) {
        Stop.Prepare, Stop.Admission -> 0 to 0f
        Stop.Upload, Stop.Approve, Stop.Send -> 0 to 0.6f
        Stop.Check -> 1 to 0.4f
        Stop.Done -> 2 to 0f
    }
    Page(width = 720.dp) {
        Title(s(if (stuck && job.trouble!!.needsPerson) Res.string.progress_hold else Res.string.progress_title, if (job.kind == JobKind.Release && app.isPublished) "${app.name} ${app.draft?.versionName.orEmpty()}".trim() else app.name))
        JourneyLine(stops, reached, within, moving = !stuck && !waiting) { AppIcon(app.icon(), app.name, app.id, 58.dp) }
        val next = app.draft?.versionName
        if (job.kind == JobKind.Release && app.isPublished && next != null) Note(s(Res.string.version_stays, app.live!!.versionName, next))
        when {
            waiting && profile != null -> Waiting(app, state, profile.admission.askedAt != null)
            stuck -> Stuck(app, job, profile)
            question != null -> ApprovalCard(question, job.stop != Stop.Approve, { ui.run { ui.slot.askAgain(app.id) } }) { ui.nav.go(Route.Connect(app.id)) }
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedContent(job.stop) { stop ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Heading(
                            s(
                                when (stop) {
                                    Stop.Prepare, Stop.Admission -> Res.string.progress_prepare
                                    Stop.Upload -> Res.string.progress_upload
                                    Stop.Approve -> Res.string.progress_prepare
                                    else -> Res.string.progress_check
                                },
                            ),
                        )
                        if (stop == Stop.Check || stop == Stop.Send) Lead(s(Res.string.progress_check_body))
                    }
                }
                Lead(s(Res.string.progress_leave))
            }
        }
        if (job.events.none { it.sent } && (stuck || waiting || question != null)) Quiet(s(Res.string.cancel), { ui.run { ui.slot.cancelJob(app.id) } }, Flush)
    }
}

/** The one stretch that depends on a person elsewhere. Calm, with exactly one thing to do. */
@Composable
private fun Waiting(app: SlotApp, state: SlotState, asked: Boolean) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId) ?: return
    val request = remember(app, profile) { ui.slot.accessRequest(app, profile) }
    var opened by remember { mutableStateOf(false) }
    if (asked) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            Sloth(Res.drawable.sloth_rest, 200.dp)
            Title(s(Res.string.wait_asked_title), align = TextAlign.Center)
            Lead(s(Res.string.wait_asked_body), Modifier.widthIn(max = 460.dp), align = TextAlign.Center)
            Actions(centered = true) {
                Secondary(s(Res.string.wait_check), { ui.slot.work(app.id) })
                Quiet(s(Res.string.wait_request), { ui.host.open(ui.slot.requestLink(request)) })
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.wait_title)); Lead(s(Res.string.wait_body)) }
    Card(Modifier.fillMaxWidth()) {
        Text(request.first, style = MaterialTheme.typography.titleSmall)
        Text(request.second, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Actions {
        if (opened) Primary(s(Res.string.wait_sent), { ui.run { ui.slot.markAsked(profile.id) } }, icon = Icons.Check)
        else Primary(s(Res.string.wait_request), { ui.host.open(ui.slot.requestLink(request)); opened = true }, icon = Icons.Open)
        Secondary(s(Res.string.wait_copy), { ui.copy(request.first + "\n\n" + request.second); opened = true }, icon = Icons.Copy)
    }
    Note(s(Res.string.wait_request_note))
    val fee by produceState<EntryFee?>(null) { value = ui.slot.catalog.entryFee() }
    fee.let { f ->
        if (f == null) FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.wait_terms)); Quiet(s(Res.string.store_terms), { ui.host.open(ui.slot.config.termsPage) }) }
        else Banner(Tone.Neutral, s(Res.string.wait_fee, "${grouped(f.amount)} ${f.unit}".trim()), null) { f.page?.let { p -> Secondary(s(Res.string.wait_fee_open), { ui.host.open(p) }, icon = Icons.Open) } }
    }
    if (app.releases.isEmpty()) Group {
        Entry(s(Res.string.wait_other), s(Res.string.wait_other_note), Icons.Person, onClick = { ui.run { ui.slot.cancelJob(app.id); ui.nav.root(Route.Setup(app.id)); ui.nav.go(Route.Connect(app.id)) } })
    }
}

@Composable
private fun Stuck(app: SlotApp, job: Job, profile: Profile?) {
    val ui = LocalUi.current
    val (title, body) = when (job.trouble!!) {
        Trouble.Offline -> Res.string.trouble_offline to Res.string.trouble_offline_body
        Trouble.StoreBusy -> Res.string.trouble_busy to Res.string.trouble_busy_body
        Trouble.StoreSlow -> Res.string.trouble_slow to Res.string.trouble_slow_body
        Trouble.TooMany -> Res.string.trouble_many to Res.string.trouble_many_body
        Trouble.Blocked -> Res.string.trouble_blocked to Res.string.trouble_blocked_body
        Trouble.NotAdmitted -> Res.string.wait_title to Res.string.wait_body
        Trouble.Refused -> Res.string.trouble_refused to Res.string.trouble_refused_body
        Trouble.VersionTooLow -> Res.string.trouble_version to Res.string.trouble_version_body
        Trouble.WrongSeal -> Res.string.trouble_seal to Res.string.trouble_seal_body
        Trouble.NotOwner -> Res.string.trouble_owner to Res.string.trouble_owner_body
        Trouble.NoProof -> Res.string.trouble_proof to Res.string.trouble_proof_body
        Trouble.SignerSilent -> Res.string.trouble_signer_silent to Res.string.trouble_signer_silent_body
        Trouble.SignerDeclined -> Res.string.trouble_signer_declined to Res.string.trouble_signer_declined_body
        Trouble.SignerUnreachable -> if (profile?.access == Access.Browser) Res.string.trouble_extension to Res.string.trouble_extension_body else Res.string.trouble_signer_unreachable to Res.string.trouble_signer_unreachable_body
        Trouble.SignerAltered -> Res.string.trouble_signer_altered to Res.string.trouble_signer_altered_body
        Trouble.WrongSigner -> Res.string.trouble_signer_wrong to Res.string.trouble_signer_wrong_body
        Trouble.FileMissing -> Res.string.trouble_file to Res.string.trouble_file_body
        Trouble.Storage -> Res.string.error_space to Res.string.trouble_unknown_body
        Trouble.Unexpected -> Res.string.trouble_unknown to Res.string.trouble_unknown_body
    }
    val said = job.detail?.takeIf { job.trouble == Trouble.Refused }
    Banner(if (job.trouble!!.needsPerson) Tone.Bad else Tone.Neutral, s(title), listOfNotNull(if (job.trouble == Trouble.WrongSigner) s(body, profile?.name.orEmpty()) else s(body), said?.let { "“$it”" }).joinToString("\n"))
    Actions {
        when (job.trouble) {
            Trouble.VersionTooLow, Trouble.FileMissing -> Primary(s(Res.string.choose_file), { ui.run { ui.slot.cancelJob(app.id); ui.host.pick(Pick.App).firstOrNull()?.let(ui::receive) } })
            Trouble.Blocked -> { Primary(s(Res.string.see_reasons), { ui.host.open(ui.slot.config.bansPage) }, icon = Icons.Open); Quiet(s(Res.string.retry), { ui.slot.work(app.id) }) }
            Trouble.NotOwner -> { Primary(s(Res.string.connect_profile), { ui.nav.go(Route.Connect(app.id)) }); Secondary(s(Res.string.retry), { ui.slot.work(app.id) }) }
            Trouble.NoProof, Trouble.WrongSeal -> { Primary(s(Res.string.open_recovery), ui::openRecovery); Secondary(s(Res.string.retry), { ui.slot.work(app.id) }) }
            // slot carries on by itself here, so nothing asks to be pressed.
            Trouble.StoreSlow, Trouble.TooMany -> {}
            Trouble.Offline, Trouble.StoreBusy -> Secondary(s(Res.string.retry), { ui.slot.work(app.id) })
            Trouble.SignerDeclined, Trouble.SignerAltered -> Primary(s(Res.string.approve_again), { ui.slot.work(app.id) })
            Trouble.SignerSilent, Trouble.WrongSigner -> { Primary(s(Res.string.approve_again), { ui.slot.work(app.id) }); Secondary(s(Res.string.approve_reconnect), { ui.nav.go(Route.Connect(app.id)) }) }
            Trouble.SignerUnreachable -> { Primary(s(Res.string.approve_reconnect), { ui.nav.go(Route.Connect(app.id)) }); Secondary(s(Res.string.retry), { ui.slot.work(app.id) }) }
            else -> Primary(s(Res.string.retry), { ui.slot.work(app.id) })
        }
        job.detail?.let { d -> Quiet(s(Res.string.details), { ui.copy(d) }) }
    }
}

/** The moment this was all for. */
@Composable
private fun Arrived(app: SlotApp, job: Job, state: SlotState) {
    val ui = LocalUi.current
    val calm = LocalCalm.current
    val version = job.release?.versionName ?: app.live?.versionName.orEmpty()
    val debut = job.kind == JobKind.Release && app.releases.size <= 1
    val link = ui.appLink(app.id)
    var code by remember { mutableStateOf(false) }
    val settle = remember { Animatable(if (calm) 1f else 0f) }
    val feel = LocalHapticFeedback.current
    LaunchedEffect(Unit) { feel.performHapticFeedback(HapticFeedbackType.Confirm) }
    LaunchedEffect(Unit) { settle.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 90f)) }

    fun leave() = ui.run { ui.slot.dismissJob(app.id); ui.nav.root(Route.App(app.id)) }
    val done: @Composable () -> Unit = {
        Actions(centered = true) {
            if (debut) {
                Primary(s(if (ui.host.hasShareSheet) Res.string.share_link else Res.string.copy_link), { if (ui.host.hasShareSheet) ui.host.share(link) else ui.copy(link, said = Res.string.link_copied) }, icon = if (ui.host.hasShareSheet) Icons.Share else Icons.Link)
                Secondary(s(Res.string.done), ::leave)
            } else Primary(s(Res.string.done), ::leave)
        }
    }
    Page(centered = true, back = false, width = 620.dp, action = done.takeIf { LocalCompact.current }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (debut) {
                // The first release gets the full moment; later ones a quiet nod.
                Box(Modifier.fillMaxWidth().height(230.dp), Alignment.BottomCenter) {
                    Sloth(Res.drawable.sloth_proud, 224.dp, Modifier.graphicsLayer { val v = settle.value; scaleX = 0.86f + 0.14f * v; scaleY = 0.86f + 0.14f * v; alpha = v.coerceIn(0f, 1f); transformOrigin = TransformOrigin(0.5f, 1f) })
                }
            } else VersionLine(tagsOf(app, 6), tintFor(app.id))
            Spacer(Modifier.height(20.dp))
            Title(
                when {
                    debut -> s(Res.string.live_title, app.name)
                    job.kind == JobKind.Listing -> s(Res.string.live_listing_title)
                    else -> s(Res.string.live_update_title, app.name, version)
                }, large = debut, align = TextAlign.Center,
            )
            val old = app.releases.getOrNull(1)?.versionName
            if (job.kind == JobKind.Release) Lead(if (debut) s(Res.string.live_body, version) else listOfNotNull(old?.let { s(Res.string.live_since_update, version, it) }, s(Res.string.live_update_body)).joinToString(" "), Modifier.padding(top = 10.dp), align = TextAlign.Center)
        }
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            if (!LocalCompact.current) done()
            FlowRow(horizontalArrangement = Arrangement.Center) {
                Quiet(s(Res.string.open_store), { ui.host.open(link) })
                if (debut) Quiet(s(Res.string.show_code), { code = true })
            }
            // Offered once, right after the moment that makes it meaningful.
            if (debut) state.profile(app.profileId)?.takeIf { it.lightning.isEmpty() && !state.settings.thanksLater }?.let { ThanksInvite(it, Modifier.padding(top = 10.dp)) }
        }
    }
    if (code) Dialog(app.name, { code = false }) { CodeCard(app, link) }
}

@Composable
fun CodeCard(app: SlotApp, link: String) {
    val ui = LocalUi.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        QrImage(link, Modifier.size(240.dp), s(Res.string.code_note))
        Note(s(Res.string.code_note))
        Quiet(s(Res.string.save_code), { ui.run { if (ui.host.save("${app.name.filter { it.isLetterOrDigit() || it == ' ' }.trim().ifEmpty { "app" }}-code.png", encodePicture(drawCode(link), PictureFormat.Png, 100))) ui.say(Res.string.saved) } })
    }
}
