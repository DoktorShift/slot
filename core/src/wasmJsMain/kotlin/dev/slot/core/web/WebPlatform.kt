@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.slot.core.web

import dev.slot.core.io.ByteSource
import dev.slot.core.model.Access
import dev.slot.core.platform.DeviceSigner
import dev.slot.core.platform.PickedFile
import dev.slot.core.platform.Platform
import dev.slot.core.platform.Storage
import dev.slot.core.platform.UploadRefused
import dev.slot.core.platform.Uploader
import dev.slot.core.platform.Vault
import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.toByteArray
import org.khronos.webgl.toInt8Array
import org.w3c.files.Blob
import org.w3c.files.File
import kotlin.js.Promise

private fun slice(blob: Blob, from: Double, to: Double): Promise<ArrayBuffer> = js("blob.slice(from, to).arrayBuffer()")
private fun blobSize(blob: Blob): Double = js("blob.size")
private fun toBlob(bytes: Int8Array): Blob = js("new Blob([bytes])")

class BlobSource(val blob: Blob) : ByteSource {
    override val size: Long = blobSize(blob).toLong()
    override suspend fun read(offset: Long, length: Int): ByteArray =
        Int8Array(slice(blob, offset.toDouble(), minOf(size, offset + length).toDouble()).await()).toByteArray()
}

class WebFile(private val file: File) : PickedFile, ByteSource by BlobSource(file) {
    override val name: String get() = file.name
    val blob: Blob get() = file
}

// A small IndexedDB store. Blobs stay on disk; only their handles are in memory.
@JsFun(
    """() => {
  if (!globalThis.slotDb) globalThis.slotDb = new Promise((ok, no) => {
    const r = indexedDB.open('slot', 1);
    r.onupgradeneeded = () => { r.result.createObjectStore('files'); r.result.createObjectStore('vault'); };
    r.onsuccess = () => ok(r.result);
    r.onerror = () => no(r.error);
  });
}""",
)
private external fun openDb()

private fun dbGet(store: String, key: String): Promise<JsAny?> =
    js("globalThis.slotDb.then(d => new Promise((ok, no) => { const r = d.transaction(store).objectStore(store).get(key); r.onsuccess = () => ok(r.result === undefined ? null : r.result); r.onerror = () => no(r.error); }))")
private fun dbPut(store: String, key: String, value: JsAny): Promise<JsAny?> =
    js("globalThis.slotDb.then(d => new Promise((ok, no) => { const t = d.transaction(store, 'readwrite'); t.objectStore(store).put(value, key); t.oncomplete = () => ok(null); t.onerror = () => no(t.error); t.onabort = () => no(t.error); }))")
private fun dbDelete(store: String, key: String): Promise<JsAny?> =
    js("globalThis.slotDb.then(d => new Promise((ok, no) => { const t = d.transaction(store, 'readwrite'); t.objectStore(store).delete(key); t.oncomplete = () => ok(null); t.onerror = () => no(t.error); }))")
private fun dbKeys(store: String): Promise<JsAny?> =
    js("globalThis.slotDb.then(d => new Promise((ok, no) => { const r = d.transaction(store).objectStore(store).getAllKeys(); r.onsuccess = () => ok(r.result.join('\\n')); r.onerror = () => no(r.error); }))")
private fun persist(): Promise<JsAny?> = js("(navigator.storage && navigator.storage.persist) ? navigator.storage.persist().catch(() => null) : Promise.resolve(null)")

private class WebStorage : Storage {
    override suspend fun readText(name: String) = open(name)?.let { it.read(0, it.size.toInt()).decodeToString() }
    override suspend fun writeText(name: String, text: String) = write(name, text.encodeToByteArray())
    override suspend fun write(name: String, bytes: ByteArray) { dbPut("files", name, toBlob(bytes.toInt8Array())).await<JsAny?>() }

    override suspend fun import(name: String, source: ByteSource, onProgress: (Long) -> Unit) {
        val blob = when (source) {
            is WebFile -> source.blob
            is BlobSource -> source.blob
            else -> toBlob(source.read(0, source.size.toInt()).toInt8Array())
        }
        dbPut("files", name, blob).await<JsAny?>()
        onProgress(source.size)
    }

    override suspend fun open(name: String): ByteSource? = dbGet("files", name).await<JsAny?>()?.let { BlobSource(it.unsafeCast<Blob>()) }
    override suspend fun delete(name: String) { dbDelete("files", name).await<JsAny?>() }
    override suspend fun list(): List<String> = dbKeys("files").await<JsAny?>().toString().split('\n').filter { it.isNotEmpty() }
}

// The browser creates the vault's key and never hands it out, not even to this page.
@JsFun(
    """() => {
  if (!globalThis.slotKey) globalThis.slotKey = globalThis.slotDb.then(d => new Promise((ok, no) => {
    const r = d.transaction('vault').objectStore('vault').get('#key');
    r.onsuccess = () => ok(r.result); r.onerror = () => no(r.error);
  }).then(k => k || crypto.subtle.generateKey({name: 'AES-GCM', length: 256}, false, ['encrypt', 'decrypt']).then(n => new Promise((ok, no) => {
    const t = d.transaction('vault', 'readwrite'); t.objectStore('vault').put(n, '#key');
    t.oncomplete = () => ok(n); t.onerror = () => no(t.error);
  }))));
}""",
)
private external fun openKey()

private fun seal(id: String, data: Int8Array): Promise<JsAny?> =
    js("globalThis.slotKey.then(k => { const iv = crypto.getRandomValues(new Uint8Array(12)); return crypto.subtle.encrypt({name: 'AES-GCM', iv, additionalData: new TextEncoder().encode(id)}, k, data).then(c => ({iv, c})); })")
private fun unseal(id: String, box: JsAny): Promise<ArrayBuffer> =
    js("globalThis.slotKey.then(k => crypto.subtle.decrypt({name: 'AES-GCM', iv: box.iv, additionalData: new TextEncoder().encode(id)}, k, box.c))")

private class WebVault : Vault {
    override val systemProtected = true
    override suspend fun get(id: String): ByteArray? = dbGet("vault", id).await<JsAny?>()?.let { Int8Array(unseal(id, it).await()).toByteArray() }
    override suspend fun put(id: String, secret: ByteArray) {
        // Asks the browser not to clear slot's data when space runs low.
        persist().await<JsAny?>()
        dbPut("vault", id, seal(id, secret.toInt8Array()).await<JsAny?>()!!).await<JsAny?>()
    }
    override suspend fun remove(id: String) { dbDelete("vault", id).await<JsAny?>() }
}

private fun send(url: String, headers: String, body: Blob, onProgress: (Double) -> Unit): Promise<JsString> = js(
    """new Promise((ok) => {
      const x = new XMLHttpRequest();
      x.open('PUT', url);
      for (const line of headers.split('\n')) { const i = line.indexOf(':'); x.setRequestHeader(line.slice(0, i), line.slice(i + 1)); }
      x.upload.onprogress = e => onProgress(e.loaded);
      x.onload = () => ok(x.status + '\n' + (x.getResponseHeader('X-Reason') || '') + '\n' + x.responseText);
      x.onerror = () => ok('0\n\n');
      x.send(body);
    })""",
)

private class NetworkError : Exception("NetworkError")

private class WebUploader : Uploader {
    override suspend fun put(url: String, headers: Map<String, String>, file: ByteSource, onProgress: (Long) -> Unit): String {
        val blob = (file as? BlobSource)?.blob ?: toBlob(file.read(0, file.size.toInt()).toInt8Array())
        val answer = send(url, headers.entries.joinToString("\n") { "${it.key}:${it.value}" }, blob) { onProgress(it.toLong()) }.await<JsString>().toString()
        val (status, reason, body) = answer.split('\n', limit = 3)
        if (status == "0") throw NetworkError()
        if (status.toInt() !in 200..299) throw UploadRefused(status.toInt(), reason.ifEmpty { body.take(300) })
        return body
    }
}

private fun hasExtension(): Boolean = js("typeof window.nostr === 'object' && window.nostr !== null")
private fun extensionKey(): Promise<JsString> = js("window.nostr.getPublicKey()")
private fun extensionSign(event: String): Promise<JsString?> =
    js("(() => { const { created_at, kind, tags, content } = JSON.parse(event); const e = { created_at, kind, tags, content }; return window.nostr.signEvent({...e}).then(s => JSON.stringify({...e, ...s}), () => null); })()")

private object ExtensionSigner : DeviceSigner {
    override val access: Access = Access.Browser
    override suspend fun available(): Boolean {
        // Extensions announce themselves shortly after the page loads.
        repeat(20) { if (hasExtension()) return true; delay(100) }
        return false
    }
    override suspend fun publicKey(): String = extensionKey().await<JsString>().toString()
    override suspend fun sign(eventJson: String, publicKey: String, access: Access): String? = extensionSign(eventJson).await<JsString?>()?.toString()
}

private fun nowMs(): Double = js("Date.now()")

/** slot in the browser. It never holds an app's signing key, so [sealer] is absent. */
class WebPlatform : Platform {
    init {
        openDb()
        openKey()
    }

    override val name = "web"
    override val storage: Storage = WebStorage()
    override val vault: Vault = WebVault()
    override val sealer = null
    override val uploader: Uploader = WebUploader()
    override val http = HttpClient(Js) { install(WebSockets) }
    override val deviceSigner: DeviceSigner = ExtensionSigner
    override fun now() = (nowMs() / 1000).toLong()
}
