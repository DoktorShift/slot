package dev.slot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Release
import dev.slot.core.model.SlotApp
import dev.slot.core.publish.Naming
import dev.slot.core.publish.Versions
import dev.slot.ui.res.*

/** A version's name inside a sentence. A bare "3" would leave people wondering what it counts. */
@Composable
fun spoken(name: String): String = when (Versions.naming(name)) {
    Naming.Count -> s(Res.string.version_label, name.trim().trimStart('v', 'V'))
    Naming.Block -> s(Res.string.version_block, name.trim())
    else -> name
}

/** The next names after the live version, by how much has changed. Empty where versions are named another way. */
@Composable
fun stepsAfter(app: SlotApp): List<Option<String>> {
    val last = app.live?.versionName?.takeIf { Versions.naming(it) == Naming.Steps } ?: return emptyList()
    val next = Versions.steps(last, app.releases) ?: return emptyList()
    // Only the number stands on the button. The city is in the title right above, and there is no room for both on a phone.
    fun option(name: String, note: String) = Option(name, Versions.split(name).first, note)
    return listOf(option(next.fix, s(Res.string.version_fix)), option(next.feature, s(Res.string.version_feature)), option(next.major, s(Res.string.version_major)))
}

/**
 * Finds a name for a version together with somebody who may never have named one. Each way shows how it goes on, so the choice is made by
 * example, and what comes out can still be typed over.
 */
@Composable
fun NameVersion(app: SlotApp, current: String, onClose: () -> Unit, onUse: (String) -> Unit) {
    val ui = LocalUi.current
    val feel = LocalHapticFeedback.current
    val draft = app.draft ?: return
    val history = app.releases
    val now = remember { ui.slot.platform.now() }
    val before = remember { Versions.naming(current) }
    var way by remember { mutableStateOf(before) }
    var name by remember { mutableStateOf(current) }
    var block by remember { mutableStateOf<Long?>(null) }
    var asking by remember { mutableStateOf(false) }
    var silent by remember { mutableStateOf(false) }
    var tries by remember { mutableIntStateOf(0) }
    val taken = Versions.taken(name, draft.versionCode, history)
    val title = Versions.split(name).second
    val city = remember { Versions.city(history) }
    fun number(w: Naming) = if (w == before) Versions.split(current).first else Versions.suggest(w, draft.versionCode, history, now, block).orEmpty()
    fun use() { if (name.isNotBlank() && !taken) { onUse(name.trim()); onClose() } }

    // Nobody is asked before the person has chosen this way.
    LaunchedEffect(way, tries) {
        if (way != Naming.Block || before == Naming.Block || block != null) return@LaunchedEffect
        asking = true
        try {
            block = ui.slot.catalog.block()
            silent = block == null
        } finally {
            asking = false
        }
        // What was typed meanwhile stays.
        if (block != null && Versions.split(name).first.isEmpty()) name = Versions.join(number(Naming.Block), Versions.split(name).second)
    }

    Dialog(s(Res.string.naming_title), onClose, s(Res.string.naming_use), ::use, enabled = name.isNotBlank() && !taken && !(asking && Versions.split(name).first.isEmpty())) {
        Lead(s(Res.string.naming_body))
        // First what comes out, so that every choice below is seen to change it.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(name, { name = Versions.clean(it) }, s(Res.string.naming_field), hint = if (way == Naming.Words) s(Res.string.naming_hint) else null, prefix = app.name, error = if (taken) s(Res.string.version_taken, name.trim()) else null, last = true, onDone = ::use)
            val after = when {
                name.isBlank() || taken || way == Naming.Words || way == Naming.Block || Versions.naming(name) != way -> null
                way == Naming.Month -> Versions.join(Versions.month(now, 1), if (Versions.isCity(title)) Versions.city(history + release(name, draft.versionCode, now)) else "")
                else -> (history + release(name, draft.versionCode, now)).let { all ->
                    Versions.suggest(way, draft.versionCode + 1, all, now)?.let { Versions.join(it, if (Versions.isCity(title)) Versions.city(all) else "") }
                }
            }
            when {
                way == Naming.Block && asking -> Note(s(Res.string.naming_block_asking))
                way == Naming.Block && silent && Versions.split(name).first.isEmpty() -> {
                    Note(s(Res.string.naming_block_failed))
                    Quiet(s(Res.string.naming_block_again), { tries++ }, Flush)
                }
                way == Naming.Block -> Note(s(Res.string.naming_block_then))
                else -> after?.let { Note(s(Res.string.naming_then, it)) }
            }
        }
        Group {
            for (w in Naming.entries) Choice(
                way == w,
                s(when (w) { Naming.Count -> Res.string.naming_count; Naming.Month -> Res.string.naming_month; Naming.Steps -> Res.string.naming_steps; Naming.Block -> Res.string.naming_block; Naming.Words -> Res.string.naming_words }),
                when (w) {
                    Naming.Count -> s(Res.string.naming_count_note)
                    Naming.Month -> s(Res.string.naming_month_note, Versions.month(now), Versions.month(now, 1))
                    Naming.Steps -> s(Res.string.naming_steps_note)
                    Naming.Block -> s(Res.string.naming_block_note)
                    Naming.Words -> s(Res.string.naming_words_note)
                },
            ) {
                if (way != w) {
                    // The words stay when only the number changes.
                    val words = title.takeIf { way != Naming.Words }.orEmpty()
                    way = w
                    name = if (w == Naming.Words) (if (before == w) current else "") else Versions.join(number(w), words)
                }
            }
        }
        if (way == Naming.Steps) {
            val sizes = if (history.isEmpty()) listOf(Option("0.1", "0.1", s(Res.string.naming_early)), Option("1.0", "1.0", s(Res.string.naming_ready))) else stepsAfter(app)
            if (sizes.isNotEmpty()) Options(sizes, sizes.firstOrNull { it.title == Versions.split(name).first }?.value, { name = Versions.take(it, title) })
        }
        if (way != Naming.Words) Group {
            Entry(s(Res.string.naming_city), s(Res.string.naming_city_note, city, Versions.city(listOf(Release("1 $city", 1, "", 0, "", 0)))), onClick = {
                val on = title.isNotEmpty()
                feel.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                name = Versions.join(Versions.split(name).first, if (on) "" else city)
            }, trailing = { Switch(title.isNotEmpty(), null) })
        }
    }
}

private fun release(name: String, build: Long, now: Long) = Release(name.trim(), build, "", now, "", 0)
