package dev.slot.android

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import dev.slot.core.android.SharedFile
import dev.slot.core.model.Spot
import dev.slot.core.model.Stop
import dev.slot.core.model.Theme
import dev.slot.core.model.Trouble
import dev.slot.core.platform.PickedFile
import dev.slot.ui.BuhoGo
import dev.slot.ui.Host
import dev.slot.ui.Kept
import dev.slot.ui.Pick
import dev.slot.ui.SlotWindow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val files = Channel<PickedFile>(Channel.UNLIMITED)
    private val apps = Channel<String>(Channel.CONFLATED)
    private val slotApp get() = application as SlotApplication

    private var picked: CompletableDeferred<Pair<Int, Intent?>>? = null
    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { picked?.complete(it.resultCode to it.data) }
    private val signer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { slotApp.signer.answered(it.data.takeIf { _ -> it.resultCode == RESULT_OK }) }
    private val notes = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    private val openSigner: (Intent) -> Unit = { signer.launch(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) take(intent)
        val host = AndroidHost(this)
        setContent {
            val state by slotApp.slot.state.collectAsState()
            LaunchedEffect(state.settings.theme) { bars(state.settings.theme) }
            SlotWindow(slotApp.slot, host, files.receiveAsFlow(), apps.receiveAsFlow())
        }
        // The start screen stays until slot has read its records, so nobody sees an empty page for a moment.
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            val until = SystemClock.uptimeMillis() + 2_500
            override fun onPreDraw(): Boolean = (slotApp.slot.loaded.value || SystemClock.uptimeMillis() > until).also { if (it) content.viewTreeObserver.removeOnPreDrawListener(this) }
        })
        askForNotes()
    }

    override fun onStart() { super.onStart(); slotApp.visible.value = true; slotApp.signer.window = openSigner }
    override fun onStop() { slotApp.visible.value = false; if (slotApp.signer.window === openSigner) slotApp.signer.window = null; super.onStop() }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); take(intent) }

    private fun take(intent: Intent) {
        intent.getStringExtra(SlotApplication.APP)?.let { apps.trySend(it) }
        if (intent.action == SlotApplication.ADD) apps.trySend("")
        if (intent.action != Intent.ACTION_SEND) return
        @Suppress("DEPRECATION")
        val uri = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else intent.getParcelableExtra(Intent.EXTRA_STREAM)) ?: return
        // Only files another app hands over. A path into slot's own folder is not a shared file.
        if (uri.scheme != "content") return
        lifecycleScope.launch { runCatching { SharedFile.open(applicationContext, uri) }.getOrNull()?.let { files.trySend(it) } }
    }

    /** Keeps the clock and battery readable when slot's look differs from the phone's. */
    private fun bars(theme: Theme) {
        val style = when (theme) {
            Theme.System -> SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
            Theme.Light -> SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            Theme.Dark -> SystemBarStyle.dark(Color.TRANSPARENT)
        }
        enableEdgeToEdge(style, style)
    }

    /** Asked once, at the first moment there is something to wait for. */
    private fun askForNotes() {
        if (Build.VERSION.SDK_INT < 33) return
        val asked = getSharedPreferences("slot", Context.MODE_PRIVATE)
        if (asked.getBoolean("notes", false)) return
        lifecycleScope.launch {
            slotApp.slot.state.first { s -> s.apps.any { a -> a.job?.stop == Stop.Check || a.job?.trouble == Trouble.NotAdmitted } }
            asked.edit().putBoolean("notes", true).apply()
            notes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    suspend fun <I, O> ask(contract: ActivityResultContract<I, O>, input: I): O = withContext(Dispatchers.Main) {
        val answer = CompletableDeferred<Pair<Int, Intent?>>()
        picked?.cancel()
        picked = answer
        picker.launch(contract.createIntent(this@MainActivity, input))
        val (code, data) = answer.await()
        contract.parseResult(code, data)
    }
}

private val CLOUDS = listOf("google.android.apps.docs", "dropbox", "skydrive", "nextcloud", "owncloud", "pcloud", "proton", "mega", "box.android")

private class AndroidHost(private val window: MainActivity) : Host {
    override val version: String = window.packageManager.getPackageInfo(window.packageName, 0).versionName ?: "dev"
    override val hasShareSheet = true
    override val carriesOn = true

    override suspend fun pick(what: Pick, several: Boolean): List<PickedFile> {
        val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        val uris = when {
            what == Pick.Picture && several -> window.ask(ActivityResultContracts.PickMultipleVisualMedia(8), images)
            what == Pick.Picture -> listOfNotNull(window.ask(ActivityResultContracts.PickVisualMedia(), images))
            // Android knows no type for .aab, .jks or recovery files, so nothing is hidden. slot explains a wrong choice.
            else -> listOfNotNull(window.ask(ActivityResultContracts.OpenDocument(), arrayOf("*/*")))
        }
        return uris.map { SharedFile.open(window.applicationContext, it) }
    }

    override suspend fun save(name: String, bytes: ByteArray): Boolean = target(name)?.let { write(it, bytes); true } ?: false

    private suspend fun target(name: String): Uri? = window.ask(ActivityResultContracts.CreateDocument("application/octet-stream"), name)

    private suspend fun write(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val resolver = window.contentResolver
        resolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
        // A cloud folder may accept a file and store nothing. Only a file that reads back the same counts as saved.
        check(resolver.openInputStream(uri)!!.use { it.readBytes() }.contentEquals(bytes)) { "the saved file differs" }
    }

    override suspend fun keep(name: String, bytes: ByteArray, near: Spot): Kept? {
        val uri = target(name) ?: return null
        write(uri, bytes)
        // Not every folder lets slot come back later. Where it does, slot keeps the file current by itself.
        val mine = runCatching { window.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }.isSuccess
        return Kept(spotOf(uri), uri.toString().takeIf { mine })
    }

    private fun spotOf(uri: Uri): Spot {
        val from = uri.authority.orEmpty()
        return when {
            from == "com.android.providers.downloads.documents" -> Spot.Loose
            from == "com.android.externalstorage.documents" -> if (uri.lastPathSegment.orEmpty().startsWith("primary:Download")) Spot.Loose else Spot.Device
            from.startsWith("com.android.providers.") -> Spot.Device
            CLOUDS.any { it in from } -> Spot.Cloud
            else -> Spot.Unknown
        }
    }

    override suspend fun kept(place: String): ByteArray? = withContext(Dispatchers.IO) { runCatching { window.contentResolver.openInputStream(Uri.parse(place))?.use { it.readBytes() } }.getOrNull() }
    override suspend fun renew(place: String, bytes: ByteArray): Boolean {
        val old = kept(place) ?: return false
        return try {
            write(Uri.parse(place), bytes)
            true
        } catch (e: Exception) {
            // Android writes into the file itself. When that fails halfway, the older one is worth more than half a new one.
            withContext(NonCancellable) { runCatching { write(Uri.parse(place), old) } }
            throw e
        }
    }

    private fun start(intent: Intent): Boolean = try { window.startActivity(intent); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    override fun open(url: String): Boolean = (url.startsWith("https://") || url.startsWith("nostrconnect:")) && start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    /** The receive screen where BuhoGO knows the link, the app itself where it is older, its page in the store where it is missing. */
    override fun openBuhoGo() {
        if (start(Intent(Intent.ACTION_VIEW, Uri.parse(BuhoGo.LINK)).setPackage(BuhoGo.PACKAGE))) return
        window.packageManager.getLaunchIntentForPackage(BuhoGo.PACKAGE)?.let { if (start(it)) return }
        open(BuhoGo.STORE)
    }

    override fun share(text: String) { start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }

    private val clipboard get() = window.getSystemService(ClipboardManager::class.java)

    override fun copy(text: String, secret: Boolean) {
        val clip = ClipData.newPlainText("slot", text)
        if (secret) clip.description.extras = PersistableBundle().apply { putBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true) }
        clipboard.setPrimaryClip(clip)
    }

    override suspend fun paste(): String? = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(window)?.toString()

    /** Notifications come from [SlotApplication], which is still there when this window isn't. */
    override fun notify(title: String) {}
    override fun locale(): String = window.resources.configuration.locales[0].toLanguageTag()
}
