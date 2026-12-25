package dev.slot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotState
import dev.slot.core.net.ThanksAddress
import dev.slot.ui.res.*
import org.jetbrains.compose.resources.StringResource

/** The wallet slot recommends for receiving thanks, with its own colours and its own links. */
object BuhoGo {
    /** Opens Receive, where the address is. Understood from BuhoGO 1.11 on (its docs/QUICK_ACCESS.md). */
    const val LINK = "buhogo://open/receive"
    const val PACKAGE = "mybuho.buhogo"
    const val STORE = "https://zapstore.dev/apps/mybuho.buhogo"
    const val WEB = "https://go.mybuho.de"
    const val EXAMPLE = "maria@btc.mybuho.de"

    val Mark: ImageVector by lazy {
        fun leaf(b: ImageVector.Builder, path: String, color: Long) = b.addPath(PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color(color)))
        ImageVector.Builder("buhogo", 30.dp, 32.dp, 30f, 32f).also {
            leaf(it, "M0 13.4423C0 6.01833 6.01833 0 13.4423 0V18.5577C13.4423 25.9817 7.42399 32 0 32V13.4423Z", 0xFF059573)
            leaf(it, "M15.3906 7.30444C15.3906 3.27031 18.6609 0 22.6951 0C26.7292 0 29.9995 3.27031 29.9995 7.30444V7.72091C29.9995 11.755 26.7292 15.0253 22.6951 15.0253C18.6609 15.0253 15.3906 11.755 15.3906 7.72091V7.30444Z", 0xFF78D53C)
            leaf(it, "M15.3906 24.281C15.3906 20.2469 18.6609 16.9766 22.6951 16.9766C26.7292 16.9766 29.9995 20.2469 29.9995 24.281V24.6975C29.9995 28.7316 26.7292 32.0019 22.6951 32.0019C18.6609 32.0019 15.3906 28.7316 15.3906 24.6975V24.281Z", 0xFF43B65B)
        }.build()
    }
}

/** BuhoGO's paper and ink in light, its night colours in dark. */
private class Paper(val sheet: Color, val ink: Color, val soft: Color, val accent: Color, val disc: Color)

@Composable
private fun paper() = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Paper(Color(0xFFFAF7EF), Color(0xFF064A3B), Color(0xFF5F5B52), Color(0xFF059573), Color(0xFFDDEFE0))
else Paper(Color(0xFF171C18), Color(0xFFF2F6F1), Color(0xFFB0B8B1), Color(0xFF15DE72), Color(0xFF1D3527))

/** Where a profile's thanks arrive, and how to get there in three steps. */
@Composable
fun ThanksScreen(id: String, state: SlotState) {
    val ui = LocalUi.current
    val p = state.profile(id)
    var changing by remember { mutableStateOf(false) }
    LaunchedEffect(p == null) { if (p == null) ui.nav.root(Route.Profiles) }
    if (p == null) return
    if (p.lightning.isNotEmpty() && !changing) return Ready(p) { changing = true }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = maxWidth >= 900.dp
        Page(width = if (side) 1040.dp else 620.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Title(s(Res.string.thanks_title)); Lead(s(Res.string.thanks_body)) }
            if (side) Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                Story(Modifier.weight(1f))
                Steps(p, Modifier.width(420.dp)) { changing = false }
            } else {
                Story(Modifier.fillMaxWidth())
                Steps(p, Modifier.fillMaxWidth()) { changing = false }
            }
        }
    }
}

@Composable
private fun Story(modifier: Modifier) {
    val c = paper()
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = c.sheet, contentColor = c.ink) {
        Box(Modifier.clipToBounds()) {
            // The mark pressed into the paper, as on BuhoGO's own welcome screen.
            Icon(BuhoGo.Mark, null, Modifier.align(Alignment.BottomEnd).offset(70.dp, 84.dp).size(280.dp).alpha(0.06f), tint = c.accent)
            Column(Modifier.padding(30.dp), Arrangement.spacedBy(24.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(BuhoGo.Mark, null, Modifier.size(28.dp), tint = Color.Unspecified)
                    Text("BuhoGO", style = MaterialTheme.typography.titleLarge)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s(Res.string.thanks_story_title), style = MaterialTheme.typography.displaySmall)
                    Text(s(Res.string.thanks_story_body), style = MaterialTheme.typography.bodyLarge, color = c.soft)
                }
                Gain(c, Icons.Heart, Res.string.thanks_now, Res.string.thanks_now_body)
                Gain(c, Icons.People, Res.string.thanks_yours, Res.string.thanks_yours_body)
                Gain(c, Icons.Clock, Res.string.thanks_easy, Res.string.thanks_easy_body)
            }
        }
    }
}

@Composable
private fun Gain(c: Paper, icon: ImageVector, title: StringResource, text: StringResource) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Box(Modifier.size(40.dp).background(c.disc, CircleShape), Alignment.Center) { Icon(icon, null, Modifier.size(20.dp), tint = c.accent) }
    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
        Text(s(title), style = MaterialTheme.typography.titleMedium)
        Text(s(text), style = MaterialTheme.typography.bodyMedium, color = c.soft)
    }
}

@Composable
private fun Step(number: Int, text: String, content: @Composable () -> Unit = {}) = Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), Alignment.Center) { Text("$number", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer) }
    Column(Modifier.weight(1f).padding(top = 3.dp), Arrangement.spacedBy(14.dp)) { Text(text, style = MaterialTheme.typography.titleMedium); content() }
}

@Composable
private fun Steps(p: Profile, modifier: Modifier, onSaved: () -> Unit) {
    val ui = LocalUi.current
    var text by remember { mutableStateOf(p.lightning) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<StringResource?>(null) }
    // Set when the wallet couldn't be asked. The same address may then be saved with a second press.
    var unchecked by remember { mutableStateOf<String?>(null) }

    fun save() {
        if (busy || text.isBlank()) return
        busy = true
        error = null
        ui.run {
            try {
                val found = ui.slot.checkThanks(text)
                val address = when (found) {
                    ThanksAddress.Malformed -> { error = Res.string.thanks_wrong; null }
                    ThanksAddress.NotFound -> { error = Res.string.thanks_unknown; null }
                    is ThanksAddress.Unchecked -> if (unchecked == found.address) found.address else { unchecked = found.address; error = Res.string.thanks_unchecked; null }
                    is ThanksAddress.Works -> found.address
                } ?: return@run
                if (!ui.slot.editProfile(p.id, p.name, address)) error = Res.string.error_unsent
                else {
                    if (found is ThanksAddress.Works && found.service == null) ui.say(Res.string.thanks_no_receipt)
                    onSaved()
                }
            } finally {
                busy = false
            }
        }
    }
    Column(modifier.padding(top = 4.dp), Arrangement.spacedBy(26.dp)) {
        Step(1, s(Res.string.thanks_step_open)) {
            Secondary(s(Res.string.thanks_open), ui.host::openBuhoGo, icon = Icons.Open)
            if (!ui.host.hasShareSheet) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                QrImage(BuhoGo.WEB, Modifier.size(132.dp), s(Res.string.thanks_scan))
                Note(s(Res.string.thanks_scan), Modifier.weight(1f))
            }
            Note(s(Res.string.thanks_words))
        }
        Step(2, s(Res.string.thanks_step_copy))
        Step(3, s(Res.string.thanks_step_paste)) {
            Field(text, { text = it.trim().take(320); error = null }, s(Res.string.thanks_address), hint = BuhoGo.EXAMPLE, keyboard = KeyboardType.Email, last = true, onDone = ::save, error = error?.let { s(it) })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                if (text.isBlank()) Primary(s(Res.string.paste), { ui.run { ui.host.paste()?.let { text = it.trim().take(320); error = null } } }, icon = Icons.Copy)
                else Primary(s(if (unchecked != null && unchecked == text.lowercase()) Res.string.thanks_save_anyway else Res.string.thanks_save), ::save, busy = busy)
            }
            Note(s(Res.string.thanks_public, p.name.ifBlank { s(Res.string.unnamed) }))
        }
        Line()
        Note(s(Res.string.thanks_other))
    }
}

@Composable
private fun Ready(p: Profile, onChange: () -> Unit) {
    val ui = LocalUi.current
    val c = paper()
    Page(width = 560.dp, centered = true) {
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = c.sheet, contentColor = c.ink) {
            Column(Modifier.padding(30.dp), Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(48.dp).background(c.disc, CircleShape), Alignment.Center) { Icon(Icons.Heart, null, Modifier.size(24.dp), tint = c.accent) }
                Text(s(Res.string.thanks_done_title), style = MaterialTheme.typography.headlineMedium)
                Text(s(if (p.announced) Res.string.thanks_done_body else Res.string.thanks_done_later), style = MaterialTheme.typography.bodyLarge, color = c.soft)
                Text(p.lightning, style = MaterialTheme.typography.titleLarge)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Primary(s(Res.string.done), ui.nav::back)
            Quiet(s(Res.string.thanks_change), onChange)
            Quiet(s(Res.string.thanks_stop), { ui.run { if (!ui.slot.editProfile(p.id, p.name, "")) ui.say(Res.string.error_unsent) } })
        }
    }
}

/** One quiet card, offered where it fits. "Not now" is respected everywhere. */
@Composable
fun ThanksInvite(p: Profile, modifier: Modifier = Modifier, mark: Dp = 30.dp) {
    val ui = LocalUi.current
    val c = paper()
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = c.sheet, contentColor = c.ink) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp), Arrangement.spacedBy(16.dp)) {
            Icon(BuhoGo.Mark, null, Modifier.padding(top = 3.dp).size(mark), tint = Color.Unspecified)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(s(Res.string.thanks_invite_title), style = MaterialTheme.typography.titleMedium)
                Text(s(Res.string.thanks_invite_body), style = MaterialTheme.typography.bodyMedium, color = c.soft)
                FlowRow(Flush) {
                    Quiet(s(Res.string.thanks_invite_action), { ui.nav.go(Route.Thanks(p.id)) }, color = c.accent)
                    Quiet(s(Res.string.not_now), { ui.run { ui.slot.setSettings(ui.slot.state.value.settings.copy(thanksLater = true)) } }, color = c.soft)
                }
            }
        }
    }
}
