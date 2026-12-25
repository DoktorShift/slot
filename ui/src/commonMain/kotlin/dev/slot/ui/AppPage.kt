package dev.slot.ui

import androidx.compose.foundation.layout.size
import dev.slot.core.model.Access
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.GoogleChoice
import dev.slot.core.model.Release
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.ui.res.*

@Composable
fun AppScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId)
    val link = ui.appLink(app.id)
    var code by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    LaunchedEffect(app.id) { ui.slot.refresh(app.id) }
    Page(width = 760.dp) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon(), app.name, app.id, 84.dp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Title(app.name)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val (text, tone) = status(app)
                    Chip(s(text), tone)
                    profile?.let { Avatar(it, 22.dp); Text(it.name.ifBlank { s(Res.string.unnamed) }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        if (app.missing) Banner(Tone.Warn, s(Res.string.missing_title), s(Res.string.missing_body)) { Quiet(s(Res.string.see_reasons), { ui.host.open(ui.slot.config.bansPage) }, Flush) }
        if (ui.slot.renewalDue(app) && profile?.access !is Access.OnDevice) {
            var busy by remember { mutableStateOf(false) }
            Banner(Tone.Warn, s(Res.string.renew_title), s(Res.string.renew_body, formatDate(app.proofUntil ?: 0, ui.host.locale()))) {
                Secondary(s(Res.string.renew_action), { busy = true; ui.run { try { if (ui.slot.renew(app.id)) ui.say(Res.string.renewed) else ui.say(Res.string.error_unsent) } finally { busy = false } } }, enabled = !busy)
            }
        }
        if (app.releases.isNotEmpty()) VersionLine(app.releases.take(12).reversed().map { Tag(it.versionName, formatDate(it.publishedAt, ui.host.locale())) }, tintFor(app.id))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            if (app.draft != null) Primary(s(Res.string.finish_setup), { ui.nav.go(Route.Setup(app.id)) }) else Primary(s(Res.string.new_version), ui::addFile, icon = Icons.File)
            if (app.isPublished) {
                Secondary(s(Res.string.edit_listing), { ui.nav.go(Route.Edit(app.id)) }, icon = Icons.Pencil)
                Secondary(s(if (ui.host.hasShareSheet) Res.string.share_link else Res.string.copy_link), { if (ui.host.hasShareSheet) ui.host.share(link) else ui.copy(link, said = Res.string.link_copied) }, icon = if (ui.host.hasShareSheet) Icons.Share else Icons.Link)
            }
        }
        if (app.isPublished) FlowRow(Flush, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Quiet(s(Res.string.open_store), { ui.host.open(link) })
            if (!code) Quiet(s(Res.string.show_code), { code = true })
        }
        if (code) CodeCard(app, link)

        if (app.releases.isNotEmpty()) Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.app_history), Modifier.padding(bottom = 6.dp))
            app.releases.forEachIndexed { i, r -> if (i > 0) Line(); Version(r) }
        }
        if (app.isPublished) TalkCard(app, profile)
        if (app.isPublished && profile != null && profile.lightning.isEmpty() && !state.settings.thanksLater) ThanksInvite(profile)
        if (app.isPublished) GoogleCard(app)
        Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.ownership_title), Modifier.padding(bottom = 6.dp))
            val held = app.sealId != null
            Fact(Icons.Seal, s(if (held) Res.string.ownership_body else Res.string.ownership_missing), if (held) Tone.Good else Tone.Warn)
            app.proofUntil?.let { Fact(Icons.Check, s(Res.string.ownership_until, formatDate(it, ui.host.locale())), Tone.Good) }
            Detail(s(Res.string.app_id), app.id)
            app.certificate?.let { Detail(s(Res.string.fingerprint), fingerprint(it)) }
            if (held && ui.slot.platform.sealer != null) Entry(s(Res.string.export_key), null, Icons.Key, onClick = { exporting = true })
        }
        if (app.isPublished) Quiet(s(Res.string.take_down), { removing = true }, Flush, danger = true)
    }
    if (removing) Dialog(s(Res.string.take_down_title, app.name), { removing = false }, s(Res.string.take_down), { removing = false; ui.run { ui.slot.takeDown(app.id); ui.nav.go(Route.Progress(app.id)) } }, danger = true) { Lead(s(Res.string.take_down_body)) }
    if (exporting) PasswordDialog(s(Res.string.export_key), s(Res.string.export_key_body), { exporting = false }) { password ->
        ui.run {
            val bytes = ui.slot.exportSeal(app.id, password) ?: return@run
            if (ui.host.save("${app.id}.p12", bytes)) ui.say(Res.string.saved)
        }
    }
}

@Composable
private fun Version(r: Release) = Column(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(3.dp)) {
    val host = LocalHost.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(r.versionName, style = MaterialTheme.typography.titleMedium)
        Text(formatDate(r.publishedAt, host.locale()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (r.notes.isNotBlank()) Markdown(r.notes)
}

@Composable
fun Detail(label: String, value: String) {
    val ui = LocalUi.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer { Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)) }
        }
        androidx.compose.material3.IconButton({ ui.copy(value) }) { androidx.compose.material3.Icon(Icons.Copy, "${s(Res.string.copy)}: $label", Modifier.size(20.dp)) }
    }
}

private const val GOOGLE_FULL = "https://developer.android.com/developer-verification"

/** Google's registration rule, as a decision with its consequences and nothing else. */
@Composable
private fun GoogleCard(app: SlotApp) {
    val ui = LocalUi.current
    var open by remember { mutableStateOf(false) }
    fun choose(c: GoogleChoice) = ui.run { ui.slot.setGoogle(app.id, c) }
    Card(Modifier.fillMaxWidth(), padding = 12.dp) {
        Entry(s(Res.string.google_title), s(when (app.google) { GoogleChoice.Done -> Res.string.google_status_done; GoogleChoice.Register -> Res.string.google_full; GoogleChoice.Limited -> Res.string.google_limited; GoogleChoice.Skip -> Res.string.google_skip; else -> Res.string.google_status_undecided }), Icons.Info, onClick = { open = !open })
        if (open) Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
            Lead(s(Res.string.google_body))
            Choice(app.google == GoogleChoice.Register || app.google == GoogleChoice.Done, s(Res.string.google_full), s(Res.string.google_full_note)) { choose(GoogleChoice.Register) }
            Choice(app.google == GoogleChoice.Limited, s(Res.string.google_limited), s(Res.string.google_limited_note)) { choose(GoogleChoice.Limited) }
            Choice(app.google == GoogleChoice.Skip, s(Res.string.google_skip), s(Res.string.google_skip_note)) { choose(GoogleChoice.Skip) }
            if (app.google == GoogleChoice.Register || app.google == GoogleChoice.Limited) {
                Secondary(s(Res.string.google_open), { ui.host.open(GOOGLE_FULL) }, icon = Icons.Open)
                Text(s(Res.string.google_copy), style = MaterialTheme.typography.titleSmall)
                Detail(s(Res.string.app_id), app.id)
                app.certificate?.let { Detail(s(Res.string.fingerprint), fingerprint(it)) }
                Secondary(s(Res.string.google_done), { choose(GoogleChoice.Done) }, icon = Icons.Check)
            }
        }
    }
}
