package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vitorpamplona.crypto.random.RandomInstance
import dev.slot.core.io.readAll
import dev.slot.core.model.SlotState
import dev.slot.core.model.Theme
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.RecoveryProblem
import dev.slot.ui.res.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

/** Five groups of four, without letters that look alike: about 98 bits. */
fun suggestPassword(): String {
    val letters = "abcdefghjkmnpqrstuvwxyz23456789"
    val out = StringBuilder()
    while (out.length < 20) {
        val b = RandomInstance.bytes(1)[0].toInt() and 0xff
        if (b < 256 / letters.length * letters.length) out.append(letters[b % letters.length])
    }
    return out.chunked(4).joinToString("-")
}

/** Makes the one file that brings everything back. After the first time it takes a single click. */
@Composable
fun ColumnScope.RecoverySaver(state: SlotState, onLater: (() -> Unit)? = null, onSaved: () -> Unit) {
    val ui = LocalUi.current
    val known by produceState<String?>(null) { value = ui.slot.recoveryPassword() }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var suggested by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val ready = known != null || password.length >= RecoveryFile.MIN_PASSWORD && password == repeat

    fun save() {
        if (busy || !ready) return
        busy = true
        ui.run {
            try {
                val word = known ?: password
                val bytes = withContext(Dispatchers.Default) { ui.slot.recoveryFile(word) }
                // Only a file that was really written counts as saved.
                if (ui.host.save("My apps.${RecoveryFile.EXTENSION}", bytes)) {
                    ui.slot.recoverySaved(word)
                    ui.say(Res.string.recovery_saved)
                    onSaved()
                }
            } finally {
                busy = false
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.step_recovery_title)); Lead(s(Res.string.step_recovery_body)) }
    if (known == null) {
        Field(password, { password = it; suggested = false }, s(Res.string.recovery_password), hint = s(Res.string.recovery_password_hint), secret = !suggested)
        if (suggested) Note(s(Res.string.recovery_suggest_note))
        else Field(repeat, { repeat = it }, s(Res.string.recovery_repeat), secret = true, last = true, onDone = ::save, error = if (repeat.isNotEmpty() && repeat != password && repeat.length >= password.length) s(Res.string.recovery_mismatch) else null)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Primary(s(Res.string.recovery_save), ::save, enabled = ready, busy = busy, icon = Icons.Save)
        if (known == null && !suggested) Quiet(s(Res.string.recovery_suggest), { suggestPassword().let { password = it; repeat = it }; suggested = true })
        if (suggested) Quiet(s(Res.string.copy), { ui.copy(password, secret = true) })
        onLater?.let { Quiet(s(Res.string.not_now), it) }
    }
    if (!why) Quiet(s(Res.string.recovery_why), { why = true }, Flush) else Lead(s(Res.string.recovery_why_body))
}

/** Asks for a new password twice. */
@Composable
fun PasswordDialog(title: String, body: String, onClose: () -> Unit, onPassword: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val ready = password.length >= RecoveryFile.MIN_PASSWORD && password == repeat
    fun go() { if (ready) { onPassword(password); onClose() } }
    Dialog(title, onClose, s(Res.string.continue_), ::go, enabled = ready) {
        Lead(body)
        Field(password, { password = it }, s(Res.string.recovery_password), hint = s(Res.string.recovery_password_hint), secret = true)
        Field(repeat, { repeat = it }, s(Res.string.recovery_repeat), secret = true, last = true, onDone = ::go, error = if (repeat.isNotEmpty() && repeat != password && repeat.length >= password.length) s(Res.string.recovery_mismatch) else null)
    }
}

@Composable
fun RestoreScreen(given: PickedFile?) {
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf(given) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<StringResource?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun open() {
        val f = file ?: return
        if (busy || password.isEmpty()) return
        busy = true
        error = null
        scope.launch {
            try {
                val content = withContext(Dispatchers.Default) { RecoveryFile.read(f.readAll(), password) }
                ui.slot.restore(content, password)
                ui.say(Res.string.restore_done, content.state.apps.size)
                // Back to the file that asked for the missing seal, or home.
                if (ui.nav.canGoBack) ui.nav.back()
                (ui.nav.current as? Route.Check)?.let { ui.nav.swap(Route.Check(it.file)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecoveryProblem) {
                error = when (e.kind) {
                    RecoveryProblem.Kind.NotARecoveryFile -> Res.string.restore_not_file
                    RecoveryProblem.Kind.NewerVersion -> Res.string.restore_newer
                    RecoveryProblem.Kind.WrongPassword -> Res.string.wrong_password
                }
            } catch (_: Throwable) {
                error = Res.string.restore_not_file
            } finally {
                busy = false
            }
        }
    }
    Page(width = 560.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.restore_title)); Lead(s(Res.string.restore_body)) }
        val f = file
        if (f == null) Primary(s(Res.string.choose_file), { ui.run { file = ui.host.pick(Pick.Recovery).firstOrNull() } })
        else {
            Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::open, error = error?.let { s(it) })
            Primary(s(Res.string.restore_action), ::open, enabled = password.isNotEmpty(), busy = busy)
        }
    }
}

@Composable
fun SettingsScreen(state: SlotState) {
    val ui = LocalUi.current
    val set = state.settings
    var licenses by remember { mutableStateOf(false) }
    Page(title = s(Res.string.settings), back = false) {
        Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.recovery), Modifier.padding(bottom = 4.dp))
            val r = state.recovery
            val at = r.savedAt
            when {
                r.secretsVersion == 0 -> Fact(Icons.Info, s(Res.string.recovery_none))
                at == null -> Fact(Icons.Alert, s(Res.string.recovery_none), Tone.Warn)
                r.current -> Fact(Icons.Check, s(Res.string.recovery_current, formatDate(at, ui.host.locale())), Tone.Good)
                else -> Fact(Icons.Alert, s(Res.string.recovery_outdated), Tone.Warn)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (r.secretsVersion > 0) Secondary(s(Res.string.recovery_save), { ui.nav.go(Route.SaveRecovery) }, icon = Icons.Save)
                Quiet(s(Res.string.open_recovery), ui::openRecovery)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.theme), Modifier.padding(bottom = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((t, text) in listOf(Theme.System to Res.string.theme_system, Theme.Light to Res.string.theme_light, Theme.Dark to Res.string.theme_dark)) {
                    androidx.compose.material3.FilterChip(set.theme == t, { ui.run { ui.slot.setSettings(set.copy(theme = t)) } }, { Text(s(text), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelLarge) }, shape = MaterialTheme.shapes.small)
                }
            }
            Entry(s(Res.string.reduce_motion), onClick = { ui.run { ui.slot.setSettings(set.copy(reduceMotion = !set.reduceMotion)) } }, trailing = { Switch(set.reduceMotion, null) })
        }
        Card(Modifier.fillMaxWidth()) {
            Heading(s(Res.string.about), Modifier.padding(bottom = 4.dp))
            Text(s(Res.string.about_body, ui.host.version), style = MaterialTheme.typography.bodyMedium)
            Fact(Icons.Seal, s(if (ui.slot.platform.vault.systemProtected) Res.string.vault_note else Res.string.vault_fallback), if (ui.slot.platform.vault.systemProtected) Tone.Neutral else Tone.Warn)
            Quiet(s(Res.string.licenses), { licenses = !licenses }, Flush)
            if (licenses) {
                val text by produceState("") { value = runCatching { Res.readBytes("files/licenses.txt").decodeToString() }.getOrDefault("") }
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
