package dev.slot.core.apk

import dev.slot.core.io.ByteSource
import dev.slot.core.io.Le
import dev.slot.core.io.sha256
import dev.slot.core.io.toHex

/** The certificate an APK is signed with, and older certificates it was rotated from, oldest first. */
class ApkSignature(val certificate: ByteArray, val ancestors: List<ByteArray>) {
    val sha256: String = sha256(certificate).toHex()
    val ancestorHashes: List<String> = ancestors.map { sha256(it).toHex() }
}

/**
 * Finds who signed an APK. This reads the certificate; it does not prove the signature. The desktop
 * and Android builds verify the whole file with Android's own library before publishing.
 */
object SignatureReader {
    private const val V2 = 0x7109871a
    private const val V3 = -0xfac9740
    private const val V31 = 0x1b93ad61
    private const val LINEAGE = 0x3ba06f8c

    suspend fun read(source: ByteSource, zip: Zip): ApkSignature? {
        val blocks = signingBlock(source, zip.centralDirectoryOffset)
        for (id in listOf(V31, V3, V2)) {
            val block = blocks[id] ?: continue
            runCatching { signer(block, id != V2) }.getOrNull()?.let { return it }
        }
        val v1 = zip.entries.keys.firstOrNull { it.startsWith("META-INF/") && it.substringAfterLast('.').uppercase() in setOf("RSA", "DSA", "EC") }
        return v1?.let { name -> zip.read(name)?.let(::pkcs7Certificate)?.let { ApkSignature(it, emptyList()) } }
    }

    private suspend fun signingBlock(source: ByteSource, directory: Long): Map<Int, ByteArray> {
        if (directory < 32) return emptyMap()
        val footer = Le(source.read(directory - 24, 24))
        val size = footer.i64()
        if (footer.bytes(16).decodeToString() != "APK Sig Block 42" || size < 24 || size > directory - 8 || size > 32 * 1024 * 1024) return emptyMap()
        val r = Le(source.read(directory - size, (size - 24).toInt()))
        val out = HashMap<Int, ByteArray>()
        while (r.left >= 12) {
            val len = r.i64()
            if (len < 4 || len > r.left) break
            val id = r.i32()
            out[id] = r.bytes((len - 4).toInt())
        }
        return out
    }

    private fun Le.block(): Le = Le(bytes(i32()))

    private fun signer(block: ByteArray, v3: Boolean): ApkSignature {
        val signed = Le(block).block().block().block()
        signed.block()
        val certs = signed.block()
        val cert = certs.bytes(certs.i32())
        if (v3) signed.pos += 8
        val attributes = signed.block()
        var ancestors = emptyList<ByteArray>()
        while (attributes.left >= 8) {
            val a = attributes.block()
            if (a.i32() == LINEAGE) {
                a.i32()
                val chain = mutableListOf<ByteArray>()
                while (a.left > 4) {
                    val level = a.block()
                    val data = level.block()
                    chain += data.bytes(data.i32())
                }
                ancestors = chain.filterNot { it.contentEquals(cert) }
            }
        }
        return ApkSignature(cert, ancestors)
    }

    /** The first certificate inside a PKCS#7 SignedData, used by old APKs. */
    private fun pkcs7Certificate(p7: ByteArray): ByteArray? {
        val signed = Der(p7).sequence().apply { skip() }.enter(0xa0).sequence()
        while (signed.hasNext()) {
            val tag = signed.peekTag()
            if (tag == 0xa0) return signed.enter(0xa0).raw()
            signed.skip()
        }
        return null
    }
}

/** Minimal DER reader. */
class Der(private val b: ByteArray, private var pos: Int = 0, private val end: Int = b.size) {
    fun hasNext() = pos < end
    fun peekTag() = b[pos].toInt() and 0xff

    private fun header(): Pair<Int, Int> {
        var p = pos + 1
        var len = b[p++].toInt() and 0xff
        if (len and 0x80 != 0) {
            val n = len and 0x7f
            require(n in 1..4) { "unsupported length" }
            len = 0
            repeat(n) { len = (len shl 8) or (b[p++].toInt() and 0xff) }
        }
        require(len >= 0 && p + len <= end) { "length out of range" }
        return p to p + len
    }

    fun enter(tag: Int): Der {
        require(peekTag() == tag) { "expected tag $tag, found ${peekTag()}" }
        val (s, e) = header()
        pos = e
        return Der(b, s, e)
    }

    fun sequence() = enter(0x30)
    fun skip() { pos = header().second }
    fun raw(): ByteArray { val s = pos; skip(); return b.copyOfRange(s, pos) }
    fun content(): ByteArray { val (s, e) = header(); pos = e; return b.copyOfRange(s, e) }
}
