package dev.slot.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.net.Kinds
import dev.slot.core.net.Waiting
import dev.slot.ui.res.*
import kotlinx.coroutines.delay

private const val QUIET_AFTER = 15L

/** What a record is for, in the words of the person who approves it. */
private fun meaning(kind: Int) = when (kind) {
    Kinds.UPLOAD_AUTH -> Res.string.approve_files
    Kinds.APP -> Res.string.approve_page
    Kinds.ASSET -> Res.string.approve_file
    Kinds.RELEASE -> Res.string.approve_version
    Kinds.PROOF -> Res.string.approve_owner
    Kinds.PROFILE -> Res.string.approve_profile
    Kinds.RELAYS -> Res.string.approve_places
    Kinds.DELETION -> Res.string.approve_removal
    Kinds.COMMENT -> Res.string.approve_reply
    else -> Res.string.approve_other
}

private fun where(access: Access) = when (access) {
    is Access.PhoneSigner -> Res.string.progress_approve_phone
    Access.Browser -> Res.string.progress_approve_browser
    else -> Res.string.progress_approve
}

/** Everything a person is asked for in their signer, ticked off as it arrives. [first]: more follows right after this. */
@Composable
fun ApprovalCard(w: Waiting, first: Boolean, onAgain: () -> Unit, onReconnect: () -> Unit) {
    val ui = LocalUi.current
    // Counted from the last sign of life, so an approval a moment ago doesn't end in doubt.
    val quiet by produceState(false, w.done, w.delivered) { value = false; delay(QUIET_AFTER * 1000); value = true }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Heading(s(where(w.access)))
        Lead(if (!w.delivered) s(Res.string.approve_sending) else if (first) s(Res.string.approve_first) else s(Res.string.approve_count, w.done.size, w.kinds.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    Group {
        w.kinds.forEachIndexed { i, kind ->
            val done = i in w.done
            Cell {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(24.dp), Alignment.Center) {
                        if (done) Icon(Icons.Check, null, Modifier.size(20.dp), tint = LocalExtra.current.good)
                        else if (i == w.kinds.indices.first { it !in w.done }) LoadingIndicator(Modifier.size(24.dp))
                        else Mark(Tone.Neutral, 11.dp)
                    }
                    Text(s(meaning(kind)), style = MaterialTheme.typography.titleMedium, color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
    AnimatedVisibility(quiet) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note(s(if (w.access is Access.Browser && ui.slot.platform.name == "desktop") Res.string.approve_quiet_browser else Res.string.approve_quiet))
            Actions {
                Secondary(s(Res.string.approve_again), onAgain)
                Quiet(s(Res.string.approve_reconnect), onReconnect)
            }
        }
    }
}

/** The same reminder in one line, for answers, proofs and profile changes that are approved from any page. */
@Composable
fun ApprovalPill(ui: Ui) {
    val asking by ui.slot.signers.waiting.collectAsState()
    val shown = ui.nav.current !is Route.Progress && ui.nav.current !is Route.Connect
    val w = asking.values.firstOrNull()
    AnimatedVisibility(shown && w != null, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) {
        Surface(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, shadowElevation = 6.dp) {
            Row(Modifier.padding(start = 12.dp, end = 20.dp, top = 9.dp, bottom = 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.inversePrimary)
                Text(s(where(w?.access ?: Access.OnDevice)), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
