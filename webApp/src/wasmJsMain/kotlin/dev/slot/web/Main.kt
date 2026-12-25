@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.slot.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Slot
import dev.slot.core.web.WebPlatform
import dev.slot.ui.Pictures
import dev.slot.ui.SlotWindow
import dev.slot.ui.WebHost
import kotlinx.browser.document
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun version(): String = js("document.documentElement.dataset.version || 'dev'")

/** Asks before the tab closes while files are on their way. The browser chooses the words. */
private fun guard(busy: () -> Boolean): Unit = js("addEventListener('beforeunload', e => { if (busy()) e.preventDefault(); })")
private fun ready(): Unit = js("globalThis.slotReady && globalThis.slotReady()")

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val slot = Slot(WebPlatform(), StoreConfig.Zapstore, Pictures, scope)
    guard { slot.state.value.apps.any { it.job?.let { j -> !j.finished && j.sentAt == 0L && j.trouble == null } == true } }
    ComposeViewport(document.getElementById("slot")!!) { SlotWindow(slot, WebHost(version())) }
    scope.launch { slot.loaded.first { it }; ready() }
}
