package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitorpamplona.quartz.nip01Core.core.hexToByteArray
import com.vitorpamplona.quartz.nip19Bech32.toNpub
import dev.slot.core.model.Access
import dev.slot.core.model.Door
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotState
import dev.slot.core.net.Connected
import dev.slot.core.net.SignerProblem
import dev.slot.core.net.Signers
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Search
import dev.slot.ui.res.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.jetbrains.compose.resources.StringResource

@Composable
fun ProfilesScreen(state: SlotState) {
    val ui = LocalUi.current
    var adding by remember { mutableStateOf(false) }
    Page(title = s(Res.string.profiles), back = false, onRefresh = { for (p in state.profiles) { ui.slot.refreshProfile(p.id); ui.slot.look(p.id, 0) } }) {
        Lead(s(Res.string.profiles_body))
        if (state.profiles.isNotEmpty()) Group {
            for (p in state.profiles) {
                val n = state.apps.count { it.profileId == p.id && !it.removed }
                Entry(p.name.ifBlank { s(Res.string.unnamed) }, s(accessText(p)), picture = { Avatar(p, 48.dp) }, onClick = { ui.nav.go(Route.Profile(p.id)) }) {
                    Text(if (n == 1) s(Res.string.profile_app_one) else s(Res.string.profile_apps, n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Group {
            Entry(s(Res.string.profile_new), s(Res.string.profile_new_note), Icons.Plus, onClick = { adding = true })
            Entry(s(Res.string.connect_profile), s(Res.string.connect_profile_note), Icons.Link, onClick = { ui.nav.go(Route.Connect()) })
        }
    }
    if (adding) NewProfile { adding = false }
}

@Composable
private fun NewProfile(onClose: () -> Unit) {
    val ui = LocalUi.current
    var name by remember { mutableStateOf("") }
    var picture by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun make() {
        if (busy || name.isBlank()) return
        busy = true
        ui.run { try { ui.slot.addProfile(ui.slot.signers.create(), name.trim(), picture); onClose() } finally { busy = false } }
    }
    Dialog(s(Res.string.profile_new), onClose, s(Res.string.save), ::make, enabled = name.isNotBlank(), busy = busy) {
        ProfileFields(name, { name = it }, picture, { picture = it }, ::make)
        Note(s(Res.string.profile_local_note))
    }
}

@Composable
fun ProfileScreen(id: String, state: SlotState) {
    val ui = LocalUi.current
    val p = state.profile(id)
    var leaving by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val active = LocalActive.current
    LaunchedEffect(p == null, active) { if (p == null && active) ui.nav.root(Route.Profiles) }
    LaunchedEffect(id) { ui.slot.refreshProfile(id) }
    LaunchedEffect(id) { ui.slot.look(id) }
    if (p == null) return
    val apps = state.apps.filter { it.profileId == id }
    val compact = LocalCompact.current
    Page(barTitle = p.name.ifBlank { s(Res.string.unnamed) }, onRefresh = { ui.slot.refreshProfile(id); ui.slot.look(id, 0) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p, if (compact) 76.dp else 88.dp)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Title(p.name.ifBlank { s(Res.string.unnamed) })
                if (p.admission.door == Door.Unknown) Text(s(accessText(p)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (p.admission.door == Door.Open) Status(s(Res.string.profile_known), Tone.Good)
                else Status(p.admission.askedAt?.let { s(Res.string.profile_asked, formatDate(it, ui.host.locale())) } ?: s(Res.string.profile_unknown), Tone.Neutral)
            }
        }
        if (apps.isNotEmpty()) Group(title = s(Res.string.profile_its_apps)) {
            for (a in apps) Entry(a.name, picture = { AppIcon(a.icon(), a.name, a.id, 44.dp) }, note = { Status(where(a, p), status(a, p).second) }, onClick = { ui.openApp(a) })
        }
        SearchLine(id, apps.isEmpty())
        Group {
            Entry(s(Res.string.profile_edit), s(Res.string.profile_edit_short), Icons.Pencil, onClick = { editing = true })
            Entry(s(Res.string.thanks), p.lightning.ifEmpty { s(Res.string.thanks_none) }, Icons.Heart, onClick = { ui.nav.go(Route.Thanks(id)) })
        }
        Group {
            Cell { Fact(Icons.Key, s(accessText(p))) }
            Cell { Detail(s(Res.string.profile_id), remember(id) { id.hexToByteArray().toNpub() }) }
            if (p.access is Access.OnDevice) Entry(s(Res.string.profile_export), null, Icons.Open, onClick = { leaving = true })
        }
        if (apps.isEmpty()) Quiet(s(Res.string.remove), { removing = true }, Flush, danger = true) else Note(s(Res.string.profile_remove_blocked, p.name))
    }
    if (editing) EditProfile(p) { editing = false }
    if (leaving) KeyLeaves(s(Res.string.profile_export), s(Res.string.key_leaves_profile), { leaving = false }) { leaving = false; exporting = true }
    if (exporting) PasswordDialog(s(Res.string.profile_export), s(Res.string.profile_export_body), { exporting = false }) { password ->
        ui.run { ui.slot.exportProfile(id, password)?.let { ui.copy(it, secret = true) } }
    }
    if (removing) Dialog(s(Res.string.profile_remove_title, p.name), { removing = false }, s(Res.string.remove), { removing = false; ui.run { ui.slot.removeProfile(id) } }, danger = true) {
        // What stands in the file comes back with it. Only without one is this for good.
        val saved = state.recovery.savedAt != null && state.recovery.current
        Lead(s(if (p.access !is Access.OnDevice) Res.string.profile_remove_signer else if (saved) Res.string.profile_remove_saved else Res.string.profile_remove_body))
        if (!saved && p.access is Access.OnDevice) Quiet(s(Res.string.recovery_save), { removing = false; ui.nav.go(Route.SaveRecovery()) }, Flush)
    }
}

/** Says how the search for a profile's apps on the store stands. Silent once there is something to show. */
@Composable
fun SearchLine(id: String, empty: Boolean) {
    val ui = LocalUi.current
    val searches by ui.slot.searches.collectAsState()
    when (searches[id]) {
        Search.Looking, null -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { LoadingIndicator(Modifier.size(28.dp)); Note(s(Res.string.search_looking)) }
        Search.Unreachable -> FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.search_unreachable)); Quiet(s(Res.string.retry), { ui.run { ui.slot.look(id, 0) } }) }
        Search.Done -> if (empty) FlowRow(itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.search_none)); Quiet(s(Res.string.search_again), { ui.run { ui.slot.look(id, 0) } }) }
    }
}

@Composable
private fun EditProfile(p: Profile, onClose: () -> Unit) {
    val ui = LocalUi.current
    var name by remember { mutableStateOf(p.name) }
    var picture by remember { mutableStateOf<PickedFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun save() {
        if (busy || name.isBlank()) return
        busy = true
        ui.run {
            try {
                if (ui.slot.editProfile(p.id, name, p.lightning, picture)) { onClose(); ui.say(Res.string.profile_saved) } else ui.say(Res.string.error_unsent)
            } finally { busy = false }
        }
    }
    Dialog(s(Res.string.profile_edit), onClose, s(Res.string.save), ::save, enabled = name.isNotBlank() && (name != p.name || picture != null), busy = busy) {
        ProfileFields(name, { name = it }, picture, { picture = it }, ::save, p)
        Note(s(if (p.announced) Res.string.profile_edit_note else Res.string.profile_local_note))
    }
}

/** Uses a profile the person already has, without ever asking which protocol it speaks. */
@Composable
fun ConnectScreen(forApp: String?) {
    val ui = LocalUi.current
    val signers = ui.slot.signers
    var pasted by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<StringResource?>(null) }
    val device = ui.slot.platform.deviceSigner
    val present by produceState(false) { value = device != null && runCatching { device.available() }.getOrDefault(false) }
    // A code is only shown once its meeting places have proven to work. Each new one gets a fresh look.
    var tries by remember { mutableStateOf(0) }
    var looking by remember { mutableStateOf(true) }
    var invitation by remember { mutableStateOf<Signers.Invitation?>(null) }
    var asking by remember { mutableStateOf<Job?>(null) }

    suspend fun finish(c: Connected) {
        busy = true
        try {
            val p = ui.slot.addProfile(c)
            if (forApp != null) ui.slot.assign(forApp, p.id)
            val owner = forApp?.let { ui.slot.state.value.app(it)?.profileId }
            if (owner != null && owner != p.id) {
                // Reconnecting with another profile open in the signer happens easily, and would look like it worked.
                ui.say(Res.string.connect_other, ui.slot.state.value.profile(owner)?.name.orEmpty())
                tries++
                return
            }
            val answered = runCatching { ui.slot.adoptApps(p.id) }.getOrElse { if (it is CancellationException) throw it else null } != null
            val found = ui.slot.state.value.apps.count { it.profileId == p.id && it.isPublished && !it.removed }
            val name = p.name.ifBlank { org.jetbrains.compose.resources.getString(Res.string.unnamed) }
            if (!answered) ui.say(Res.string.connect_done_later, name)
            else if (found == 1) ui.say(Res.string.connect_done_one, name)
            else if (found > 1) ui.say(Res.string.connect_done_apps, name, found) else ui.say(Res.string.connect_done, name)
            if (forApp != null && ui.slot.state.value.app(forApp) != null) ui.nav.back() else ui.nav.root(if (found > 0) Route.Home else Route.Profile(p.id))
        } finally {
            busy = false
        }
    }

    /** Failures belong next to the field that caused them. */
    fun attempt(get: suspend () -> Connected) {
        if (busy) return
        busy = true
        error = null
        ui.run {
            try { finish(get()) } catch (e: SignerProblem) { error = explain(e) } finally { busy = false }
        }
    }
    LaunchedEffect(tries) {
        looking = true
        invitation = null
        val code = signers.invite()
        looking = false
        invitation = code ?: return@LaunchedEffect
        try { finish(code.await { busy = true }) } catch (e: CancellationException) { throw e } catch (e: Throwable) { ui.say(explain(e)); busy = false; tries++ }
    }
    // On a phone the signer app is usually on that same phone, where a code can't be scanned.
    val phone = LocalCompact.current && ui.host.hasShareSheet
    var scanning by remember { mutableStateOf(!phone) }
    Page(width = 600.dp, barTitle = s(Res.string.connect_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.connect_title)); Lead(s(Res.string.connect_body)) }
        val desktop = ui.slot.platform.name == "desktop"
        fun useDevice() {
            asking?.cancel()
            error = null
            asking = ui.run {
                try { finish(signers.connectDevice()) } catch (e: SignerProblem) { ui.say(explain(e)) } finally { asking = null }
            }
        }
        val waiting = asking != null && !busy
        when {
            waiting && desktop -> Banner(Tone.Neutral, s(Res.string.connect_device_waiting), s(Res.string.connect_device_waiting_body)) {
                Secondary(s(Res.string.approve_again), ::useDevice)
                Quiet(s(Res.string.cancel), { asking?.cancel(); asking = null })
            }
            present && desktop -> Group { Entry(s(Res.string.connect_device_web), s(Res.string.connect_device_desktop_note), Icons.Open, onClick = ::useDevice) }
            present -> Actions { Primary(s(if (device?.access is Access.Browser) Res.string.connect_device_web else Res.string.connect_device_android), ::useDevice, busy = busy) }
            phone && !scanning -> Actions { Primary(s(Res.string.connect_open), { invitation?.code?.let { if (!ui.host.open(it)) ui.say(Res.string.connect_error_missing) } }, enabled = invitation != null, busy = busy || looking) }
        }
        if (!scanning) {
            if (busy) Loading(s(Res.string.connect_found))
            Group { Entry(s(Res.string.connect_elsewhere), s(Res.string.connect_elsewhere_note), Icons.Code, onClick = { scanning = true }) }
        } else Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                val code = invitation?.code
                Text(s(if (busy) Res.string.connect_found else if (code != null) Res.string.connect_scan else if (looking) Res.string.connect_preparing else Res.string.connect_no_place), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Box(Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f), Alignment.Center) {
                    when {
                        busy || looking -> LoadingIndicator(Modifier.size(64.dp))
                        code != null -> QrImage(code, Modifier.fillMaxSize(), s(Res.string.connect_scan), light = true)
                        else -> Secondary(s(Res.string.retry), { tries++ })
                    }
                }
                if (code != null && !busy) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.connect_waiting)); Quiet(s(Res.string.copy_link), { ui.copy(code, secret = true, said = Res.string.link_copied) }) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            fun go() = attempt { signers.connect(pasted, password.ifEmpty { null }) }
            Field(pasted, { pasted = it.trimStart(); error = null }, s(if (scanning) Res.string.connect_paste else Res.string.connect_paste_only), hint = s(Res.string.connect_paste_hint), secret = true, last = true, onDone = ::go, error = error?.let { s(it) })
            if (signers.needsPassword(pasted)) Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::go)
            Actions { Secondary(s(Res.string.connect_action), ::go, enabled = pasted.trim().length > 5 && !busy) }
        }
    }
}
