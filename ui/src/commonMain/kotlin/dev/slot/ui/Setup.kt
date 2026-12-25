package dev.slot.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Listing
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.platform.PickedFile
import dev.slot.core.io.readAll
import dev.slot.ui.res.*
import kotlinx.coroutines.delay

/** Everything still missing before an app can go out, one question at a time. Answered questions never come back. */
@Composable
fun SetupScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    var later by remember { mutableStateOf(false) }
    val profile = state.profile(app.profileId)
    val draft = app.draft
    LaunchedEffect(app.job, draft) {
        if (app.job != null) ui.nav.swap(Route.Progress(app.id)) else if (draft == null) ui.nav.swap(Route.App(app.id))
    }
    if (draft == null || app.job != null) return
    // The very first file has no way around it: without it, one lost device ends the app for good.
    val mustSave = state.recovery.savedAt == null
    when {
        profile == null -> WhoStep(app, state)
        !state.recovery.current && !later && (mustSave || !app.isPublished) -> Page(footer = null) { RecoverySaver(state, onLater = if (mustSave) null else ({ later = true }), onSaved = {}) }
        app.isPublished || app.releases.isNotEmpty() -> UpdateStep(app, profile)
        else -> DescribeStep(app, profile)
    }
}

@Composable
private fun WhoStep(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    var chosen by remember { mutableStateOf<String?>(null) }
    var fresh by remember { mutableStateOf(state.profiles.isEmpty()) }
    var name by remember { mutableStateOf("") }
    var picture by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun next() {
        if (busy) return
        busy = true
        ui.run {
            try {
                val id = if (fresh) ui.slot.addProfile(ui.slot.signers.create(), name.trim(), picture).id else chosen ?: return@run
                ui.slot.assign(app.id, id)
            } finally {
                busy = false
            }
        }
    }
    Page(width = 600.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.step_profile_title)); Lead(s(Res.string.step_profile_body)) }
        if (state.profiles.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (p in state.profiles) PersonChoice(p, !fresh && chosen == p.id) { chosen = p.id; fresh = false }
            Choice(fresh, s(Res.string.profile_new), null) { fresh = true }
            Note(s(Res.string.profile_pick_note))
        }
        if (fresh) {
            ProfileFields(name, { name = it }, picture, { picture = it }, ::next)
            Note(s(Res.string.profile_local_note))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Primary(s(Res.string.continue_), ::next, enabled = if (fresh) name.isNotBlank() else chosen != null, busy = busy)
            Quiet(s(Res.string.profile_have), { ui.nav.go(Route.Connect(app.id)) }, Modifier.align(Alignment.CenterVertically))
        }
        if (fresh) Note(s(Res.string.profile_have_note))
    }
}

@Composable
private fun PersonChoice(p: Profile, on: Boolean, onClick: () -> Unit) = Card(Modifier.fillMaxWidth(), color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest, onClick = onClick, padding = 14.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(p, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(p.name.ifBlank { s(Res.string.unnamed) }, style = MaterialTheme.typography.titleMedium)
            Text(s(accessText(p)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (on) Icon(Icons.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ProfileFields(name: String, onName: (String) -> Unit, picture: PickedFile?, onPicture: (PickedFile) -> Unit, onDone: () -> Unit, current: Profile? = null) {
    val ui = LocalUi.current
    var image by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(picture) {
        image = picture?.let { runCatching { decodePicture(it.readAll()) }.getOrNull() }
        if (picture != null && image == null) ui.say(Res.string.error_picture)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        val label = s(if (picture == null) Res.string.add_picture else Res.string.change_picture)
        Surface({ ui.run { ui.host.pick(Pick.Picture).firstOrNull()?.let(onPicture) } }, Modifier.size(78.dp).semantics { contentDescription = label }, shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            val old = rememberPicture(current?.pictureFile, current?.picture)
            (image ?: old)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Box(contentAlignment = Alignment.Center) { Icon(Icons.Image, null, Modifier.size(26.dp)) }
        }
        Field(name, { onName(it.take(60)) }, s(Res.string.profile_name), Modifier.weight(1f), last = true, onDone = onDone)
    }
}

@Composable
private fun DescribeStep(app: SlotApp, profile: Profile) {
    val ui = LocalUi.current
    var listing by remember(app.id) { mutableStateOf(app.listing) }
    // Typing is kept as you go, so closing the window loses nothing.
    LaunchedEffect(listing) { delay(350); if (listing != ui.slot.state.value.app(app.id)?.listing) ui.slot.editListing(app.id, listing) }
    fun publish() = ui.run { ui.slot.editListing(app.id, listing); ui.slot.publish(app.id); ui.nav.swap(Route.Progress(app.id)) }
    ListingEditor(
        s(Res.string.step_describe_title), listing, { listing = it }, profile, app.id,
        before = { app.draft?.hints?.takeIf { it.isNotEmpty() }?.let { Hints(app) } },
    ) {
        Column {
            PublishBar(s(Res.string.publish_name, listing.name), profile, listing.name.isNotBlank(), ::publish) { DiscardButton(app) }
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { Quiet(s(Res.string.store_terms), { ui.host.open(ui.slot.config.termsPage) }, Flush); Note(s(Res.string.publish_terms)) }
        }
    }
}

@Composable
private fun DiscardButton(app: SlotApp) {
    val ui = LocalUi.current
    Quiet(s(Res.string.discard), { ui.run { ui.slot.discardDraft(app.id); ui.nav.root(if (app.isPublished) Route.App(app.id) else Route.Home) } })
}

/** The name an app goes out under stands right next to the button that sends it. */
@Composable
fun PublishBar(text: String, profile: Profile, enabled: Boolean, onClick: () -> Unit, extra: @Composable () -> Unit = {}) = FlowRow(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically,
) {
    Primary(text, onClick, enabled = enabled)
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(profile, 28.dp)
        Text(s(Res.string.publish_as, profile.name.ifBlank { s(Res.string.unnamed) }), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.weight(1f))
    extra()
}

/** What the new seal may affect, so nobody finds out from their users. */
@Composable
private fun Hints(app: SlotApp) {
    val ui = LocalUi.current
    val hints = app.draft?.hints ?: return
    Banner(Tone.Warn, s(Res.string.hints_title), null) { }
    Column {
        for (h in hints) Fact(Icons.Info, hintText(h), Tone.Warn)
        app.certificate?.let { c -> Quiet(s(Res.string.copy_seal), { ui.copy(fingerprint(c)) }, Flush) }
    }
}

fun fingerprint(sha256: String) = sha256.uppercase().chunked(2).joinToString(":")

@Composable
private fun UpdateStep(app: SlotApp, profile: Profile) {
    val ui = LocalUi.current
    val draft = app.draft ?: return
    var notes by remember(draft.file.name) { mutableStateOf(draft.notes) }
    LaunchedEffect(notes) { delay(350); if (notes != draft.notes) ui.slot.editNotes(app.id, notes) }
    fun publish() = ui.run { ui.slot.editNotes(app.id, notes); ui.slot.publish(app.id); ui.nav.swap(Route.Progress(app.id)) }
    Page(width = 660.dp, footer = { PublishBar(s(Res.string.publish_version, draft.versionName), profile, true, ::publish) { DiscardButton(app) } }) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon(), app.name, app.id, 64.dp)
            Title(s(Res.string.update_title, app.name, draft.versionName), Modifier.weight(1f))
        }
        VersionLine(app.releases.take(8).reversed().map { Tag(it.versionName, formatDate(it.publishedAt, ui.host.locale())) } + Tag(draft.versionName, null, filled = false), tintFor(app.id))
        if (draft.raisedFrom != null) Banner(Tone.Neutral, null, s(Res.string.update_raised))
        Field(notes, { notes = it.take(4000) }, s(Res.string.update_notes), hint = s(Res.string.update_notes_hint), lines = 4)
        if (draft.hints.isNotEmpty()) Hints(app)
        Quiet(s(Res.string.edit_listing), { ui.nav.go(Route.Edit(app.id)) }, Flush)
    }
}

@Composable
fun EditScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId) ?: Profile(app.profileId.orEmpty(), "")
    var listing by remember(app.id) { mutableStateOf(app.listing) }
    // While a new version waits, the changed page goes out together with it.
    val together = app.draft != null
    ListingEditor(s(Res.string.edit_listing), listing, { listing = it }, profile, app.id) {
        PublishBar(if (together) s(Res.string.save) else s(Res.string.publish_changes), profile, listing.name.isNotBlank() && listing != app.listing, {
            ui.run {
                ui.slot.editListing(app.id, listing)
                if (together) ui.nav.back() else { ui.slot.publishListing(app.id); ui.nav.swap(Route.Progress(app.id)) }
            }
        })
    }
}

@Composable
private fun ListingEditor(title: String, l: Listing, set: (Listing) -> Unit, profile: Profile, appId: String, before: @Composable () -> Unit = {}, footer: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val side = maxWidth >= 860.dp
    Page(width = if (side) 1020.dp else 640.dp, footer = footer) {
        Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(20.dp)) {
                Title(title)
                before()
                Fields(l, set, appId)
            }
            if (side) Column(Modifier.width(340.dp).padding(top = 8.dp), Arrangement.spacedBy(10.dp)) { Note(s(Res.string.preview)); StorePreview(l, profile, appId) }
        }
        if (!side) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Note(s(Res.string.preview)); StorePreview(l, profile, appId) }
    }
}

@Composable
private fun Fields(l: Listing, set: (Listing) -> Unit, appId: String) {
    val ui = LocalUi.current
    var more by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
        val change = s(Res.string.change_icon)
        Surface({ ui.run { ui.host.pick(Pick.Picture).firstOrNull()?.let { f -> ui.slot.icon(f)?.let { set(l.copy(icon = it)) } ?: ui.say(Res.string.error_picture) } } }, Modifier.semantics { contentDescription = change }, shape = MaterialTheme.shapes.medium) { AppIcon(l.icon, l.name, appId, 72.dp) }
        Field(l.name, { set(l.copy(name = it.take(50))) }, s(Res.string.field_app_name), Modifier.weight(1f))
    }
    Field(l.summary, { set(l.copy(summary = it.replace('\n', ' ').take(120))) }, s(Res.string.field_summary), hint = s(Res.string.field_summary_hint))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s(Res.string.field_pictures), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            l.pictures.forEachIndexed { i, p -> Shot(p, i, l.pictures.size, { set(l.copy(pictures = l.pictures - p)) }) { by -> set(l.copy(pictures = l.pictures.toMutableList().also { it.add(i + by, it.removeAt(i)) })) } }
            if (l.pictures.size < 8) {
                val label = s(Res.string.add_picture)
                Surface(
                    {
                        if (!adding) ui.run {
                            val files = ui.host.pick(Pick.Picture, several = true).take(8 - l.pictures.size)
                            adding = true
                            try {
                                val good = files.mapNotNull { ui.slot.screenshot(it) }
                                if (good.size < files.size) ui.say(Res.string.error_picture)
                                set(l.copy(pictures = (l.pictures + good).distinctBy { it.file?.sha256 ?: it.url }))
                            } finally { adding = false }
                        }
                    },
                    Modifier.size(96.dp, 170.dp).semantics { contentDescription = label }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) { Box(contentAlignment = Alignment.Center) { if (adding) LoadingIndicator() else Icon(Icons.Plus, null, Modifier.size(24.dp)) } }
            }
        }
        if (l.pictures.isEmpty()) Note(s(Res.string.field_pictures_hint))
    }
    if (!more) Quiet(s(Res.string.field_more), { more = true }, Flush)
    else {
        Field(l.description, { set(l.copy(description = it.take(8000))) }, s(Res.string.field_description), hint = s(Res.string.field_description_hint), lines = 5)
        Field(l.website, { set(l.copy(website = it.trim())) }, s(Res.string.field_website), hint = "https://", keyboard = KeyboardType.Uri)
        Field(l.sourceCode, { set(l.copy(sourceCode = it.trim())) }, s(Res.string.field_source), hint = "https://", keyboard = KeyboardType.Uri)
        Field(l.license, { set(l.copy(license = it.trim().take(48))) }, s(Res.string.field_license), hint = "MIT")
        var words by remember { mutableStateOf(l.categories.joinToString(", ")) }
        Field(words, { v -> words = v; set(l.copy(categories = v.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(10))) }, s(Res.string.field_categories), last = true)
    }
}

@Composable
private fun Shot(p: Picture, index: Int, count: Int, onRemove: () -> Unit, onMove: (Int) -> Unit) {
    val image = rememberPicture(p)
    var menu by remember { mutableStateOf(false) }
    val label = "${s(Res.string.field_pictures)} ${index + 1}"
    Box {
        Surface({ menu = true }, Modifier.height(170.dp).aspectRatio(ratio(p)).semantics { contentDescription = label }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
            image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        DropdownMenu(menu, { menu = false }) {
            if (index > 0) DropdownMenuItem({ Text(s(Res.string.move_left)) }, { menu = false; onMove(-1) })
            if (index < count - 1) DropdownMenuItem({ Text(s(Res.string.move_right)) }, { menu = false; onMove(1) })
            DropdownMenuItem({ Text(s(Res.string.remove)) }, { menu = false; onRemove() })
        }
    }
}

private fun ratio(p: Picture) = if (p.width > 0 && p.height > 0) (p.width.toFloat() / p.height).coerceIn(0.42f, 2.2f) else 0.5f

/** How the page will look to people in the store. */
@Composable
fun StorePreview(l: Listing, profile: Profile, appId: String) = Surface(Modifier.fillMaxWidth().widthIn(max = 420.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLowest, border = androidx.compose.foundation.BorderStroke(1.dp, LocalExtra.current.hairline)) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(l.icon, l.name, appId, 60.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(l.name.ifBlank { "…" }, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(profile, 18.dp)
                    Text(profile.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (l.pictures.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            for (p in l.pictures) Box(Modifier.height(230.dp).aspectRatio(ratio(p)).clip(MaterialTheme.shapes.medium).border(0.5.dp, LocalExtra.current.hairline, MaterialTheme.shapes.medium)) {
                rememberPicture(p)?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        if (l.summary.isNotBlank()) Text(l.summary, style = MaterialTheme.typography.titleSmall)
        if (l.description.isNotBlank()) Markdown(l.description, color = MaterialTheme.colorScheme.onSurfaceVariant, maxBlocks = 12)
    }
}
