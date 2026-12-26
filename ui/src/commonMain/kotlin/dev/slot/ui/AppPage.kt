package dev.slot.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.model.GoogleChoice
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Safety
import dev.slot.core.model.SlotState
import dev.slot.core.model.Spot
import dev.slot.ui.res.*

@Composable
fun AppScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId)
    val link = ui.appLink(app.id)
    var code by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var google by remember { mutableStateOf(false) }
    var owning by remember { mutableStateOf(false) }
    // Pulling the page down asks for new comments too.
    var looks by remember { mutableIntStateOf(0) }
    val more = if (!app.isPublished) emptyList() else listOf(
        Item(s(Res.string.open_store), Icons.Open) { ui.host.open(link) },
        Item(s(Res.string.show_code), Icons.Code) { code = true },
        Item(s(Res.string.take_down), Icons.Trash, danger = true) { removing = true },
    )
    val compact = LocalCompact.current
    LaunchedEffect(app.id) { ui.slot.refresh(app.id) }
    fun share() = if (ui.host.hasShareSheet) ui.host.share(link) else ui.copy(link, said = Res.string.link_copied)
    fun edit() = ui.nav.go(Route.Edit(app.id))
    val sharing = if (ui.host.hasShareSheet) Icons.Share else Icons.Link
    val main: @Composable () -> Unit = { if (app.draft != null) Primary(s(Res.string.finish_setup), { ui.nav.go(Route.Setup(app.id)) }) else Primary(s(Res.string.new_version), ui::addFile, icon = Icons.File) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Where there is room, what is rarely needed stands beside the story of the app and not below it.
    val side = maxWidth >= 880.dp
    Page(width = if (side) 1000.dp else 720.dp, barTitle = app.name, onRefresh = { looks++; ui.slot.refresh(app.id, 0) }, footer = {
        if (compact) Actions { main() } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (app.isPublished) {
                More(more)
                Secondary(s(Res.string.copy_link), ::share, icon = sharing)
                Secondary(s(Res.string.edit_listing), ::edit, icon = Icons.Pencil)
            }
            main()
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 22.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon(), app.name, app.id, if (compact) 76.dp else 92.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
                Title(app.name)
                val (text, tone) = status(app, profile)
                Status(s(text), tone)
                profile?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(it, 20.dp)
                        Text(it.name.ifBlank { s(Res.string.unnamed) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (compact && app.isPublished) Shortcuts(listOf(
            Item(s(if (ui.host.hasShareSheet) Res.string.share else Res.string.short_link), sharing, onClick = ::share), Item(s(Res.string.edit), Icons.Pencil, onClick = ::edit),
            Item(s(Res.string.short_view), Icons.Open) { ui.host.open(link) }, Item(s(Res.string.short_code), Icons.Code) { code = true },
        ))
        if (app.missing) Banner(Tone.Warn, s(Res.string.missing_title), s(Res.string.missing_body)) { Secondary(s(Res.string.see_reasons), { ui.host.open(ui.slot.config.bansPage) }) }
        if (ui.slot.renewalDue(app) && profile?.access !is Access.OnDevice) {
            var busy by remember { mutableStateOf(false) }
            Banner(Tone.Warn, s(Res.string.renew_title), s(Res.string.renew_body, formatDate(app.proofUntil ?: 0, ui.host.locale()))) {
                Secondary(s(Res.string.renew_action), { busy = true; ui.run { try { if (ui.slot.renew(app.id)) ui.say(Res.string.renewed) else ui.say(Res.string.error_unsent) } finally { busy = false } } }, enabled = !busy)
            }
        }
        if (app.edited && app.isPublished && app.draft == null && app.job == null) Banner(Tone.Neutral, s(Res.string.changes_title), s(Res.string.changes_body)) {
            Secondary(s(Res.string.checked_continue), { ui.nav.go(Route.Edit(app.id)) })
            if (app.before != null) Quiet(s(Res.string.changes_undo), { ui.run { ui.slot.undoListing(app.id) } })
        }
        val story: @Composable () -> Unit = {
            if (app.isPublished && !app.missing) InsightsPreview(app, ui.conversation(app, profile))
            // The pictures and the versions follow in store order.
            if (app.listing.pictures.isNotEmpty()) PictureStrip(app.listing.pictures, app.name)
            else if (app.isPublished && !app.missing) Group { Entry(s(Res.string.pictures_none), s(Res.string.pictures_none_note), Icons.Image, onClick = ::edit) }
            if (app.releases.isNotEmpty()) History(app)
            if (app.isPublished) Talk(app, profile, looks)
        }
        val invite = app.isPublished && profile != null && profile.lightning.isEmpty() && !state.settings.thanksLater
        val rest: @Composable () -> Unit = {
            if (invite) ThanksInvite(profile)
            Group {
                if (app.isPublished && profile != null && !invite) Entry(s(Res.string.thanks), profile.lightning.ifEmpty { s(Res.string.thanks_none) }, Icons.Heart, onClick = { ui.nav.go(Route.Thanks(profile.id)) })
                if (app.isPublished) Entry(s(Res.string.pack_next), s(Res.string.pack_next_note), Icons.Box, onClick = { ui.nav.go(Route.Pack(app.id)) })
                if (app.isPublished) Entry(s(Res.string.google_title), s(googleText(app)), Icons.Phone, onClick = { google = true })
                Entry(s(Res.string.ownership_title), if (app.sealId == null) s(Res.string.ownership_missing) else app.proofUntil?.let { s(Res.string.ownership_short, formatDate(it, ui.host.locale())) }, Icons.Seal, onClick = { owning = true })
                if (compact && app.isPublished) Entry(s(Res.string.take_down), icon = Icons.Trash, danger = true, onClick = { removing = true }, trailing = {})
            }
        }
        if (side) Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(28.dp)) { story() }
            Column(Modifier.width(320.dp), Arrangement.spacedBy(20.dp)) { rest() }
        } else { story(); rest() }
    }
    }
    if (code) Dialog(app.name, { code = false }) { CodeCard(app, link) }
    if (google) Dialog(s(Res.string.google_title), { google = false }) { Google(app) }
    if (owning) Ownership(app, state) { owning = false }
    if (removing) Dialog(s(Res.string.take_down_title, app.name), { removing = false }, s(Res.string.take_down), { removing = false; ui.run { ui.slot.takeDown(app.id); ui.nav.go(Route.Progress(app.id)) } }, danger = true) { Lead(s(Res.string.take_down_body)) }
}

@Composable
private fun Ownership(app: SlotApp, state: SlotState, onClose: () -> Unit) {
    val ui = LocalUi.current
    var leaving by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    val held = app.sealId != null
    if (leaving) KeyLeaves(s(Res.string.export_key), s(Res.string.key_leaves_seal), onClose) { leaving = false; exporting = true }
    else if (exporting) PasswordDialog(s(Res.string.export_key), s(Res.string.export_key_body), onClose) { password ->
        ui.run {
            val bytes = ui.slot.exportSeal(app.id, password) ?: return@run
            ui.host.keep("${app.id}.p12", bytes)?.let { ui.say(if (it.spot == Spot.Project) Res.string.project_refused else Res.string.saved) }
        }
    } else Dialog(s(Res.string.ownership_title), onClose) {
        Column {
            Fact(Icons.Seal, s(if (held) Res.string.ownership_body else Res.string.ownership_missing), if (held) Tone.Good else Tone.Warn)
            if (held) state.recovery.let { r -> if (r.safety != Safety.Safe) Fact(Icons.Alert, safetyText(r).first, Tone.Warn) }
            app.proofUntil?.let { Fact(Icons.Check, s(Res.string.ownership_until, formatDate(it, ui.host.locale())), Tone.Good) }
        }
        Group {
            if (held) Entry(s(Res.string.safety), null, Icons.Save, onClick = { onClose(); ui.nav.go(Route.Safety) })
            Cell { Detail(s(Res.string.app_id), app.id) }
            app.certificate?.let { Cell { Detail(s(Res.string.fingerprint), fingerprint(it)) } }
            if (held && ui.slot.platform.sealer != null) Entry(s(Res.string.export_key), null, Icons.Key, onClick = { leaving = true })
        }
    }
}

/** An app's versions as tags. The live one says so, so nobody has to work it out from dates. */
@Composable
fun tagsOf(app: SlotApp, most: Int = MANY): List<Tag> {
    val host = LocalHost.current
    val live = app.live?.takeIf { app.isPublished && !app.missing }
    return app.releases.take(most).reversed().map { if (it == live) Tag(it.versionName, s(Res.string.version_live), Hang.Live) else Tag(it.versionName, formatDate(it.publishedAt, host.locale()), Hang.Past) }
}

private const val MANY = 40

/** What came before, what is live and what comes next, on one line. Below it stands what the chosen version brought. */
@Composable
private fun History(app: SlotApp) {
    val ui = LocalUi.current
    val host = LocalHost.current
    val past = app.releases.take(MANY).reversed()
    val live = app.live?.takeIf { app.isPublished && !app.missing }
    val tags = tagsOf(app) + listOfNotNull(app.draft?.let { Tag(it.versionName, s(Res.string.version_next), Hang.Next) })
    var chosen by remember(app.id, tags.size) { mutableIntStateOf(past.indexOf(live).takeIf { it >= 0 } ?: tags.lastIndex) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        VersionLine(tags, tintFor(app.id), chosen = chosen, onChoose = { chosen = it })
        val r = past.getOrNull(chosen)
        val notes = if (r != null) r.notes else app.draft?.notes.orEmpty()
        val version = spoken(r?.versionName ?: app.draft?.versionName.orEmpty())
        Column(Modifier.fillMaxWidth().animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(5.dp)) {
            Text(
                when {
                    r == null -> s(Res.string.version_next_line, version)
                    r == live -> s(Res.string.version_live_line, version, formatDate(r.publishedAt, host.locale()))
                    else -> s(Res.string.version_past_line, version, formatDate(r.publishedAt, host.locale()))
                }, style = MaterialTheme.typography.titleMedium,
            )
            if (notes.isNotBlank()) Markdown(notes, onLink = { to, _ -> ui.host.open(to.url) }) else Text(s(Res.string.app_no_notes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Detail(label: String, value: String) {
    val ui = LocalUi.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer { Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)) }
        }
        IconAction(Icons.Copy, "${s(Res.string.copy)}: $label", size = 20.dp) { ui.copy(value) }
    }
}

private const val GOOGLE_FULL = "https://developer.android.com/developer-verification"

private fun googleText(app: SlotApp) = when (app.google) {
    GoogleChoice.Done -> Res.string.google_status_done
    GoogleChoice.Register -> Res.string.google_full
    GoogleChoice.Limited -> Res.string.google_limited
    GoogleChoice.Skip -> Res.string.google_skip
    else -> Res.string.google_status_undecided
}

/** Google's registration rule, as a decision with its consequences and nothing else. */
@Composable
private fun Google(app: SlotApp) {
    val ui = LocalUi.current
    fun choose(c: GoogleChoice) = ui.run { ui.slot.setGoogle(app.id, c) }
    Lead(s(Res.string.google_body))
    Group {
        Choice(app.google == GoogleChoice.Register || app.google == GoogleChoice.Done, s(Res.string.google_full), s(Res.string.google_full_note)) { choose(GoogleChoice.Register) }
        Choice(app.google == GoogleChoice.Limited, s(Res.string.google_limited), s(Res.string.google_limited_note)) { choose(GoogleChoice.Limited) }
        Choice(app.google == GoogleChoice.Skip, s(Res.string.google_skip), s(Res.string.google_skip_note)) { choose(GoogleChoice.Skip) }
    }
    if (app.google == GoogleChoice.Register || app.google == GoogleChoice.Limited) {
        Group(title = s(Res.string.google_copy)) {
            Cell { Detail(s(Res.string.app_id), app.id) }
            app.certificate?.let { Cell { Detail(s(Res.string.fingerprint), fingerprint(it)) } }
        }
        Actions {
            Secondary(s(Res.string.google_open), { ui.host.open(GOOGLE_FULL) }, icon = Icons.Open)
            Secondary(s(Res.string.google_done), { choose(GoogleChoice.Done) }, icon = Icons.Check)
        }
    }
}
