package dev.slot.core.jvm

import dev.slot.core.io.ByteSource
import dev.slot.core.platform.UploadRefused
import dev.slot.core.platform.Uploader
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully

fun jvmHttpClient(): HttpClient = HttpClient(OkHttp) {
    install(WebSockets)
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 60_000
    }
    engine { config { followRedirects(true); retryOnConnectionFailure(true) } }
}

/** Streams a file from disk, so an app of any size needs almost no memory. */
class KtorUploader(private val http: HttpClient) : Uploader {
    override suspend fun put(url: String, headers: Map<String, String>, file: ByteSource, onProgress: (Long) -> Unit): String {
        val type = ContentType.parse(headers[HttpHeaders.ContentType] ?: "application/octet-stream")
        val response = http.put(url) {
            timeout { requestTimeoutMillis = 60 * 60 * 1000L; socketTimeoutMillis = 5 * 60_000 }
            headers.filterKeys { it != HttpHeaders.ContentType }.forEach { (k, v) -> header(k, v) }
            setBody(object : OutgoingContent.WriteChannelContent() {
                override val contentType = type
                override val contentLength = file.size

                override suspend fun writeTo(channel: ByteWriteChannel) {
                    var offset = 0L
                    while (offset < file.size) {
                        val chunk = file.read(offset, 128 * 1024)
                        check(chunk.isNotEmpty()) { "file ended early" }
                        channel.writeFully(chunk)
                        channel.flush()
                        offset += chunk.size
                        onProgress(offset)
                    }
                }
            })
        }
        if (response.status.value !in 200..299) throw UploadRefused(response.status.value, response.headers["X-Reason"] ?: response.bodyAsText().take(300))
        return response.bodyAsText()
    }
}
