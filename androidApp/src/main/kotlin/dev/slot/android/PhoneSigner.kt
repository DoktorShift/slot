package dev.slot.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip19Bech32.decodePublicKeyAsHexOrNull
import com.vitorpamplona.quartz.nip55AndroidSigner.api.SignResult
import com.vitorpamplona.quartz.nip55AndroidSigner.api.SignerResult
import com.vitorpamplona.quartz.nip55AndroidSigner.client.ExternalSignerLogin
import com.vitorpamplona.quartz.nip55AndroidSigner.client.handlers.BackgroundRequestHandler
import com.vitorpamplona.quartz.nip55AndroidSigner.client.handlers.ForegroundRequestHandler
import com.vitorpamplona.quartz.nip55AndroidSigner.client.isExternalSignerInstalled
import dev.slot.core.model.Access
import dev.slot.core.net.SignerProblem
import dev.slot.core.platform.DeviceSigner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Signs through a signer app on the same phone (NIP-55). slot sees the signature, never the key. */
class PhoneSigner(private val context: Context) : DeviceSigner {
    /** The visible window. Android only lets a visible app open another one. */
    var window: ((Intent) -> Unit)? = null

    /** One question at a time: two signer windows on top of each other would leave people guessing. */
    private val turn = Mutex()
    private var answer: CompletableDeferred<Intent?>? = null
    private var packageName = ""

    override val access: Access get() = Access.PhoneSigner(packageName)
    override suspend fun available() = withContext(Dispatchers.IO) { isExternalSignerInstalled(context) }

    /** Called by the window with the signer's answer, or null when the person closed it. */
    fun answered(data: Intent?) { answer?.complete(data) }

    override suspend fun publicKey(): String = turn.withLock {
        withContext(Dispatchers.Main) {
            // No permissions are asked for up front. The person decides in their signer, each time or once for all.
            val data = ask { it(ExternalSignerLogin.createIntent(emptyList())) } ?: throw SignerProblem(SignerProblem.Kind.Declined)
            val result = ExternalSignerLogin.parseResult(data) as? SignerResult.RequestAddressed.Successful ?: throw SignerProblem(SignerProblem.Kind.Declined)
            packageName = result.result.packageName
            decodePublicKeyAsHexOrNull(result.result.pubkey) ?: throw SignerProblem(SignerProblem.Kind.WrongIdentity)
        }
    }

    private suspend fun ask(open: ((Intent) -> Unit) -> Unit): Intent? {
        val launch = window ?: throw SignerProblem(SignerProblem.Kind.Silent)
        val reply = CompletableDeferred<Intent?>().also { answer = it }
        try {
            open(launch)
            return reply.await()
        } catch (e: ActivityNotFoundException) {
            throw SignerProblem(SignerProblem.Kind.Missing, e)
        } finally {
            answer = null
        }
    }

    override suspend fun sign(eventJson: String, publicKey: String, access: Access): String? = turn.withLock {
        val signer = (access as? Access.PhoneSigner)?.packageName?.takeIf { it.isNotEmpty() } ?: throw SignerProblem(SignerProblem.Kind.Missing)
        val event = Event.fromJson(eventJson)
        // Silent when the person told their signer to remember slot.
        val quiet = withContext(Dispatchers.IO) { runCatching { BackgroundRequestHandler(publicKey, signer, context.contentResolver).sign(event) }.getOrNull() }
        read(quiet ?: withContext(Dispatchers.Main) { visibly(event, publicKey, signer) } ?: return null)
    }

    private suspend fun visibly(event: Event, publicKey: String, signer: String): SignerResult.RequestAddressed<SignResult>? {
        val launch = window ?: throw SignerProblem(SignerProblem.Kind.Silent)
        val foreground = ForegroundRequestHandler(publicKey, signer, PATIENCE, context.contentResolver)
        foreground.launcher.registerForegroundLauncher(launch)
        val reply = CompletableDeferred<Intent?>().also { answer = it }
        return try {
            coroutineScope {
                val asking = async { foreground.sign(event) }
                select {
                    asking.onAwait { it }
                    reply.onAwait { data ->
                        if (data == null) { asking.cancel(); null } else { foreground.launcher.newResponse(data); asking.await() }
                    }
                }
            }
        } finally {
            answer = null
            foreground.launcher.unregisterForegroundLauncher(launch)
        }
    }

    private fun read(result: SignerResult.RequestAddressed<SignResult>): String? = when (result) {
        is SignerResult.RequestAddressed.Successful -> result.result.event.toJson()
        is SignerResult.RequestAddressed.ManuallyRejected, is SignerResult.RequestAddressed.AutomaticallyRejected -> null
        is SignerResult.RequestAddressed.SignerNotFound -> throw SignerProblem(SignerProblem.Kind.Missing)
        is SignerResult.RequestAddressed.TimedOut, is SignerResult.RequestAddressed.NoActivityToLaunchFrom -> throw SignerProblem(SignerProblem.Kind.Silent)
        is SignerResult.RequestAddressed.ReceivedButCouldNotPerform -> null
        is SignerResult.RequestAddressed.ReceivedButCouldNotParseEventFromResult, is SignerResult.RequestAddressed.ReceivedButCouldNotVerifyResultingEvent -> throw SignerProblem(SignerProblem.Kind.WrongIdentity)
    }

    private companion object { const val PATIENCE = 10 * 60_000L }
}
