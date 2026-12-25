package dev.slot.ui

import dev.slot.core.net.EntryFee
import androidx.compose.runtime.produceState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.model.Job
import dev.slot.core.model.JobKind
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.ui.res.*

@Composable
fun ProgressScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val job = app.job
    LaunchedEffect(job == null) { if (job == null && ui.nav.current == Route.Progress(app.id)) ui.nav.swap(if (app.draft != null) Route.Setup(app.id) else Route.App(app.id)) }
    if (job == null) return
    when {
        job.finished && job.kind == JobKind.Removal -> LaunchedEffect(Unit) { ui.slot.dismissJob(app.id); ui.nav.root(Route.Home); ui.say(Res.string.status_removed) }
        job.finished -> Arrived(app, job, state)
        else -> Travelling(app, job, state)
    }
}

@Composable
private fun Travelling(app: SlotApp, job: Job, state: SlotState) {
    val ui = LocalUi.current
    val sent by ui.slot.publisher.progress.collectAsState()
    val profile = state.profile(app.profileId)
    val remote = profile != null && profile.access !is Access.OnDevice
    val waiting = job.trouble == Trouble.NotAdmitted
    val stuck = job.trouble != null && !waiting
    val stops = when (job.kind) {
        JobKind.Release -> listOf(Res.string.stop_sealed, Res.string.stop_admitted, Res.string.stop_sent, Res.string.stop_checked, Res.string.stop_live)
        else -> listOf(Res.string.stop_admitted, Res.string.stop_sent, Res.string.stop_live)
    }.map { s(it) }
    val upload = sent[app.id] ?: 0f
    val (reached, within) = if (job.kind == JobKind.Release) when (job.stop) {
        Stop.Prepare -> 0 to 0.2f
        Stop.Admission -> 0 to 0.55f
        Stop.Upload -> 1 to 0.1f + 0.7f * upload
        Stop.Approve, Stop.Send -> 1 to 0.9f
        Stop.Check -> 2 to 0.5f
        Stop.Done -> 4 to 0f
    } else when (job.stop) {
        Stop.Prepare, Stop.Admission -> 0 to 0f
        Stop.Upload, Stop.Approve, Stop.Send -> 0 to 0.6f
        Stop.Check -> 1 to 0.4f
        Stop.Done -> 2 to 0f
    }
    Page(width = 720.dp) {
        Title(s(if (stuck && !job.trouble!!.automatic) Res.string.progress_hold else Res.string.progress_title, app.name))
        JourneyLine(stops, reached, within, moving = !stuck && !waiting) { AppIcon(app.icon(), app.name, app.id, 58.dp) }
        when {
            waiting && profile != null -> Waiting(app, state, profile.admission.askedAt != null)
            stuck -> Stuck(app, job, profile?.name.orEmpty())
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedContent(job.stop) { stop ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Heading(
                            s(
                                when (stop) {
                                    Stop.Prepare, Stop.Admission -> Res.string.progress_prepare
                                    Stop.Upload -> Res.string.progress_upload
                                    Stop.Approve -> if (remote) Res.string.progress_approve else Res.string.progress_upload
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
        if (job.events.none { it.sent } && (stuck || waiting)) Quiet(s(Res.string.cancel), { ui.run { ui.slot.cancelJob(app.id) } }, Flush)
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
            FlowRow(horizontalArrangement = Arrangement.Center) {
                Secondary(s(Res.string.wait_check), { ui.slot.work(app.id) })
                Quiet(s(Res.string.wait_request), { ui.host.open(ui.slot.requestLink(request)) })
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.wait_title)); Lead(s(Res.string.wait_body)) }
    Card(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(request.first, style = MaterialTheme.typography.titleSmall)
        Text(request.second, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    if (app.releases.isEmpty()) Card(Modifier.fillMaxWidth()) {
        Entry(s(Res.string.wait_other), s(Res.string.wait_other_note), Icons.Person, onClick = { ui.run { ui.slot.cancelJob(app.id); ui.nav.root(Route.Setup(app.id)); ui.nav.go(Route.Connect(app.id)) } })
    }
}

@Composable
private fun Stuck(app: SlotApp, job: Job, profile: String) {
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
        Trouble.WrongSigner -> Res.string.trouble_signer_wrong to Res.string.trouble_signer_wrong_body
        Trouble.FileMissing -> Res.string.trouble_file to Res.string.trouble_file_body
        Trouble.Storage -> Res.string.error_space to Res.string.trouble_unknown_body
        Trouble.Unexpected -> Res.string.trouble_unknown to Res.string.trouble_unknown_body
    }
    val said = job.detail?.takeIf { job.trouble == Trouble.Refused }
    Banner(if (job.trouble!!.automatic) Tone.Neutral else Tone.Bad, s(title), listOfNotNull(if (job.trouble == Trouble.WrongSigner) s(body, profile) else s(body), said?.let { "“$it”" }).joinToString("\n"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        when (job.trouble) {
            Trouble.VersionTooLow, Trouble.FileMissing -> Primary(s(Res.string.choose_file), { ui.run { ui.slot.cancelJob(app.id); ui.host.pick(Pick.App).firstOrNull()?.let(ui::receive) } })
            Trouble.Blocked -> { Primary(s(Res.string.see_reasons), { ui.host.open(ui.slot.config.bansPage) }, icon = Icons.Open); Quiet(s(Res.string.retry), { ui.slot.work(app.id) }) }
            Trouble.NotOwner -> { Primary(s(Res.string.connect_profile), { ui.nav.go(Route.Connect(app.id)) }); Secondary(s(Res.string.retry), { ui.slot.work(app.id) }) }
            Trouble.NoProof, Trouble.WrongSeal -> { Primary(s(Res.string.open_recovery), ui::openRecovery); Secondary(s(Res.string.retry), { ui.slot.work(app.id) }) }
            // slot carries on by itself here, so nothing asks to be pressed.
            Trouble.StoreSlow, Trouble.TooMany -> {}
            Trouble.Offline, Trouble.StoreBusy -> Secondary(s(Res.string.retry), { ui.slot.work(app.id) })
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
    LaunchedEffect(Unit) { settle.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 90f)) }

    fun leave() = ui.run { ui.slot.dismissJob(app.id); ui.nav.root(Route.App(app.id)) }
    Page(centered = true, back = false, width = 620.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (debut) {
                // The first release gets the full moment; later ones a quiet nod.
                Box(Modifier.fillMaxWidth().height(230.dp), Alignment.BottomCenter) {
                    Sloth(Res.drawable.sloth_proud, 224.dp, Modifier.graphicsLayer { val v = settle.value; scaleX = 0.86f + 0.14f * v; scaleY = 0.86f + 0.14f * v; alpha = v.coerceIn(0f, 1f); transformOrigin = TransformOrigin(0.5f, 1f) })
                }
            } else VersionLine(app.releases.take(6).reversed().map { Tag(it.versionName, formatDate(it.publishedAt, ui.host.locale())) }, tintFor(app.id))
            Spacer(Modifier.height(20.dp))
            Title(
                when {
                    debut -> s(Res.string.live_title, app.name)
                    job.kind == JobKind.Listing -> s(Res.string.live_listing_title)
                    else -> s(Res.string.live_update_title, app.name, version)
                }, large = debut, align = TextAlign.Center,
            )
            if (job.kind == JobKind.Release) Lead(if (debut) s(Res.string.live_body, version) else s(Res.string.live_update_body), Modifier.padding(top = 10.dp), align = TextAlign.Center)
        }
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            if (debut) {
                if (code) CodeCard(app, link)
                Primary(s(if (ui.host.hasShareSheet) Res.string.share_link else Res.string.copy_link), { if (ui.host.hasShareSheet) ui.host.share(link) else ui.copy(link, said = Res.string.link_copied) }, icon = if (ui.host.hasShareSheet) Icons.Share else Icons.Link)
                FlowRow(horizontalArrangement = Arrangement.Center) {
                    if (!code) Quiet(s(Res.string.show_code), { code = true })
                    Quiet(s(Res.string.open_store), { ui.host.open(link) })
                    Quiet(s(Res.string.done), ::leave)
                }
                // Offered once, right after the moment that makes it meaningful.
                state.profile(app.profileId)?.takeIf { it.lightning.isEmpty() && !state.settings.thanksLater }?.let { ThanksInvite(it, Modifier.padding(top = 14.dp)) }
            } else {
                Primary(s(Res.string.done), ::leave)
                Quiet(s(Res.string.open_store), { ui.host.open(link) })
            }
        }
    }
}

@Composable
fun CodeCard(app: SlotApp, link: String) {
    val ui = LocalUi.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        QrImage(link, Modifier.size(220.dp), s(Res.string.code_note))
        Note(s(Res.string.code_note))
        Quiet(s(Res.string.save_code), { ui.run { if (ui.host.save("${app.name.filter { it.isLetterOrDigit() || it == ' ' }.trim().ifEmpty { "app" }}-code.png", encodePicture(drawCode(link), PictureFormat.Png, 100))) ui.say(Res.string.saved) } })
    }
}
