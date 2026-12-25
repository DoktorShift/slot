package dev.slot.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.slot.core.io.readAll
import dev.slot.core.model.Door
import dev.slot.core.model.Listing
import dev.slot.core.model.Picture
import dev.slot.core.model.Profile
import dev.slot.core.model.SetupNote
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Safety
import dev.slot.core.model.SlotState
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Naming
import dev.slot.core.publish.Versions
import dev.slot.ui.res.*

/** Everything still missing before an app can go out, one question at a time. Answered questions never come back. */
@Composable
fun SetupScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val later = app.setup.later == state.recovery.secretsVersion
    val profile = state.profile(app.profileId)
    val draft = app.draft
    val active = LocalActive.current
    LaunchedEffect(app.job, draft, active) {
        if (!active) return@LaunchedEffect
        if (app.job != null) ui.nav.swap(Route.Progress(app.id)) else if (draft == null) ui.nav.swap(Route.App(app.id))
    }
    if (draft == null || app.job != null) return
    val r = state.recovery
    when {
        profile == null -> WhoStep(app, state)
        ui.renewing(r) -> Page { LoadingIndicator(Modifier.size(44.dp)); Lead(s(Res.string.recovery_renewing)) }
        // There is no way around the file: without it, one lost device ends the app for good. After the first time it takes one click.
        !r.current && (r.savedAt == null || !app.isPublished) -> RecoverySaver(onSaved = {})
        r.safety == Safety.OnlyHere && !later && !app.isPublished -> CopySaver(state, onLater = { ui.run { ui.slot.editSetup(app.id) { it.copy(later = r.secretsVersion) } } }, onDone = {})
        app.isPublished || app.releases.isNotEmpty() -> UpdateStep(app, profile)
        else -> DescribeStep(app, profile)
    }
}

@Composable
private fun WhoStep(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val begun = remember { app.setup }
    var chosen by remember { mutableStateOf(begun.profileId?.takeIf { state.profile(it) != null }) }
    var fresh by remember { mutableStateOf(state.profiles.isEmpty() || begun.fresh == true) }
    var name by remember { mutableStateOf(begun.name) }
    var picture by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { begun.picture?.let { kept -> if (picture == null) picture = ui.slot.reopen(kept) } }
    Keep(Triple(name, chosen, fresh)) { (n, c, f) -> ui.slot.editSetup(app.id) { it.copy(name = n, profileId = c, fresh = f) } }

    fun next() {
        if (busy) return
        busy = true
        ui.run {
            try {
                val id = if (fresh) ui.slot.addProfile(ui.slot.signers.create(), name.trim(), picture).id else chosen ?: return@run
                ui.slot.assign(app.id, id)
                ui.slot.editSetup(app.id) { SetupNote(later = it.later) }
            } finally {
                busy = false
            }
        }
    }
    Page(width = 600.dp, barTitle = s(Res.string.step_profile_title), action = {
        Actions {
            Primary(s(Res.string.continue_), ::next, enabled = if (fresh) name.isNotBlank() else chosen != null, busy = busy)
            Quiet(s(Res.string.profile_have), { ui.nav.go(Route.Connect(app.id)) })
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.step_profile_title)); Lead(s(Res.string.step_profile_body)) }
        if (state.profiles.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Group {
                for (p in state.profiles) Choice(!fresh && chosen == p.id, p.name.ifBlank { s(Res.string.unnamed) }, s(accessText(p)), picture = { Avatar(p, 40.dp) }) { chosen = p.id; fresh = false }
                Choice(fresh, s(Res.string.profile_new), null) { fresh = true }
            }
            Note(s(Res.string.profile_pick_note))
        }
        if (fresh) {
            ProfileFields(name, { name = it }, picture, { file -> picture = file; ui.slot.keep { val kept = ui.slot.icon(file); ui.slot.editSetup(app.id) { it.copy(picture = kept) } } }, ::next)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Note(s(Res.string.profile_local_note)); Note(s(Res.string.profile_have_note)) }
        }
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
        Field(name, { onName(it.take(60)) }, s(Res.string.profile_name), Modifier.weight(1f), last = true, onDone = onDone, caps = KeyboardCapitalization.Words)
    }
}

@Composable
private fun DescribeStep(app: SlotApp, profile: Profile) {
    val ui = LocalUi.current
    var listing by remember(app.id) { mutableStateOf(app.listing) }
    // Typing is kept as you go, so closing the window loses nothing.
    Keep(listing) { ui.slot.editListing(app.id, it) }
    fun publish() = ui.run { ui.slot.editListing(app.id, listing); ui.slot.publish(app.id); ui.nav.swap(Route.Progress(app.id)) }
    val more = listOf(discard(app))
    var naming by remember { mutableStateOf(false) }
    val version = app.draft?.versionName.orEmpty()
    if (naming) NameVersion(app, version, { naming = false }) { ui.run { ui.slot.editVersion(app.id, it) } }
    ListingEditor(
        s(Res.string.step_describe_title), listing, { listing = it }, profile, app.id, more, rows = { Entry(s(Res.string.version_first), version, Icons.Tag, onClick = { naming = true }) },
        before = {
            if (app.packed != null) Lead(s(Res.string.pack_filled))
            app.draft?.hints?.takeIf { it.isNotEmpty() }?.let { Hints(app) }
        },
        after = {
            // Said before the button is pressed, so that the wait is no surprise after it.
            if (profile.admission.door == Door.Closed || profile.made && profile.admission.door == Door.Unknown) Fact(Icons.Clock, s(Res.string.door_soon))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Terms(); Note(s(Res.string.kept)) }
        },
    ) { PublishBar(s(Res.string.publish_name, listing.name), profile, listing.name.isNotBlank(), more, ::publish) }
}

@Composable
private fun Terms() {
    val ui = LocalUi.current
    Text(s(Res.string.publish_terms), Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(role = Role.Button) { ui.host.open(ui.slot.config.termsPage) }.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Throws away a file and what was written for it, but only after asking. */
@Composable
private fun discard(app: SlotApp): Item {
    val ui = LocalUi.current
    var asking by remember { mutableStateOf(false) }
    if (asking) Dialog(s(Res.string.discard_title), { asking = false }, s(Res.string.discard), {
        asking = false
        ui.run { ui.slot.discardDraft(app.id); ui.nav.root(if (app.isPublished) Route.App(app.id) else Route.Home) }
    }, danger = true) { Lead(s(if (app.isPublished) Res.string.discard_body_live else Res.string.discard_body)) }
    return Item(s(Res.string.discard), Icons.Trash, danger = true) { asking = true }
}

/** The name an app goes out under stands right next to the button that sends it. */
@Composable
fun PublishBar(text: String, profile: Profile, enabled: Boolean, more: List<Item> = emptyList(), onClick: () -> Unit) {
    val name: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(profile, 24.dp)
            Text(s(Res.string.publish_as, profile.name.ifBlank { s(Res.string.unnamed) }), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (LocalCompact.current) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) { name(); Actions { Primary(text, onClick, enabled = enabled) } }
    else Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { More(more); name(); Primary(text, onClick, enabled = enabled) }
}

/** What the new seal may affect, so nobody finds out from their users. */
@Composable
private fun Hints(app: SlotApp) {
    val ui = LocalUi.current
    val hints = app.draft?.hints ?: return
    Banner(Tone.Warn, s(Res.string.hints_title), hints.map { hintText(it) }.joinToString("\n")) {
        app.certificate?.let { c -> Secondary(s(Res.string.copy_seal), { ui.copy(fingerprint(c)) }, icon = Icons.Copy) }
    }
}

fun fingerprint(sha256: String) = sha256.uppercase().chunked(2).joinToString(":")

@Composable
private fun UpdateStep(app: SlotApp, profile: Profile) {
    val ui = LocalUi.current
    val draft = app.draft ?: return
    var notes by remember(draft.file.name) { mutableStateOf(draft.notes) }
    var version by remember(draft.file.name) { mutableStateOf(draft.versionName) }
    val taken = Versions.taken(version, draft.versionCode, app.releases)
    Keep(notes) { ui.slot.editNotes(app.id, it) }
    Keep(version) { ui.slot.editVersion(app.id, it) }
    fun publish() = ui.run { ui.slot.editNotes(app.id, notes); ui.slot.editVersion(app.id, version); ui.slot.publish(app.id); ui.nav.swap(Route.Progress(app.id)) }
    val last = app.live?.versionName
    val sizes = stepsAfter(app)
    // Whoever gives names has to find the next one, so the question is asked right here.
    val words = last != null && Versions.naming(last) == Naming.Words
    // The same goes for a word of one's own after the number. Cities come by themselves.
    val lastWord = last?.takeIf { !words }?.let { Versions.split(it).second }.orEmpty().takeIf { !Versions.isCity(it) }.orEmpty()
    val number = Versions.split(version).first
    var word by remember(draft.file.name) { mutableStateOf(Versions.split(draft.versionName).second) }
    var naming by remember { mutableStateOf(false) }
    if (naming) NameVersion(app, version, { naming = false }) { version = it; word = Versions.split(it).second }
    val compact = LocalCompact.current
    val more = listOf(discard(app))
    Page(width = 660.dp, barTitle = s(Res.string.update_title, app.name, version), actions = { if (compact) More(more) }, footer = { PublishBar(s(Res.string.publish_version, version), profile, version.isNotBlank() && !taken, more, ::publish) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.icon(), app.name, app.id, 60.dp)
            Title(s(Res.string.update_title, app.name, version), Modifier.weight(1f))
        }
        VersionLine(tagsOf(app, 8) + Tag(version, s(Res.string.version_next), Hang.Next), tintFor(app.id))
        Field(notes, { notes = it.take(4000) }, s(Res.string.update_notes), hint = s(Res.string.update_notes_hint), lines = 4)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (sizes.isNotEmpty()) {
                Text(s(Res.string.version_question), style = MaterialTheme.typography.titleSmall)
                Options(sizes, sizes.firstOrNull { it.title == number }?.value, { version = Versions.take(it, if (lastWord.isEmpty()) Versions.split(version).second else word) })
            } else if (words) Field(version, { version = Versions.clean(it) }, s(Res.string.version_words), hint = s(Res.string.version_words_hint, last), error = if (taken) s(Res.string.version_taken, version.trim()) else null, last = true)
            if (lastWord.isNotEmpty()) Field(word, { w -> word = Versions.clean(w).trimStart { it.isDigit() || it == '(' }.take(16); version = Versions.join(number, word) }, s(Res.string.version_word), Modifier.padding(top = 8.dp), hint = s(Res.string.version_words_hint, lastWord), last = true)
            if (taken && !words) Note(s(Res.string.version_taken, version), color = MaterialTheme.colorScheme.error)
            else Note(s(if (draft.raisedFrom != null) Res.string.update_raised else Res.string.version_note))
        }
        if (draft.hints.isNotEmpty()) Hints(app)
        Group {
            Entry(s(Res.string.version_change), version.trim(), Icons.Tag, onClick = { naming = true })
            Entry(s(Res.string.edit_listing), s(Res.string.edit_with), Icons.Pencil, onClick = { ui.nav.go(Route.Edit(app.id)) })
        }
        Note(s(Res.string.kept))
    }
}

@Composable
fun EditScreen(app: SlotApp, state: SlotState) {
    val ui = LocalUi.current
    val profile = state.profile(app.profileId) ?: Profile(app.profileId.orEmpty(), "")
    var listing by remember(app.id) { mutableStateOf(app.listing) }
    // While a new version waits, the changed page goes out together with it.
    val together = app.draft != null
    Keep(listing) { ui.slot.editListing(app.id, it) }
    val more = listOfNotNull(app.before?.let { old -> Item(s(Res.string.changes_undo), Icons.Undo) { listing = old; ui.slot.keep { ui.slot.undoListing(app.id) } } })
    ListingEditor(s(Res.string.edit_listing), listing, { listing = it }, profile, app.id, more, after = { Note(s(Res.string.kept)) }) {
        PublishBar(if (together) s(Res.string.done) else s(Res.string.publish_changes), profile, listing.name.isNotBlank() && (together || app.edited || listing != app.listing), more) {
            ui.run {
                ui.slot.editListing(app.id, listing)
                if (together) ui.nav.back() else { ui.slot.publishListing(app.id); ui.nav.swap(Route.Progress(app.id)) }
            }
        }
    }
}

@Composable
private fun ListingEditor(title: String, l: Listing, set: (Listing) -> Unit, profile: Profile, appId: String, more: List<Item>, rows: @Composable () -> Unit = {}, before: @Composable () -> Unit = {}, after: @Composable () -> Unit = {}, footer: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val side = maxWidth >= 860.dp
    var looking by remember { mutableStateOf(false) }
    Page(width = if (side) 1020.dp else 640.dp, barTitle = l.name.ifBlank { title }, footer = footer, actions = { if (!side) Quiet(s(Res.string.preview), { looking = true }); if (LocalCompact.current) More(more) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(44.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(22.dp)) {
                Title(title)
                before()
                Fields(l, set, appId, rows)
                after()
            }
            if (side) Column(Modifier.width(340.dp).padding(top = 8.dp), Arrangement.spacedBy(10.dp)) { Note(s(Res.string.preview)); StorePreview(l, profile, appId) }
        }
    }
    if (looking) Dialog(s(Res.string.preview), { looking = false }) { StorePreview(l, profile, appId) }
}

@Composable
private fun Fields(l: Listing, set: (Listing) -> Unit, appId: String, rows: @Composable () -> Unit) {
    val ui = LocalUi.current
    val compact = LocalCompact.current
    var part by remember { mutableStateOf<Part?>(null) }
    var adding by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
        val change = s(Res.string.change_icon)
        Surface({ ui.run { ui.host.pick(Pick.Picture).firstOrNull()?.let { f -> ui.slot.icon(f)?.let { set(l.copy(icon = it)) } ?: ui.say(Res.string.error_picture) } } }, Modifier.semantics { contentDescription = change }, shape = MaterialTheme.shapes.medium) { AppIcon(l.icon, l.name, appId, 72.dp) }
        Field(l.name, { set(l.copy(name = it.take(50))) }, s(Res.string.field_app_name), Modifier.weight(1f), caps = KeyboardCapitalization.Words)
    }
    Field(l.summary, { set(l.copy(summary = it.replace('\n', ' ').take(120))) }, s(Res.string.field_summary), hint = s(Res.string.field_summary_hint))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s(Res.string.field_pictures), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.bleed().horizontalScroll(rememberScrollState()).padding(horizontal = if (LocalCompact.current) PageEdge else 0.dp), Arrangement.spacedBy(10.dp)) {
            l.pictures.forEachIndexed { i, p -> Shot(p, i, l.pictures.size, { ui.viewing = Viewing(l.pictures, l.name, i) }, { set(l.copy(pictures = l.pictures - p)) }) { by -> set(l.copy(pictures = l.pictures.toMutableList().also { it.add(i + by, it.removeAt(i)) })) } }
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
                    Modifier.size(96.dp, 170.dp).semantics { contentDescription = label }, shape = MaterialTheme.shapes.medium, color = LocalExtra.current.sheet, contentColor = MaterialTheme.colorScheme.primary,
                ) { Box(contentAlignment = Alignment.Center) { if (adding) LoadingIndicator() else Icon(Icons.Plus, null, Modifier.size(24.dp)) } }
            }
        }
        if (l.pictures.isEmpty()) Note(s(Res.string.field_pictures_hint))
    }
    val describe: @Composable (Int) -> Unit = { lines -> Field(l.description, { set(l.copy(description = it.take(8000))) }, s(Res.string.field_description), hint = s(Res.string.field_description_hint), lines = lines) }
    if (!compact) describe(6)
    // The rest stays one step away, with what is already there in sight. On a phone long texts get a place of their own.
    Group {
        if (compact) Entry(s(Res.string.field_description), l.description.lineSequence().firstOrNull { it.isNotBlank() }?.replace("**", "")?.trim('#', '*', '-', ' ')?.short() ?: s(Res.string.description_none), Icons.Text, onClick = { part = Part.Description })
        rows()
        val known = listOf(l.website, l.sourceCode).map { it.removePrefix("https://").removePrefix("www.").trimEnd('/') } + l.license + l.categories
        Entry(s(Res.string.links_title), known.filter { it.isNotBlank() }.joinToString(", ").short().ifEmpty { s(Res.string.links_none) }, Icons.Link, onClick = { part = Part.Links })
    }
    val end = if (compact) s(Res.string.done) else null
    when (part) {
        Part.Description -> Dialog(s(Res.string.field_description), { part = null }, end, { part = null }) { describe(9) }
        Part.Links -> Dialog(s(Res.string.links_title), { part = null }, end, { part = null }) {
            Field(l.website, { set(l.copy(website = it.trim())) }, s(Res.string.field_website), hint = "https://", keyboard = KeyboardType.Uri)
            Field(l.sourceCode, { set(l.copy(sourceCode = it.trim())) }, s(Res.string.field_source), hint = "https://", keyboard = KeyboardType.Uri)
            Field(l.license, { set(l.copy(license = it.trim().take(48))) }, s(Res.string.field_license), hint = "MIT", caps = KeyboardCapitalization.None)
            var words by remember { mutableStateOf(l.categories.joinToString(", ")) }
            Field(words, { v -> words = v; set(l.copy(categories = v.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(10))) }, s(Res.string.field_categories), last = true, caps = KeyboardCapitalization.None)
        }
        null -> {}
    }
}

private enum class Part { Description, Links }

private fun String.short() = if (length <= 72) this else take(70).trimEnd() + "…"

@Composable
private fun Shot(p: Picture, index: Int, count: Int, onLook: () -> Unit, onRemove: () -> Unit, onMove: (Int) -> Unit) {
    val image = rememberPicture(p)
    var menu by remember { mutableStateOf(false) }
    val label = "${s(Res.string.field_pictures)} ${index + 1}"
    Box {
        Surface({ menu = true }, Modifier.height(170.dp).aspectRatio(p.ratio(image)).semantics { contentDescription = label }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
            image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(s(Res.string.picture_look)) }, { menu = false; onLook() })
            if (index > 0) DropdownMenuItem({ Text(s(Res.string.move_left)) }, { menu = false; onMove(-1) })
            if (index < count - 1) DropdownMenuItem({ Text(s(Res.string.move_right)) }, { menu = false; onMove(1) })
            DropdownMenuItem({ Text(s(Res.string.remove)) }, { menu = false; onRemove() })
        }
    }
}

/** How the page will look to people in the store. */
@Composable
fun StorePreview(l: Listing, profile: Profile, appId: String) = Surface(Modifier.fillMaxWidth().widthIn(max = 420.dp), shape = MaterialTheme.shapes.extraLarge, color = LocalExtra.current.sheet) {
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
            for (p in l.pictures) {
                val image = rememberPicture(p)
                Box(Modifier.height(230.dp).aspectRatio(p.ratio(image)).clip(MaterialTheme.shapes.medium).border(0.5.dp, LocalExtra.current.hairline, MaterialTheme.shapes.medium)) {
                    image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
            }
        }
        if (l.summary.isNotBlank()) Text(l.summary, style = MaterialTheme.typography.titleSmall)
        if (l.description.isNotBlank()) Markdown(l.description, color = MaterialTheme.colorScheme.onSurfaceVariant, maxBlocks = 12)
    }
}
