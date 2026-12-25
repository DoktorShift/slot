package dev.slot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.slot.core.apk.Kit
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.ui.res.*
import org.jetbrains.compose.resources.StringResource

/**
 * The way from a project to an app file, for people whose AI wrote the app. One message to copy, and nothing to decide: what the message
 * needs to know, the AI finds out in the project. Who wants to see more finds it behind the two quiet links at the end.
 */
@Composable
fun PackScreen(app: SlotApp?, state: SlotState) {
    val ui = LocalUi.current
    val compact = LocalCompact.current
    // slot can only replace the key of an app it holds the key for. For a new app it makes one.
    val ours = app == null || ui.slot.platform.sealer != null && state.seal(app.sealId) != null
    val file = s(Res.string.pack_file)
    val message by produceState<String?>(null, file, app?.id, app?.newest) {
        // In a browser, texts arrive a moment after the page.
        if (file.isNotEmpty()) value = packMessage(Res.readBytes("files/$file").decodeToString(), app, ours)
    }
    val whose = app?.id.orEmpty()
    val asked = state.settings.asked == whose
    var reading by remember { mutableStateOf(false) }
    var stuck by remember { mutableStateOf(false) }

    fun note() = ui.run { ui.slot.setSettings(ui.slot.state.value.settings.copy(asked = whose)) }
    fun copy() {
        val text = message ?: return
        // The first time, the page itself shows that it worked.
        if (asked) ui.copy(text, said = Res.string.pack_copied) else ui.host.copy(text)
        note()
    }

    val steps = listOf(
        if (asked) Step(s(Res.string.pack_step_copied), null, At.Done) else Step(s(Res.string.pack_step_copy), s(Res.string.pack_step_copy_body), At.Now),
        Step(s(Res.string.pack_step_paste), s(Res.string.pack_step_paste_body), if (asked) At.Now else At.Ahead),
        Step(s(Res.string.pack_step_add), s(if (app != null) Res.string.pack_step_add_next else if (ui.slot.platform.sealer == null) Res.string.pack_step_add_web else Res.string.pack_step_add_body), At.Ahead),
    )
    val buttons: @Composable () -> Unit = {
        Actions(centered = asked) {
            if (asked) { Primary(s(Res.string.pack_add), ui::addFile, icon = Icons.Box); Quiet(s(Res.string.pack_again), ::copy) }
            else Primary(s(Res.string.pack_copy), ::copy, enabled = message != null, icon = Icons.Copy)
        }
    }
    val title = if (asked) s(Res.string.pack_turn_title) else if (app != null) s(Res.string.pack_next_title, app.name) else s(Res.string.pack_title)
    Page(width = 600.dp, barTitle = title, action = buttons.takeIf { compact }) {
        if (asked) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
            Sloth(Res.drawable.sloth_rest, if (compact) 128.dp else 190.dp)
            Title(title, align = TextAlign.Center)
            Lead(s(Res.string.pack_turn_body), Modifier.widthIn(max = 440.dp), align = TextAlign.Center)
        } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(title); Lead(s(if (app == null) Res.string.pack_body else Res.string.pack_next_body)) }
        Steps(steps)
        if (!compact) buttons()
        FlowRow(Modifier.fillMaxWidth().then(if (asked) Modifier else Flush), if (asked) Arrangement.Center else Arrangement.Start) {
            if (ui.host.hasShareSheet) Quiet(s(Res.string.pack_send), { message?.let { ui.host.share(it); note() } })
            Quiet(s(Res.string.pack_stuck), { stuck = true })
            Quiet(s(Res.string.pack_message), { reading = true })
        }
    }
    if (reading) Dialog(s(Res.string.pack_message), { reading = false }, s(Res.string.pack_copy), { copy(); reading = false }) {
        Note(s(Res.string.pack_message_note))
        Card(Modifier.fillMaxWidth()) { Text(message.orEmpty(), style = MaterialTheme.typography.bodyMedium) }
    }
    if (stuck) Dialog(s(Res.string.pack_stuck_title), { stuck = false }) {
        Lead(s(Res.string.pack_stuck_body))
        Group {
            for ((what, reply) in replies) {
                val words = s(reply)
                Entry(s(what), onClick = { ui.copy(words, said = Res.string.pack_copied); stuck = false }, trailing = { Icon(Icons.Copy, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary) })
            }
        }
        Note(s(Res.string.pack_stuck_apk))
    }
}

private val replies: List<Pair<StringResource, StringResource>> = listOf(
    Res.string.stuck_build to Res.string.stuck_build_reply, Res.string.stuck_error to Res.string.stuck_error_reply, Res.string.stuck_key to Res.string.stuck_key_reply,
    Res.string.stuck_broken to Res.string.stuck_broken_reply, Res.string.stuck_page to Res.string.stuck_page_reply,
)

private val only = Regex("""^\[([a-z]+)] ?(.*)$""")

/** The message with the lines that apply: to a new app or to an update, and to who holds the key that phones know. */
internal fun packMessage(text: String, app: SlotApp?, ours: Boolean): String {
    val keep = setOf(if (app == null) "new" else "update", if (ours) "ours" else "theirs", if (app == null || !ours) "key" else "")
    val lines = text.trim().lines().mapNotNull { l -> only.matchEntire(l)?.let { m -> m.groupValues[2].takeIf { m.groupValues[1] in keep } } ?: l.takeUnless { only.matches(it) } }
    return lines.joinToString("\n").replace("{name}", app?.name.orEmpty()).replace("{id}", app?.id.orEmpty()).replace("{version}", app?.live?.versionName.orEmpty()).replace("{build}", app?.newest.toString())
}

/** What came along in the package, and what the person can still add. */
@Composable
fun Packed(kit: Kit) {
    val pictures = when (kit.pictures) { 0 -> null; 1 -> s(Res.string.pack_word_picture); else -> s(Res.string.pack_word_pictures, kit.pictures) }
    val has = listOfNotNull(
        s(Res.string.pack_word_icon).takeIf { kit.hasIcon }, s(Res.string.pack_word_text).takeIf { kit.listing.description.isNotEmpty() || kit.listing.summary.isNotEmpty() },
        pictures, s(Res.string.pack_word_news).takeIf { kit.notes.isNotEmpty() },
    )
    val lacks = listOfNotNull(s(Res.string.pack_word_text).takeIf { kit.listing.description.isEmpty() && kit.listing.summary.isEmpty() }, s(Res.string.pack_word_no_pictures).takeIf { pictures == null })
    if (has.isNotEmpty()) Fact(Icons.Box, s(Res.string.pack_has, has.joinToString(", ")), Tone.Good)
    if (lacks.isNotEmpty()) Fact(Icons.Image, s(Res.string.pack_lacks, lacks.joinToString(", ")))
}
