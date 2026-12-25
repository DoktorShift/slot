package dev.slot.core.net

import com.vitorpamplona.quartz.nipB7Blossom.BlossomAuthorizationEvent
import com.vitorpamplona.quartz.nipB7Blossom.BlossomServerUrl
import com.vitorpamplona.quartz.nipB7Blossom.BlossomUploadResult
import dev.slot.core.io.ByteSource
import dev.slot.core.io.toHex
import dev.slot.core.io.sha256
import dev.slot.core.platform.UploadRefused
import dev.slot.core.platform.Uploader
import io.ktor.client.HttpClient
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** The store's file server (Blossom). */
class Files(private val http: HttpClient, private val uploader: Uploader, private val config: StoreConfig) {
    private val answers = Json { ignoreUnknownKeys = true }

    fun url(sha256: String, mime: String) = "${config.files}/$sha256.${extension(mime)}"

    /**
     * Asks whether [auth]'s profile may upload, without sending anything.
     * True: welcome. False: the store doesn't know this publisher yet.
     */
    suspend fun mayUpload(auth: BlossomAuthorizationEvent, sha256: String, size: Long, mime: String): Boolean {
        val response = http.head("${config.files}/upload") {
            headers(auth, sha256, size, mime).forEach { (k, v) -> header(k, v) }
        }
        return when (response.status.value) {
            in 200..299 -> true
            403 -> false
            else -> throw UploadRefused(response.status.value, response.headers[BlossomServerUrl.REASON_HEADER].orEmpty())
        }
    }

    /** Uploads and checks that the server kept exactly these bytes. Returns the public address. */
    suspend fun upload(auth: BlossomAuthorizationEvent, file: ByteSource, sha256: String, mime: String, onProgress: (Long) -> Unit): String {
        val body = uploader.put("${config.files}/upload", headers(auth, sha256, file.size, mime) + mapOf(HttpHeaders.ContentType to mime, "Content-Digest" to sha256), file, onProgress)
        val kept = runCatching { answers.decodeFromString(BlossomUploadResult.serializer(), body) }.getOrNull()
        if (kept?.sha256 != sha256 || kept.size != file.size) throw UploadRefused(502, "the server stored a different file")
        return url(sha256, mime)
    }

    /** Puts a profile picture on the first public picture server that takes it. Null when none does. */
    suspend fun uploadPicture(auth: BlossomAuthorizationEvent, file: ByteSource, sha256: String, mime: String): String? {
        for (server in config.pictureServers) {
            try {
                val body = uploader.put("$server/upload", headers(auth, sha256, file.size, mime) + (HttpHeaders.ContentType to mime), file) {}
                val kept = answers.decodeFromString(BlossomUploadResult.serializer(), body)
                // Only the very same picture counts; some servers would hand back a changed one.
                if (kept.sha256 != sha256) continue
                return kept.url?.takeIf { it.startsWith("https://") || it.startsWith("http://localhost") } ?: "$server/$sha256.${extension(mime)}"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        return null
    }

    /** True when the public address serves a file of the expected size. */
    suspend fun isServed(url: String, size: Long): Boolean {
        val response = http.head(url)
        if (response.status.value !in 200..299) return false
        val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        return length == null || length == size
    }

    private fun headers(auth: BlossomAuthorizationEvent, sha256: String, size: Long, mime: String) = mapOf(
        HttpHeaders.Authorization to auth.toAuthorizationHeader(),
        BlossomServerUrl.X_SHA_256_HEADER to sha256,
        BlossomServerUrl.X_CONTENT_TYPE_HEADER to mime,
        BlossomServerUrl.X_CONTENT_LENGTH_HEADER to size.toString(),
    )

    companion object {
        /** A fixed, empty probe: the check for admission names a file but never sends one. */
        val probeHash: String = sha256("slot admission check".encodeToByteArray()).toHex()

        fun extension(mime: String) = when (mime) {
            Events.APK_MIME -> "apk"
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            else -> "bin"
        }
    }
}
