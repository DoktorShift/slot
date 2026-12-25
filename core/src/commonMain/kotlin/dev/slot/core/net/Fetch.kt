package dev.slot.core.net

import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray

/**
 * Something small from an address that a stranger chose. Stops reading at [limit] bytes, whatever the server announces, and gives up when
 * it dawdles. Null when there is nothing usable.
 */
suspend fun HttpClient.fetch(url: String, limit: Int, patienceMs: Long = 20_000): ByteArray? = withTimeoutOrNull(patienceMs) {
    prepareGet(url).execute { answer ->
        val body = answer.bodyAsChannel()
        val told = answer.contentLength() ?: 0
        val bytes = if (!answer.status.isSuccess() || told > limit) null else body.readRemaining(limit + 1L).readByteArray().takeIf { it.size <= limit }
        if (bytes == null) body.cancel()
        bytes
    }
}
