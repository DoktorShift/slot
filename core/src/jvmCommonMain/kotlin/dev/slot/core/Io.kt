package dev.slot.core.io

import java.security.MessageDigest
import java.util.zip.DataFormatException
import java.util.zip.Inflater

actual class Sha256 {
    private val md = MessageDigest.getInstance("SHA-256")
    actual fun update(data: ByteArray) = md.update(data)
    actual fun digest(): ByteArray = md.digest()
}

actual fun inflate(data: ByteArray, expected: Int): ByteArray {
    val inflater = Inflater(true)
    try {
        inflater.setInput(data)
        val out = ByteArray(expected)
        var n = 0
        while (n < expected && !inflater.finished()) {
            val k = inflater.inflate(out, n, expected - n)
            if (k == 0 && (inflater.needsInput() || inflater.needsDictionary())) throw BadDeflate("data ends early")
            n += k
        }
        return if (n == expected) out else out.copyOf(n)
    } catch (e: DataFormatException) {
        throw BadDeflate(e.message ?: "damaged")
    } finally {
        inflater.end()
    }
}

actual fun inflating(packed: ByteSource, size: Long): ByteSource = object : ByteSource {
    override val size = size
    private val inflater = Inflater(true)
    private var at = 0L
    private var taken = 0L

    override suspend fun read(offset: Long, length: Int): ByteArray {
        require(offset == at) { "can only be read from beginning to end" }
        val out = ByteArray(minOf(length.toLong(), size - at).toInt())
        var n = 0
        try {
            while (n < out.size) {
                val k = inflater.inflate(out, n, out.size - n)
                n += k
                if (k > 0) continue
                if (inflater.finished() || inflater.needsDictionary()) throw BadDeflate("data ends early")
                val more = packed.read(taken, 1 shl 16)
                if (more.isEmpty()) throw BadDeflate("data ends early")
                taken += more.size
                inflater.setInput(more)
            }
        } catch (e: DataFormatException) {
            throw BadDeflate(e.message ?: "damaged data")
        }
        at += n
        if (at == size) inflater.end()
        return out
    }
}
