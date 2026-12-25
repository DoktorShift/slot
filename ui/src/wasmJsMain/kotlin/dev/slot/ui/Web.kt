@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.slot.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Spot
import dev.slot.core.platform.PickedFile
import dev.slot.core.web.WebFile
import kotlinx.coroutines.await
import org.khronos.webgl.Int8Array
import org.khronos.webgl.toInt8Array
import org.w3c.files.File
import kotlin.js.Promise

// A phone's browser has nothing to drag from.
actual val canDrop = !touch()
private fun touch(): Boolean = js("matchMedia('(pointer: coarse)').matches")

private fun listen(hover: (Boolean) -> Unit, drop: (File) -> Unit): JsAny = js(
    """{
      let depth = 0;
      const files = e => e.dataTransfer && Array.from(e.dataTransfer.types || []).includes('Files');
      const enter = e => { if (files(e)) { e.preventDefault(); if (++depth === 1) hover(true); } };
      const over = e => { if (files(e)) e.preventDefault(); };
      const leave = e => { if (files(e) && --depth <= 0) { depth = 0; hover(false); } };
      const put = e => { if (!files(e)) return; e.preventDefault(); depth = 0; hover(false); if (e.dataTransfer.files[0]) drop(e.dataTransfer.files[0]); };
      addEventListener('dragenter', enter); addEventListener('dragover', over); addEventListener('dragleave', leave); addEventListener('drop', put);
      return () => { removeEventListener('dragenter', enter); removeEventListener('dragover', over); removeEventListener('dragleave', leave); removeEventListener('drop', put); };
    }""",
)
private fun call(f: JsAny): Unit = js("f()")

@Composable
actual fun Modifier.fileDrop(onHover: (Boolean) -> Unit, onFiles: (List<PickedFile>) -> Unit): Modifier {
    val hover by rememberUpdatedState(onHover)
    val files by rememberUpdatedState(onFiles)
    DisposableEffect(Unit) {
        val stop = listen({ hover(it) }, { files(listOf(WebFile(it))) })
        onDispose { call(stop) }
    }
    return this
}

private fun date(seconds: Double, locale: String): String = js("new Date(seconds * 1000).toLocaleDateString(locale, {day: 'numeric', month: 'short', year: 'numeric'})")
actual fun formatDate(epochSeconds: Long, locale: String): String = date(epochSeconds.toDouble(), locale)

// Every step back uses up one entry of the browser's history, so a new one is put there while there is still a way back.
private fun onPop(f: () -> Boolean): JsAny = js("{ const h = () => { if (f()) history.pushState({slot: 1}, ''); }; history.pushState({slot: 1}, ''); addEventListener('popstate', h); return () => removeEventListener('popstate', h); }")

/** The browser's back button goes back inside slot, as people expect. */
@Composable
actual fun BackPress(enabled: Boolean, onPreview: suspend (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Boolean) {
    val back by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val stop = if (enabled) onPop { back() } else null
        onDispose { stop?.let { call(it) } }
    }
}

private fun calm(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")

@Composable
actual fun systemCalm(): Boolean = calm()

@Composable
actual fun titleBarHeight(): Dp = 0.dp

private fun choose(accept: String, several: Boolean): Promise<JsArray<File>> = js(
    """new Promise(ok => {
      const i = document.createElement('input');
      i.type = 'file'; i.accept = accept; i.multiple = several; i.style.display = 'none';
      i.onchange = () => { ok(Array.from(i.files)); i.remove(); };
      i.oncancel = () => { ok([]); i.remove(); };
      document.body.appendChild(i); i.click();
    })""",
)
private fun download(name: String, bytes: Int8Array): Unit = js("{ const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([bytes])); a.download = name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 60000); }")
private fun openTab(url: String): Unit = js("window.open(url, '_blank', 'noopener')")
private fun canShare(): Boolean = js("!!navigator.share && matchMedia('(pointer: coarse)').matches")
private fun shareText(text: String): Unit = js("navigator.share(/^https?:\\/\\/\\S+$/.test(text) ? {url: text} : {text: text}).catch(() => {})")
private fun copyText(text: String): Unit = js("navigator.clipboard.writeText(text).catch(() => {})")
private fun pasteText(): Promise<JsString?> = js("(navigator.clipboard && navigator.clipboard.readText) ? navigator.clipboard.readText().catch(() => null) : Promise.resolve(null)")
private fun tell(text: String): Unit = js("{ if (document.hidden && 'Notification' in window && Notification.permission === 'granted') new Notification(text); }")
private fun language(): String = js("navigator.language || 'en'")

class WebHost(override val version: String) : Host {
    override val hasShareSheet = canShare()
    override suspend fun pick(what: Pick, several: Boolean): List<PickedFile> {
        val accept = when (what) {
            Pick.App -> ".apk,.aab,.zip,application/zip,application/vnd.android.package-archive"
            Pick.Picture -> "image/png,image/jpeg,image/webp"
            Pick.Key -> ".jks,.keystore,.p12,.pfx"
            Pick.Recovery -> ".slotrecovery"
        }
        val files = choose(accept, several).await<JsArray<File>>()
        return (0 until files.length).mapNotNull { files[it]?.let(::WebFile) }
    }

    override suspend fun save(name: String, bytes: ByteArray): Boolean { download(name, bytes.toInt8Array()); return true }
    /** Browsers put it into the downloads and don't say more. */
    override suspend fun keep(name: String, bytes: ByteArray, near: Spot) = Kept(Spot.Loose).also { save(name, bytes) }
    override fun open(url: String): Boolean {
        if (!url.startsWith("https://") && !url.startsWith("nostrconnect:") && !url.startsWith("http://localhost")) return false
        openTab(url)
        return true
    }
    override fun share(text: String) = shareText(text)
    override fun copy(text: String, secret: Boolean) = copyText(text)
    override suspend fun paste(): String? = pasteText().await<JsString?>()?.toString()
    override fun notify(title: String) = tell(title)
    override fun locale(): String = language()
}
