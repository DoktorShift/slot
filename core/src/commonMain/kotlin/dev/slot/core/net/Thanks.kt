package dev.slot.core.net

import com.vitorpamplona.quartz.nip57Zaps.validate.LnurlEndpointInfo
import com.vitorpamplona.quartz.nip57Zaps.validate.LnurlForm
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What is known about the Lightning address people send thanks to. */
sealed interface ThanksAddress {
    /** Not an address at all: a typo, or something else was pasted. */
    data object Malformed : ThanksAddress

    /** The wallet service says it doesn't know this name. */
    data object NotFound : ThanksAddress

    /** The wallet service couldn't be asked. The address may still be right. */
    data class Unchecked(val address: String) : ThanksAddress

    /**
     * Money sent there arrives. [service] is the key the wallet service signs receipts with; without
     * one, Zapstore can't show that a contribution was made.
     */
    data class Works(val address: String, val service: String?) : ThanksAddress
}

object Thanks {
    private val ADDRESS = Regex("[a-z0-9._+-]{1,64}@[^@\\s/]{3,253}")

    /** Reads what people paste: with or without "lightning:", in any case, with stray spaces. */
    fun read(pasted: String): String? = pasted.trim().removePrefix("lightning:").removePrefix("LIGHTNING:").trim().lowercase()
        .takeIf { ADDRESS.matches(it) && '.' in it.substringAfter('@') && LnurlForm.toUrl(it) != null }

    /** Asks the wallet service behind the address whether it exists. Nothing but the address is sent. */
    suspend fun check(http: HttpClient, pasted: String): ThanksAddress {
        val address = read(pasted) ?: return ThanksAddress.Malformed
        return try {
            val response = http.get(LnurlForm.toUrl(address)!!) { timeout { requestTimeoutMillis = 12_000 } }
            val body = response.bodyAsText()
            val answer = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull()
            val payable = answer?.get("tag")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() } == "payRequest"
            when {
                payable -> LnurlEndpointInfo.parse(body).let { ThanksAddress.Works(address, it?.nostrPubkey?.takeIf { _ -> it.allowsNostr }) }
                response.status.value == 404 || answer?.get("status") != null -> ThanksAddress.NotFound
                else -> ThanksAddress.Unchecked(address)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            ThanksAddress.Unchecked(address)
        }
    }
}
