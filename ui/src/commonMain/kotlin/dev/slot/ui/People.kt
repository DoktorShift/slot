package dev.slot.ui

import androidx.compose.foundation.layout.FlowRow
import dev.slot.core.model.Profile
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitorpamplona.quartz.nip01Core.core.hexToByteArray
import com.vitorpamplona.quartz.nip19Bech32.toNpub
import dev.slot.core.model.Access
import dev.slot.core.model.Door
import dev.slot.core.model.SlotState
import dev.slot.core.net.Connected
import dev.slot.core.net.SignerProblem
import dev.slot.core.platform.PickedFile
import dev.slot.ui.res.*
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource

@Composable
fun ProfilesScreen(state: SlotState) {
    val ui = LocalUi.current
    var adding by remember { mutableStateOf(false) }
    Page(title = s(Res.string.profiles), back = false) {
        Lead(s(Res.string.profiles_body))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (p in state.profiles) Card(Modifier.fillMaxWidth(), onClick = { ui.nav.go(Route.Profile(p.id)) }, padding = 16.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p, 52.dp)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Text(p.name.ifBlank { s(Res.string.unnamed) }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s(accessText(p)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val n = state.apps.count { it.profileId == p.id && !it.removed }
                    Chip(if (n == 1) s(Res.string.profile_app_one) else s(Res.string.profile_apps, n))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Secondary(s(Res.string.profile_new), { adding = true }, icon = Icons.Plus)
            Quiet(s(Res.string.connect_profile), { ui.nav.go(Route.Connect()) })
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
    var exporting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(p == null) { if (p == null) ui.nav.root(Route.Profiles) }
    LaunchedEffect(id) { ui.slot.refreshProfile(id) }
    if (p == null) return
    val apps = state.apps.filter { it.profileId == id }
    Page {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p, 84.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Title(p.name.ifBlank { s(Res.string.unnamed) })
                Quiet(s(Res.string.profile_edit), { editing = true }, Flush)
            }
        }
        Column {
            Fact(Icons.Key, s(accessText(p)))
            if (p.admission.door != Door.Unknown) Fact(if (p.admission.door == Door.Open) Icons.Check else Icons.Clock, s(if (p.admission.door == Door.Open) Res.string.profile_known else Res.string.profile_unknown), if (p.admission.door == Door.Open) Tone.Good else Tone.Neutral)
        }
        Card(Modifier.fillMaxWidth(), padding = 12.dp) { Entry(s(Res.string.thanks), p.lightning.ifEmpty { s(Res.string.thanks_none) }, Icons.Heart, onClick = { ui.nav.go(Route.Thanks(id)) }) }
        if (apps.isNotEmpty()) Card(Modifier.fillMaxWidth(), padding = 12.dp) {
            for (a in apps) Entry(a.name, null, onClick = { ui.openApp(a) })
        }
        Card(Modifier.fillMaxWidth()) {
            Detail(s(Res.string.profile_id), remember(id) { id.hexToByteArray().toNpub() })
            if (p.access is Access.OnDevice) Entry(s(Res.string.profile_export), null, Icons.Key, onClick = { exporting = true })
        }
        if (apps.isEmpty()) Quiet(s(Res.string.remove), { removing = true }, Flush, danger = true) else Note(s(Res.string.profile_remove_blocked, p.name))
    }
    if (editing) EditProfile(p) { editing = false }
    if (exporting) PasswordDialog(s(Res.string.profile_export), s(Res.string.profile_export_body), { exporting = false }) { password ->
        ui.run { ui.slot.exportProfile(id, password)?.let { ui.copy(it, secret = true) } }
    }
    if (removing) Dialog(s(Res.string.profile_remove_title, p.name), { removing = false }, s(Res.string.remove), { removing = false; ui.run { ui.slot.removeProfile(id) } }, danger = true) { Lead(s(Res.string.profile_remove_body)) }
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
    val invitation = remember { signers.invite() }

    suspend fun finish(c: Connected) {
        busy = true
        try {
            val p = ui.slot.addProfile(c)
            val found = runCatching { ui.slot.adoptApps(p.id) }.getOrElse { if (it is CancellationException) throw it else 0 }
            if (forApp != null) ui.slot.assign(forApp, p.id)
            val name = p.name.ifBlank { org.jetbrains.compose.resources.getString(Res.string.unnamed) }
            if (found > 0) ui.say(Res.string.connect_done_apps, name, found) else ui.say(Res.string.connect_done, name)
            if (forApp != null && ui.slot.state.value.app(forApp) != null) ui.nav.back() else ui.nav.root(if (found > 0) Route.Home else Route.Profiles)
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
    LaunchedEffect(invitation) {
        try { finish(invitation.await()) } catch (e: CancellationException) { throw e } catch (_: Throwable) { }
    }
    Page(width = 600.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.connect_title)); Lead(s(Res.string.connect_body)) }
        if (present) Primary(s(if (device?.access is Access.Browser) Res.string.connect_device_web else Res.string.connect_device_android), { attempt { signers.connectDevice() } }, busy = busy)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                Text(s(Res.string.connect_scan), style = MaterialTheme.typography.titleMedium)
                QrImage(invitation.code, Modifier.size(248.dp), s(Res.string.connect_scan))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) { Note(s(Res.string.connect_waiting)); Quiet(s(Res.string.copy_link), { ui.copy(invitation.code, secret = true, said = Res.string.link_copied) }) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            fun go() = attempt { signers.connect(pasted, password.ifEmpty { null }) }
            Field(pasted, { pasted = it.trimStart(); error = null }, s(Res.string.connect_paste), hint = s(Res.string.connect_paste_hint), secret = true, last = true, onDone = ::go, error = error?.let { s(it) })
            if (signers.needsPassword(pasted)) Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::go)
            Secondary(s(Res.string.connect_action), ::go, enabled = pasted.trim().length > 5 && !busy)
        }
    }
}
