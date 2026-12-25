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
