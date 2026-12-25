package dev.slot.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.apk.AppFacts
import dev.slot.core.apk.FileKind
import dev.slot.core.apk.FileProblem
import dev.slot.core.apk.Kit
import dev.slot.core.apk.SealHint
import dev.slot.core.io.readAll
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.SealFailed
import dev.slot.core.platform.SealSecret
import dev.slot.core.publish.Intake
import dev.slot.core.publish.SealPlan
import dev.slot.ui.res.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

@Composable
fun CheckScreen(file: PickedFile) {
    val ui = LocalUi.current
    val intake by produceState<Intake?>(null, file) {
        value = try {
            withContext(Dispatchers.Default) { ui.slot.inspect(file) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Intake.Unusable(file.name, FileProblem.Damaged)
        }
    }
    when (val i = intake) {
        null -> Page(centered = true) { Loading(s(Res.string.reading)) }
        is Intake.Unusable -> Unusable(i)
        is Intake.Ready -> Recognised(i)
    }
}

private class Explanation(val title: StringResource, val body: StringResource, val prompt: StringResource? = null)

private fun explain(p: FileProblem) = when (p) {
    FileProblem.NotAnApp -> Explanation(Res.string.problem_not_app, Res.string.problem_not_app_body)
    FileProblem.Damaged -> Explanation(Res.string.problem_damaged, Res.string.problem_damaged_body)
    FileProblem.IphoneApp -> Explanation(Res.string.problem_iphone, Res.string.problem_iphone_body)
    FileProblem.SourceCode -> Explanation(Res.string.problem_source, Res.string.problem_source_body)
    FileProblem.AppSet -> Explanation(Res.string.problem_set, Res.string.problem_set_body, Res.string.problem_whole_prompt)
    FileProblem.SplitPart -> Explanation(Res.string.problem_split, Res.string.problem_split_body, Res.string.problem_whole_prompt)
    FileProblem.NoArm64 -> Explanation(Res.string.problem_arm, Res.string.problem_arm_body, Res.string.problem_arm_prompt)
    FileProblem.NeedsComputer -> Explanation(Res.string.problem_computer, Res.string.problem_computer_body, Res.string.problem_computer_prompt)
    FileProblem.TooLarge -> Explanation(Res.string.problem_large, Res.string.problem_large_body)
    FileProblem.NoPackage -> Explanation(Res.string.problem_package, Res.string.problem_package_body)
}

@Composable
private fun Unusable(i: Intake.Unusable) {
    val ui = LocalUi.current
    val e = explain(i.problem)
    Page(centered = true, width = 600.dp, action = {
        // Source code is no mistake but the most common beginning, so the way on comes first.
        val make: @Composable (Boolean) -> Unit = { first -> val go = { ui.nav.go(Route.Pack()) }; if (first) Primary(s(Res.string.pack_fix), go) else Quiet(s(Res.string.pack_fix), go) }
        if (i.problem == FileProblem.SourceCode) Actions { make(true); Secondary(s(Res.string.choose_file), ui::addFile) } else Actions { Primary(s(Res.string.choose_file), ui::addFile); if (e.prompt == null) make(false) }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(i.fileName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Title(s(e.title))
            Lead(s(e.body))
        }
        e.prompt?.let { Prompt(s(it)) }
    }
}

/** Words the person can hand to the tool that built the app. */
@Composable
fun Prompt(text: String) {
    val ui = LocalUi.current
    Card(Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        Actions(Modifier.padding(top = 14.dp)) { Secondary(s(Res.string.copy_prompt), { ui.copy(text) }, icon = Icons.Copy) }
    }
}

private val androidNames = mapOf(26 to "8", 27 to "8.1", 28 to "9", 29 to "10", 30 to "11", 31 to "12", 32 to "12", 33 to "13", 34 to "14", 35 to "15", 36 to "16", 37 to "17")
fun androidName(sdk: Int) = androidNames[sdk] ?: if (sdk < 26) (if (sdk >= 24) "7" else if (sdk == 23) "6" else "5") else "$sdk"

private val sensitive = listOf(
    "CAMERA" to Res.string.perm_camera, "RECORD_AUDIO" to Res.string.perm_microphone, "LOCATION" to Res.string.perm_location, "CONTACTS" to Res.string.perm_contacts,
    "CALENDAR" to Res.string.perm_calendar, "SMS" to Res.string.perm_sms, "PHONE" to Res.string.perm_phone, "CALL" to Res.string.perm_phone, "READ_MEDIA" to Res.string.perm_photos, "EXTERNAL_STORAGE" to Res.string.perm_photos,
    "BLUETOOTH_CONNECT" to Res.string.perm_bluetooth, "BLUETOOTH_SCAN" to Res.string.perm_bluetooth, "NEARBY_WIFI" to Res.string.perm_bluetooth, "POST_NOTIFICATIONS" to Res.string.perm_notifications, "BODY_SENSORS" to Res.string.perm_health, "health." to Res.string.perm_health,
)

@Composable
fun permissionText(permissions: List<String>): String? {
    // Only what Android itself asks people about; the rest is technical and granted silently.
    val named = permissions.filter { it.startsWith("android.permission.") }.filterNot { it.endsWith("FOREGROUND_SERVICE_LOCATION") || it.endsWith("FOREGROUND_SERVICE_CAMERA") || it.endsWith("FOREGROUND_SERVICE_PHONE_CALL") }
    val words = sensitive.filter { (k, _) -> named.any { k in it } }.map { it.second }.distinct()
    return if (words.isEmpty()) null else words.map { s(it) }.joinToString(", ")
}

@Composable
private fun FileIcon(facts: AppFacts, kit: Kit?, size: Dp) {
    val brought by produceState<ImageBitmap?>(null, kit) { value = kit?.icon()?.let { withContext(Dispatchers.Default) { runCatching { decodePicture(it) }.getOrNull() } } }
    val image = brought ?: remember(facts) { facts.icon?.let { runCatching { Pictures.drawIcon(it) }.getOrNull() } }
    if (image != null) Image(image, null, Modifier.size(size).clip(RoundedCornerShape(size * 0.235f)), contentScale = ContentScale.Crop)
    else AppIcon(null, facts.name, facts.packageId, size)
}

@Composable
private fun Recognised(i: Intake.Ready) {
    val ui = LocalUi.current
    val f = i.facts
    val sealer = ui.slot.platform.sealer
    var progress by remember { mutableStateOf<Float?>(null) }
    var used by remember { mutableStateOf<Boolean?>(null) }
    var opening by remember { mutableStateOf(false) }

    // Someone who leaves here, or closes slot, finds the file again on the first page.
    val useful = i.plan != SealPlan.Taken && i.needsBuild == null && (sealer != null || i.plan == SealPlan.Keep)
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(i) { delay(2_500); if (useful && !settled && progress == null) ui.slot.keep { ui.slot.hold(i) } }
    DisposableEffect(i) { onDispose { if (useful && !settled) ui.slot.keep { ui.slot.hold(i) } } }

    fun go(key: SealSecret? = null) {
        if (progress != null) return
        progress = 0f
        ui.run {
            try {
                val app = withContext(Dispatchers.Default) { ui.slot.accept(i, key) { p -> progress = p } }
                settled = true
                ui.nav.swap(Route.Setup(app.id))
            } finally {
                progress = null
            }
        }
    }

    val drop = if (useful && progress == null) listOf(Item(s(Res.string.discard), Icons.Trash, danger = true) { settled = true; ui.slot.keep { ui.slot.drop(f.packageId) }; ui.nav.root(Route.Home) }) else emptyList()
    Page(width = 640.dp, barTitle = f.name, actions = { More(drop) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            FileIcon(f, i.kit, 84.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Title(f.name)
                Text(s(Res.string.version_label, f.versionName.ifBlank { f.versionCode.toString() }), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column {
            when {
                !i.storeChecked -> Fact(Icons.CloudOff, s(Res.string.fact_offline), Tone.Warn)
                i.plan == SealPlan.Taken -> {}
                i.listed != null && i.existing?.isPublished != true && i.listed!!.unclaimed(ui.slot.platform.now()) -> Fact(Icons.Info, s(Res.string.fact_unclaimed))
                i.listed != null || i.existing?.isPublished == true -> Fact(Icons.Check, s(Res.string.fact_listed), Tone.Good)
                else -> Fact(Icons.Check, s(Res.string.fact_new), Tone.Good)
            }
            Fact(Icons.Phone, s(Res.string.works_on, androidName(maxOf(f.minSdk, ui.slot.config.minSdk))))
            val asks = permissionText(f.permissions)
            Fact(Icons.Seal, if (asks == null) s(Res.string.fact_no_permissions) else s(Res.string.fact_permissions, asks))
            i.kit?.takeIf { it.hasPage }?.let { Packed(it) }
            if (f.debuggable) Fact(Icons.Info, s(Res.string.fact_debug), Tone.Warn)
        }

        // What slot can't do here is said before anything is asked.
        val needsSealing = i.plan == SealPlan.Create || i.plan == SealPlan.Ask || i.plan == SealPlan.Reapply || i.plan == SealPlan.KeyNeeded || f.kind == FileKind.Bundle
        when {
            i.plan == SealPlan.Taken -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.taken_title)); Lead(s(Res.string.taken_body, f.packageId)) }
                Prompt(s(Res.string.taken_prompt, f.packageId))
                Quiet(s(Res.string.connect_profile), { ui.nav.go(Route.Connect()) })
            }
            sealer == null && needsSealing -> Banner(Tone.Neutral, s(Res.string.seal_web_title), s(Res.string.seal_web_body))
            f.kind == FileKind.Bundle && sealer?.canConvertBundles == false -> Banner(Tone.Neutral, s(Res.string.seal_android_aab_title), s(Res.string.seal_android_aab_body))
            progress != null -> Sealing(progress ?: 0f)
            i.needsBuild != null -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.build_title)); Lead(s(Res.string.build_body)) }
                Prompt(s(Res.string.build_prompt, i.needsBuild.toString()))
                Actions { Primary(s(Res.string.choose_file), ui::addFile) }
            }
            i.plan == SealPlan.Keep -> Offer(s(Res.string.seal_keep_title), s(Res.string.seal_keep_body), s(Res.string.continue_)) { go() }
            i.plan == SealPlan.Reapply -> Offer(s(Res.string.seal_keep_title), s(Res.string.seal_reapply_body), s(Res.string.continue_)) { go() }
            i.plan == SealPlan.Create -> Offer(s(Res.string.seal_create_title), s(Res.string.seal_create_body), s(Res.string.seal_create_action)) { go() }
            i.plan == SealPlan.Ask -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.seal_ask_title)); Lead(s(Res.string.seal_ask_body)) }
                Group {
                    Choice(used == false, s(Res.string.seal_ask_no), s(Res.string.seal_ask_no_note)) { used = false }
                    Choice(used == true, s(Res.string.seal_ask_yes), s(Res.string.seal_ask_yes_note)) { used = true }
                }
                Actions { Primary(if (used == true) s(Res.string.open_key) else s(Res.string.seal_create_action), { if (used == true) opening = true else go() }, enabled = used != null) }
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(s(Res.string.seal_needed_title)); Lead(s(Res.string.seal_needed_body)) }
                Actions {
                    Primary(s(Res.string.open_recovery), ui::openRecovery)
                    Secondary(s(Res.string.open_key), { opening = true }, icon = Icons.Key)
                }
            }
        }
    }
    if (opening) KeyFileDialog({ opening = false }) { opening = false; go(it) }
}

@Composable
private fun Offer(title: String, body: String, action: String, go: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Heading(title); Lead(body) }
    Actions { Primary(action, go) }
}

@Composable
private fun Sealing(p: Float) = Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(14.dp)) {
    Text(s(Res.string.sealing), style = MaterialTheme.typography.titleMedium)
    LinearWavyProgressIndicator({ p.coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
}

/** One answer among several, as a row in a [Group]. */
@Composable
fun Choice(on: Boolean, title: String, note: String?, picture: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val feel = LocalHapticFeedback.current
    val c = MaterialTheme.colorScheme
    val color by animateColorAsState(if (on) c.primaryContainer else LocalExtra.current.sheet)
    Surface({ if (!on) feel.performHapticFeedback(HapticFeedbackType.SegmentTick); onClick() }, Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics { selected = on; role = Role.RadioButton }, color = color, contentColor = if (on) c.onPrimaryContainer else c.onSurface, shape = RoundedCornerShape(5.dp)) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 13.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            picture?.invoke()
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant) }
            }
            RadioButton(on, null)
        }
    }
}

/** Opens a key file: choose, type the password, and pick a key only when there are several. */
@Composable
private fun KeyFileDialog(onClose: () -> Unit, onKey: (SealSecret) -> Unit) {
    val ui = LocalUi.current
    val sealer = ui.slot.platform.sealer ?: return
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<PickedFile?>(null) }
    var password by remember { mutableStateOf("") }
    var aliases by remember { mutableStateOf(emptyList<String>()) }
    var alias by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<StringResource?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ui.host.pick(Pick.Key).firstOrNull()?.let { file = it } ?: onClose() }
    val chosen = file ?: return

    fun open() {
        busy = true
        error = null
        scope.launch {
            try {
                val secret = withContext(Dispatchers.Default) {
                    val bytes = chosen.readAll()
                    val names = sealer.aliases(bytes, password)
                    if (names.size > 1 && alias == null) { aliases = names; null } else sealer.import(bytes, password, alias)
                }
                if (secret != null) onKey(secret)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SealFailed) {
                error = explain(e)
            } catch (_: Throwable) {
                error = Res.string.wrong_key_file
            } finally {
                busy = false
            }
        }
    }
    Dialog(s(Res.string.key_title), onClose, s(Res.string.continue_), ::open, enabled = password.isNotEmpty() && (aliases.isEmpty() || alias != null), busy = busy) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Key, null, Modifier.size(20.dp))
            Text(chosen.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
        Note(s(Res.string.key_body))
        Field(password, { password = it; error = null }, s(Res.string.key_password), secret = true, last = true, onDone = ::open, error = error?.let { s(it) })
        if (aliases.isNotEmpty()) {
            Text(s(Res.string.key_alias), style = MaterialTheme.typography.titleSmall)
            Group { for (a in aliases) Choice(alias == a, a, null) { alias = a } }
        }
    }
}

@Composable
fun hintText(h: SealHint) = s(
    when (h) {
        SealHint.GoogleSignIn -> Res.string.hint_google_sign_in
        SealHint.GoogleMaps -> Res.string.hint_maps
        SealHint.FacebookLogin -> Res.string.hint_facebook
        SealHint.AppLinks -> Res.string.hint_links
        SealHint.PlayLicense -> Res.string.hint_license
        SealHint.PlayPurchases -> Res.string.hint_purchases
    },
)
