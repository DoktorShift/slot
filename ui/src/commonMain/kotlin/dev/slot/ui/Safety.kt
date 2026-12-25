package dev.slot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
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
import dev.slot.core.model.Access
import dev.slot.core.model.Recovery
import dev.slot.core.model.Safety
import dev.slot.core.model.SlotState
import dev.slot.core.model.Spot
import dev.slot.core.model.Theme
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.RecoveryProblem
import dev.slot.core.publish.Slot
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

private const val FILE = "My apps.${RecoveryFile.EXTENSION}"

/** The password this device knows, once it has been looked up. */
@Composable
private fun rememberPassword(): Pair<Boolean, String?> {
    val slot = LocalUi.current.slot
    return produceState<Pair<Boolean, String?>>(false to null) { value = true to runCatching { slot.recoveryPassword() }.getOrNull() }.value
}

/**
 * Makes the one file that brings everything back. The first time it comes with a password that slot thought up and people write down,
 * because one that has to be invented on the spot is either weak or forgotten. After that it takes a single click. [anew]: with a new password.
 */
@Composable
fun RecoverySaver(anew: Boolean = false, onSaved: () -> Unit) {
    val ui = LocalUi.current
    val (looked, known) = rememberPassword()
    val offered = remember { suggestPassword() }
    var own by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    val first = known == null || anew
    val simple = own && password.length >= RecoveryFile.MIN_PASSWORD && RecoveryFile.tooSimple(password)
    val ready = looked && when {
        !first -> true
        own -> password.length >= RecoveryFile.MIN_PASSWORD && password == repeat && !simple
        else -> last == offered.takeLast(4)
    }

    fun save() {
        if (busy || !ready) return
        busy = true
        refused = false
        ui.run {
            try {
                val word = if (!first) known!! else if (own) password else offered
                val bytes = withContext(Dispatchers.Default) { ui.slot.recoveryFile(word) }
                // Only a file that was really written counts as saved.
                val kept = ui.host.keep(FILE, bytes) ?: return@run
                if (kept.spot == Spot.Project) { refused = true; return@run }
                ui.slot.recoverySaved(word, kept.spot, kept.place)
                ui.say(Res.string.recovery_saved)
                onSaved()
            } finally {
                busy = false
            }
        }
    }
    val title = s(if (anew) Res.string.password_new else Res.string.step_recovery_title)
    Page(width = 640.dp, barTitle = title, action = { Actions { Primary(s(Res.string.recovery_save), ::save, enabled = ready, busy = busy, icon = Icons.Save) } }) {
        Opening(title, s(if (anew) Res.string.password_new_body else Res.string.step_recovery_body)) { Chest(open = !ready, if (LocalCompact.current) 116.dp else 168.dp) }
        if (refused) ProjectFolder()
        if (!looked) return@Page
        if (!first) Fact(Icons.Key, s(Res.string.recovery_same_password))
        else if (!own) {
            PasswordTag(offered, s(Res.string.recovery_yours), mark = true)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val wrong = last.length == 4 && !ready
                Text(s(Res.string.recovery_last), style = MaterialTheme.typography.titleMedium)
                LastFour(last, offered.takeLast(4), s(Res.string.recovery_last), { last = it }, ::save)
                Note(s(if (ready) Res.string.recovery_last_right else if (wrong) Res.string.recovery_last_wrong else Res.string.recovery_write), color = if (ready) LocalExtra.current.good else if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Quiet(s(Res.string.recovery_own), { own = true }, Flush)
        } else {
            Field(password, { password = it }, s(Res.string.recovery_password), hint = s(Res.string.recovery_password_hint), secret = true, fill = ContentType.NewPassword, error = if (simple) s(Res.string.recovery_simple) else null)
            Field(repeat, { repeat = it }, s(Res.string.recovery_repeat), secret = true, last = true, onDone = ::save, fill = ContentType.NewPassword, error = mismatch(password, repeat))
            Quiet(s(Res.string.recovery_offered), { own = false }, Flush)
        }
    }
}

@Composable
private fun mismatch(password: String, repeat: String) = if (repeat.isNotEmpty() && repeat != password && repeat.length >= password.length) s(Res.string.recovery_mismatch) else null

@Composable
private fun ProjectFolder() = Banner(Tone.Warn, s(Res.string.project_title), s(Res.string.project_body))

/** The second half of being safe: a copy that is still there when this device isn't. The two places are the buttons. */
@Composable
fun CopySaver(state: SlotState, onLater: (() -> Unit)? = null, onDone: () -> Unit) {
    val ui = LocalUi.current
    val (looked, known) = rememberPassword()
    var busy by remember { mutableStateOf(false) }
    var still by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<Spot?>(null) }
    // A browser puts every file into the same folder, so there the person moves it.
    val moves = ui.slot.platform.name == "web"
    val cloud by produceState<String?>(null) { value = ui.host.near(Spot.Cloud) }
    val stick by produceState<String?>(null, chosen) { value = ui.host.near(Spot.Stick) }
    fun mine() { ui.run { ui.slot.recoveryCopied(); ui.say(Res.string.copy_done); onDone() } }
    fun save(to: Spot) {
        chosen = to
        if (moves) return
        val word = known ?: return ui.nav.go(Route.SaveRecovery())
        if (busy) return
        busy = true
        still = false; refused = false
        ui.run {
            try {
                val bytes = withContext(Dispatchers.Default) { ui.slot.recoveryFile(word) }
                val kept = ui.host.keep(FILE, bytes, to) ?: return@run
                when {
                    kept.spot == Spot.Project -> refused = true
                    // From now on slot looks after the copy that outlives this device.
                    kept.spot.outside -> { ui.slot.recoverySaved(word, kept.spot, kept.place); ui.say(Res.string.copy_done); onDone() }
                    kept.spot == Spot.Unknown -> { ui.slot.recoveryCopied(); ui.say(Res.string.copy_done); onDone() }
                    else -> still = true
                }
            } finally {
                busy = false
                chosen = null
            }
        }
    }
    Page(width = 640.dp, barTitle = s(Res.string.copy_title), action = {
        Actions {
            if (moves) Primary(s(Res.string.copy_moved), ::mine, enabled = chosen != null) else Secondary(s(Res.string.copy_mine), ::mine)
            onLater?.let { Quiet(s(Res.string.copy_later), it) }
        }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.copy_title), large = !LocalCompact.current); Lead(s(if (moves) Res.string.copy_body_web else if (state.recovery.spot == Spot.Loose) Res.string.copy_body_loose else Res.string.copy_body)) }
        if (refused) ProjectFolder()
        if (still) Banner(Tone.Warn, s(Res.string.copy_still), s(Res.string.copy_still_body))
        val c = MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(if (LocalCompact.current) 10.dp else 16.dp)) {
            Place(Res.drawable.safe_cloud, s(Res.string.copy_cloud), cloud ?: s(Res.string.copy_cloud_note), c.primaryContainer, chosen == Spot.Cloud, Modifier.weight(1f).fillMaxHeight(), looked) { save(Spot.Cloud) }
            Place(Res.drawable.safe_stick, s(Res.string.copy_stick), stick ?: s(Res.string.copy_stick_note), c.tertiaryContainer, chosen == Spot.Stick, Modifier.weight(1f).fillMaxHeight(), looked) { save(Spot.Stick) }
        }
        if (moves && chosen != null) Text(s(if (chosen == Spot.Cloud) Res.string.copy_move_cloud else Res.string.copy_move_stick, FILE), style = MaterialTheme.typography.titleMedium)
        Note(s(Res.string.copy_never))
    }
}

/** Everything about being prepared, on one page: how things stand, the three things that count, and the questions people really have. */
@Composable
fun SafetyScreen(state: SlotState) {
    val ui = LocalUi.current
    val r = state.recovery
    val host = LocalHost.current
    val (_, known) = rememberPassword()
    var showing by remember { mutableStateOf(false) }
    fun date(at: Long) = formatDate(at, host.locale())
    val saved = r.savedAt != null && r.current
    val copied = saved && r.safety == Safety.Safe
    val save = { ui.nav.go(Route.SaveRecovery()) }
    val copy = { ui.nav.go(Route.CopyRecovery) }
    val trial = { ui.nav.go(Route.TryRecovery) }
    Page(width = 740.dp, barTitle = s(Res.string.safety)) {
        when (r.safety) {
            Safety.Nothing -> Watch(s(Res.string.safety_none), s(Res.string.safety_nothing), asleep = true) { Bright(s(Res.string.open_recovery), ui::openRecovery) }
            Safety.Unsaved -> Watch(s(Res.string.watch_unsaved), s(Res.string.recovery_nudge_body), asleep = false) { Bright(s(Res.string.recovery_save), save) }
            Safety.Outdated -> Watch(s(Res.string.watch_outdated), s(Res.string.watch_outdated_body), asleep = false) { Bright(s(Res.string.recovery_save), save) }
            Safety.OnlyHere -> Watch(s(Res.string.watch_here), s(Res.string.copy_nudge_body), asleep = false) { Bright(s(Res.string.copy_nudge_action), copy) }
            Safety.Safe -> Watch(s(Res.string.safety_good), s(if (r.triedAt == null) Res.string.watch_safe_untried else Res.string.watch_safe), asleep = true) { if (r.triedAt == null) Bright(s(Res.string.safety_try), trial) }
        }
        if (r.safety != Safety.Nothing) {
            OnTheRope(listOf(
                Belonging(s(Res.string.recovery), if (saved) date(r.savedAt!!) else s(if (r.savedAt == null) Res.string.recovery_none else Res.string.recovery_outdated), saved, save) { HungChest(it) },
                Belonging(s(Res.string.safety_copy), s(if (!copied) Res.string.safety_copy_no else if (r.spot == Spot.Cloud) Res.string.spot_cloud else if (r.spot == Spot.Stick) Res.string.spot_stick else Res.string.safety_copy_yes), copied, if (saved) copy else save) {
                    Keepsake(if (copied && r.spot == Spot.Stick) Res.drawable.safe_stick else Res.drawable.safe_cloud, 80.dp, it)
                },
                Belonging(s(Res.string.safety_tested), r.triedAt?.let(::date) ?: s(Res.string.safety_untried), r.triedAt != null, if (saved) trial else save) { Keepsake(Res.drawable.safe_key, 94.dp, it) },
            ))
            if (known != null || saved && r.place != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (saved && r.place != null) Note(s(Res.string.safety_renews))
                if (known != null) Quiet(s(Res.string.safety_password), { showing = true }, Flush)
            }
        }
        Column(Modifier.padding(top = 4.dp)) {
            Line()
            Question(s(Res.string.ask_broken), s(Res.string.safety_lost))
            Question(s(Res.string.ask_gone), s(Res.string.safety_gone))
            Question(s(Res.string.ask_who), s(Res.string.safety_nobody) + " " + s(Res.string.safety_ai))
            if (r.safety != Safety.Nothing) Question(s(Res.string.ask_forgot), s(Res.string.ask_forgot_answer))
            state.profiles.filter { it.access !is Access.OnDevice }.map { it.name.ifBlank { s(Res.string.unnamed) } }.takeIf { it.isNotEmpty() }?.joinToString(", ")?.let { Question(s(Res.string.ask_signer, it), s(Res.string.safety_signer, it)) }
            if (ui.slot.platform.name == "web") Question(s(Res.string.ask_web), s(Res.string.safety_web))
        }
        if (r.safety != Safety.Nothing) Quiet(s(Res.string.open_recovery), ui::openRecovery, Flush)
    }
    if (showing && known != null) Dialog(s(Res.string.safety_password), { showing = false }) {
        PasswordTag(known, s(Res.string.recovery_yours), mark = false, inWindow = true)
        Note(s(Res.string.safety_password_body))
        Quiet(s(Res.string.password_new), { showing = false; ui.nav.go(Route.SaveRecovery(anew = true)) }, Flush)
    }
}

/** Where a person stands, in a few words. */
@Composable
fun safetyText(r: Recovery): Pair<String, Tone> = when (r.safety) {
    Safety.Nothing -> s(Res.string.safety_none) to Tone.Neutral
    Safety.Unsaved -> s(Res.string.recovery_none) to Tone.Warn
    Safety.Outdated -> s(Res.string.recovery_outdated) to Tone.Warn
    Safety.OnlyHere -> s(Res.string.safety_only) to Tone.Warn
    Safety.Safe -> s(Res.string.safety_good) to Tone.Good
}

/** One reminder at a time, the most important first, and only when there is something to lose. */
@Composable
fun SafetyReminder(state: SlotState) {
    val ui = LocalUi.current
    val r = state.recovery
    if (ui.renewing(r) || state.apps.none { it.isPublished }) return
    val now = ui.slot.platform.now()
    @Composable fun later(days: Int) = Dim(s(Res.string.copy_later)) { ui.run { ui.slot.quietRecovery(days) } }
    when {
        r.safety == Safety.Unsaved || r.safety == Safety.Outdated -> Watch(s(if (r.savedAt == null) Res.string.watch_unsaved else Res.string.watch_outdated), s(if (r.savedAt == null) Res.string.recovery_nudge_body else Res.string.watch_outdated_body), asleep = false) { Bright(s(Res.string.recovery_save)) { ui.nav.go(Route.SaveRecovery()) } }
        now < r.quietUntil -> {}
        r.safety == Safety.OnlyHere -> Watch(s(Res.string.watch_here), s(Res.string.copy_nudge_body), asleep = false) { Bright(s(Res.string.copy_nudge_action)) { ui.nav.go(Route.CopyRecovery) }; later(7) }
        r.tryDue(now) -> Watch(s(Res.string.try_nudge_title), s(Res.string.try_nudge_body), asleep = false) { Bright(s(Res.string.safety_try)) { ui.nav.go(Route.TryRecovery) }; later(14) }
    }
}

/** A fire drill: the file is opened as on a new device, while everything is still here to put right what is missing. */
@Composable
fun TryScreen() {
    val ui = LocalUi.current
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<StringResource?>(null) }
    var busy by remember { mutableStateOf(false) }
    var trial by remember { mutableStateOf<Slot.Trial?>(null) }
    fun open() {
        val f = file ?: return
        if (busy || password.isEmpty()) return
        busy = true
        error = null
        ui.run {
            try { trial = withContext(Dispatchers.Default) { ui.slot.tryRecovery(f.readAll(), password) } }
            catch (e: RecoveryProblem) { error = problemText(e) }
            finally { busy = false }
        }
    }
    val t = trial
    val lacks = t?.missing.orEmpty()
    Page(width = 560.dp, barTitle = s(Res.string.safety_try), action = {
        Actions(centered = true) {
            when {
                lacks.isNotEmpty() -> Primary(s(Res.string.recovery_save), { ui.nav.swap(Route.SaveRecovery()) }, icon = Icons.Save)
                t != null -> Primary(s(Res.string.done), { ui.nav.back() })
                file == null -> { Primary(s(Res.string.choose_file), { ui.run { file = ui.host.pick(Pick.Recovery).firstOrNull() } }); Quiet(s(Res.string.try_no_file), { ui.nav.swap(Route.SaveRecovery()) }) }
                else -> { Primary(s(Res.string.try_action), ::open, enabled = password.isNotEmpty(), busy = busy); Quiet(s(Res.string.try_no_password), { ui.nav.swap(Route.SaveRecovery(anew = true)) }) }
            }
        }
    }) {
        // Only apps whose key slot has. One that was sealed elsewhere doesn't come back with this file, so it mustn't look that way.
        val apps = ui.slot.state.value.apps.filter { it.sealId != null && !it.removed }
        Treasure(apps, lacks.toSet(), open = t != null)
        val (title, text) = when {
            t == null -> s(Res.string.safety_try) to s(Res.string.try_body)
            lacks.isNotEmpty() -> s(Res.string.try_old_title) to s(Res.string.try_old_body, lacks.joinToString(", "))
            else -> s(Res.string.try_good_title) to s(Res.string.try_good_body)
        }
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            Title(title, large = !LocalCompact.current, align = TextAlign.Center)
            Lead(text, Modifier.widthIn(max = 420.dp), align = TextAlign.Center)
            t?.profiles?.takeIf { it.isNotEmpty() }?.let { Note(s(Res.string.try_profiles, it.joinToString(", ")), align = TextAlign.Center) }
        }
        if (t == null) file?.let { f ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(f.name, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, textAlign = TextAlign.Center)
                Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::open, error = error?.let { s(it) })
            }
        }
    }
}

private fun problemText(e: RecoveryProblem) = when (e.kind) {
    RecoveryProblem.Kind.NotARecoveryFile -> Res.string.restore_not_file
    RecoveryProblem.Kind.NewerVersion -> Res.string.restore_newer
    RecoveryProblem.Kind.WrongPassword -> Res.string.wrong_password
}

/**
 * Before a key leaves slot. Most people who look for this want to be safe, and the recovery file already does that. Those who need the
 * key for another tool go on from here, once they have read what it can do in the wrong hands.
 */
@Composable
fun KeyLeaves(title: String, body: String, onClose: () -> Unit, onGo: () -> Unit) {
    val ui = LocalUi.current
    Dialog(title, onClose, s(Res.string.key_leaves_go), onGo, danger = true, safe = s(Res.string.key_leaves_file), onSafe = { onClose(); ui.nav.go(Route.Safety) }, peek = true) {
        Lead(body)
        Text(s(Res.string.key_leaves_who) + " " + s(Res.string.safety_ai), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Asks for a new password twice. */
@Composable
fun PasswordDialog(title: String, body: String, onClose: () -> Unit, onPassword: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val simple = password.length >= RecoveryFile.MIN_PASSWORD && RecoveryFile.tooSimple(password)
    val ready = password.length >= RecoveryFile.MIN_PASSWORD && password == repeat && !simple
    fun go() { if (ready) { onPassword(password); onClose() } }
    Dialog(title, onClose, s(Res.string.continue_), ::go, enabled = ready) {
        Lead(body)
        Field(password, { password = it }, s(Res.string.recovery_password), hint = s(Res.string.recovery_password_hint), secret = true, error = if (simple) s(Res.string.recovery_simple) else null)
        Field(repeat, { repeat = it }, s(Res.string.recovery_repeat), secret = true, last = true, onDone = ::go, error = mismatch(password, repeat))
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
                val (content, word) = withContext(Dispatchers.Default) { RecoveryFile.open(f.readAll(), password) }
                ui.slot.restore(content, word)
                ui.say(Res.string.restore_done, content.state.apps.size)
                // Back to the file that asked for the missing seal, or home.
                if (ui.nav.canGoBack) ui.nav.back()
                (ui.nav.current as? Route.Check)?.let { ui.nav.swap(Route.Check(it.file)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecoveryProblem) {
                error = problemText(e)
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
        Group {
            val (text, tone) = safetyText(state.recovery)
            Entry(s(Res.string.safety), icon = Icons.Seal, note = { Status(text, tone) }, onClick = { ui.nav.go(Route.Safety) })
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
