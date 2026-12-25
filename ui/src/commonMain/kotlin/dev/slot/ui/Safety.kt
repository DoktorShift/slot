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
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
fun RecoverySaver(state: SlotState, onLater: (() -> Unit)? = null, onSaved: () -> Unit) {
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
    Page(width = 600.dp, barTitle = s(Res.string.step_recovery_title), action = {
        Actions {
            Primary(s(Res.string.recovery_save), ::save, enabled = ready, busy = busy, icon = Icons.Save)
            onLater?.let { Quiet(s(Res.string.not_now), it) }
        }
    }) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.step_recovery_title)); Lead(s(Res.string.step_recovery_body)) }
    if (known == null) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Field(password, { password = it; suggested = false }, s(Res.string.recovery_password), hint = s(Res.string.recovery_password_hint), secret = !suggested, fill = ContentType.NewPassword)
            if (suggested) { Note(s(Res.string.recovery_suggest_note)); Quiet(s(Res.string.copy), { ui.copy(password, secret = true) }, Flush) }
            else Quiet(s(Res.string.recovery_suggest), { suggestPassword().let { password = it; repeat = it }; suggested = true }, Flush)
        }
        if (!suggested) Field(repeat, { repeat = it }, s(Res.string.recovery_repeat), secret = true, last = true, onDone = ::save, fill = ContentType.NewPassword, error = if (repeat.isNotEmpty() && repeat != password && repeat.length >= password.length) s(Res.string.recovery_mismatch) else null)
    }
    if (!why) Quiet(s(Res.string.recovery_why), { why = true }, Flush) else Lead(s(Res.string.recovery_why_body))
    }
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
    Page(width = 560.dp, barTitle = s(Res.string.restore_title), action = {
        Actions {
            if (file == null) Primary(s(Res.string.choose_file), { ui.run { file = ui.host.pick(Pick.Recovery).firstOrNull() } })
            else Primary(s(Res.string.restore_action), ::open, enabled = password.isNotEmpty(), busy = busy)
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.restore_title)); Lead(s(Res.string.restore_body)) }
        file?.let { f ->
            Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::open, error = error?.let { s(it) }, fill = ContentType.Password)
        }
    }
}

@Composable
fun SettingsScreen(state: SlotState) {
    val ui = LocalUi.current
    val set = state.settings
    var licenses by remember { mutableStateOf(false) }
    val feel = LocalHapticFeedback.current
    Page(title = s(Res.string.settings), back = false) {
        Group(title = s(Res.string.recovery)) {
            val r = state.recovery
            val at = r.savedAt
            val (text, tone) = when {
                r.secretsVersion == 0 || at == null -> s(Res.string.recovery_none) to if (r.secretsVersion == 0) Tone.Neutral else Tone.Warn
                r.current -> s(Res.string.recovery_current, formatDate(at, ui.host.locale())) to Tone.Good
                else -> s(Res.string.recovery_outdated) to Tone.Warn
            }
            if (r.secretsVersion > 0) Entry(s(Res.string.recovery_save), icon = Icons.Save, note = { Status(text, tone) }, onClick = { ui.nav.go(Route.SaveRecovery) }) else Cell { Status(text, tone) }
            Entry(s(Res.string.open_recovery), icon = Icons.File, onClick = ui::openRecovery)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s(Res.string.theme), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Options(listOf(Option(Theme.System, s(Res.string.theme_system)), Option(Theme.Light, s(Res.string.theme_light)), Option(Theme.Dark, s(Res.string.theme_dark))), set.theme, { t -> ui.run { ui.slot.setSettings(set.copy(theme = t)) } })
            Group {
                Entry(s(Res.string.reduce_motion), onClick = {
                    feel.performHapticFeedback(if (set.reduceMotion) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    ui.run { ui.slot.setSettings(set.copy(reduceMotion = !set.reduceMotion)) }
                }, trailing = { Switch(set.reduceMotion, null) })
            }
        }
        Group(title = s(Res.string.about)) {
            Cell { Text(s(Res.string.about_body, ui.host.version), style = MaterialTheme.typography.bodyMedium) }
            Cell { Fact(Icons.Seal, s(if (ui.slot.platform.vault.systemProtected) Res.string.vault_note else Res.string.vault_fallback), if (ui.slot.platform.vault.systemProtected) Tone.Neutral else Tone.Warn) }
            Entry(s(Res.string.licenses), onClick = { licenses = true })
        }
    }
    if (licenses) Dialog(s(Res.string.licenses), { licenses = false }) {
        val text by produceState("") { value = runCatching { Res.readBytes("files/licenses.txt").decodeToString() }.getOrDefault("") }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
