package dev.slot.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Access
import dev.slot.core.model.Profile
import dev.slot.core.model.Recovery
import dev.slot.core.model.SlotApp
import dev.slot.core.net.Comment
import dev.slot.core.net.Destination
import dev.slot.core.net.Feedback
import dev.slot.core.net.GitHubDownloads
import dev.slot.core.net.SignerProblem
import dev.slot.core.net.StoreUnreachable
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.SealFailed
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.Slot
import dev.slot.ui.res.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

val LocalUi = staticCompositionLocalOf<Ui> { error("no ui") }

/** Shared by all screens: where we are, and how to do things that take a moment or may fail. */
class Ui(
    val slot: Slot, val host: Host, val scope: CoroutineScope, val snacks: SnackbarHostState,
    val github: GitHubDownloads = GitHubDownloads(slot),
    private val readFeedback: suspend (String) -> Feedback? = slot::feedback,
) {
    val nav = Navigator()

    /** Pictures that are open over everything else. */
    var viewing by mutableStateOf<Viewing?>(null)

    /** A link somebody else wrote, waiting for a second look. */
    var asking by mutableStateOf<Destination?>(null)

    /** The state of the keys for which slot couldn't bring the recovery file up to date by itself. */
    var unrenewed by mutableStateOf<Int?>(null)

    /** True while slot brings the recovery file up to date, so that nobody is asked for what happens anyway. */
    fun renewing(r: Recovery) = !r.current && r.place != null && unrenewed != r.secretsVersion

    /**
     * Follows a link that somebody else wrote. The store's own pages open at once, and so does an address that is written out when a
     * pointer has shown its card. Everything else is asked about, because a finger can't look first and words can promise anything.
     */
    fun follow(to: Destination, touch: Boolean) {
        if (to.store || !touch && to.written && to.doubts.isEmpty()) host.open(to.url) else asking = to
    }

    // The conversation and Insights share a single read, even during a page transition.
    private val talks = mutableMapOf<String, Conversation>()

    fun conversation(app: SlotApp, profile: Profile?): Conversation {
        val old = talks[app.id]
        if (old != null && old.publisher == app.profileId && old.address == profile?.lightning) return old
        return Conversation(app.id, app.profileId, profile?.lightning).also { talks[app.id] = it }
    }

    inner class Conversation(private val id: String, val publisher: String?, val address: String?) {
        // Drafts stay on this device for the visit, including when switching between a list and a thread.
        val drafts = mutableStateMapOf<String, String>()
        var feedback by mutableStateOf<Feedback?>(null)
            private set
        var loading by mutableStateOf(false)
            private set
        var failed by mutableStateOf(false)
            private set

        fun refresh() {
            if (loading) return
            val before = feedback?.comments.orEmpty().mapTo(mutableSetOf()) { it.id }
            loading = true
            scope.launch {
                try {
                    val read = withContext(Dispatchers.Default) { readFeedback(id) }
                    failed = read == null
                    if (read != null) {
                        // A reply sent while the relays were catching up must survive this read.
                        val sent = feedback?.comments.orEmpty().filter { it.fromMe && it.id !in before }
                        feedback = sent.asReversed().fold(read) { result, comment -> result.with(comment) }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    failed = true
                } finally {
                    loading = false
                }
            }
        }

        fun sent(comment: Comment) {
            feedback = feedback?.with(comment)
        }
    }

    /** How much stands at the bottom of the current page, so that messages don't cover it. */
    var lift by mutableStateOf(0.dp)

    /** Runs [block]; whatever goes wrong is explained in one sentence. */
    fun run(block: suspend () -> Unit): Job = scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            snacks.currentSnackbarData?.dismiss()
            snacks.showSnackbar(getString(explain(e)))
        }
    }

    fun say(text: StringResource, vararg args: Any) {
        scope.launch {
            val words = getString(text, *args)
            snacks.currentSnackbarData?.dismiss()
            snacks.showSnackbar(words)
        }
    }

    fun copy(text: String, secret: Boolean = false, said: StringResource = Res.string.copied) {
        host.copy(text, secret)
        say(said)
    }

    fun addFile() = run { host.pick(Pick.App).firstOrNull()?.let(::receive) }
    fun openRecovery() = run { host.pick(Pick.Recovery).firstOrNull()?.let { nav.go(Route.Restore(it)) } }

    /** A file from a picker, a drop, a share sheet or a double click in the file manager. */
    fun receive(file: PickedFile) {
        val r = if (file.name.endsWith("." + RecoveryFile.EXTENSION, ignoreCase = true)) Route.Restore(file) else Route.Check(file)
        if (nav.current is Route.Check || nav.current is Route.Restore) nav.swap(r) else nav.go(r)
    }

    /** Opens an app where it needs attention: its publication, its setup, or its page. */
    fun openApp(app: SlotApp, afresh: Boolean = false) {
        val r = when {
            app.job != null -> Route.Progress(app.id)
            app.draft != null -> Route.Setup(app.id)
            else -> Route.App(app.id)
        }
        // From a list, back leads to that list. From the sidebar or a notification there is none.
        if (afresh) nav.root(r) else nav.go(r)
    }

    fun appLink(id: String) = slot.config.appLink(id)
}

fun explain(e: Throwable): StringResource = when (e) {
    is SealFailed -> when (e.reason) {
        SealFailed.Reason.WrongPassword -> Res.string.wrong_password
        SealFailed.Reason.NotAKeyFile, SealFailed.Reason.UnsupportedKey, SealFailed.Reason.SeveralKeys -> Res.string.wrong_key_file
        SealFailed.Reason.WrongKey -> Res.string.wrong_key_other
        SealFailed.Reason.CannotConvert, SealFailed.Reason.NotSigned, SealFailed.Reason.WrongResult -> Res.string.error_convert
        SealFailed.Reason.NoSpace -> Res.string.error_space
    }
    is SignerProblem -> when (e.kind) {
        SignerProblem.Kind.Silent -> Res.string.trouble_signer_silent
        SignerProblem.Kind.Declined -> Res.string.trouble_signer_declined
        SignerProblem.Kind.Unreachable -> Res.string.trouble_signer_unreachable
        SignerProblem.Kind.Altered -> Res.string.trouble_signer_altered
        SignerProblem.Kind.WrongIdentity -> Res.string.trouble_signer_wrong
        SignerProblem.Kind.Missing -> Res.string.connect_error_missing
        SignerProblem.Kind.BadCode -> Res.string.connect_error_code
        SignerProblem.Kind.BadPassword -> Res.string.wrong_password
    }
    is StoreUnreachable -> Res.string.error_offline
    else -> Res.string.error_generic
}

fun accessText(p: Profile): StringResource = when (p.access) {
    Access.OnDevice -> Res.string.profile_on_device
    is Access.Remote -> Res.string.profile_remote
    is Access.PhoneSigner -> Res.string.profile_phone
    Access.Browser -> Res.string.profile_browser
}

/** Stores what is typed while it is typed, and the last keystroke when the page goes away. */
@Composable
fun <T> Keep(value: T, save: suspend (T) -> Unit) {
    val slot = LocalUi.current.slot
    val latest by rememberUpdatedState(value)
    val write by rememberUpdatedState(save)
    LaunchedEffect(value) { delay(150); slot.keep { write(value) } }
    DisposableEffect(Unit) { onDispose { val last = latest; val to = write; slot.keep { to(last) } } }
}
