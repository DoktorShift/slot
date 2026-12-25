package dev.slot.core.io

/** Incremental SHA-256. JVM and Android use the platform's; the browser build uses plain Kotlin. */
expect class Sha256() {
    fun update(data: ByteArray)
    fun digest(): ByteArray
}

fun sha256(data: ByteArray): ByteArray = Sha256().apply { update(data) }.digest()

/** Incremental SHA-256 in plain Kotlin. */
class PureSha256 {
    private val h = intArrayOf(
        0x6a09e667, -0x4498517b, 0x3c6ef372, -0x5ab00ac6, 0x510e527f, -0x64fa9774, 0x1f83d9ab, 0x5be0cd19,
    )
    private val w = IntArray(64)
    private val block = ByteArray(64)
    private var filled = 0
    private var total = 0L

    fun update(data: ByteArray) {
        total += data.size
        var i = 0
        if (filled > 0) {
            val n = minOf(64 - filled, data.size)
            data.copyInto(block, filled, 0, n)
            filled += n
            i = n
            if (filled < 64) return
            compress(block, 0)
            filled = 0
        }
        while (i + 64 <= data.size) {
            compress(data, i)
            i += 64
        }
        data.copyInto(block, 0, i, data.size)
        filled = data.size - i
    }

    fun digest(): ByteArray {
        val bits = total * 8
        val pad = ByteArray((if (filled < 56) 56 - filled else 120 - filled) + 8)
        pad[0] = 0x80.toByte()
        for (i in 0 until 8) pad[pad.size - 1 - i] = (bits ushr (8 * i)).toByte()
        update(pad)
        return ByteArray(32) { (h[it / 4] ushr (24 - 8 * (it % 4))).toByte() }
    }

    private fun compress(p: ByteArray, off: Int) {
        for (i in 0 until 16) {
            val j = off + i * 4
            w[i] = (p[j].toInt() and 0xff shl 24) or (p[j + 1].toInt() and 0xff shl 16) or
                (p[j + 2].toInt() and 0xff shl 8) or (p[j + 3].toInt() and 0xff)
        }
        for (i in 16 until 64) {
            val a = w[i - 15]
            val b = w[i - 2]
            w[i] = w[i - 16] + (a.rotateRight(7) xor a.rotateRight(18) xor (a ushr 3)) +
                w[i - 7] + (b.rotateRight(17) xor b.rotateRight(19) xor (b ushr 10))
        }
        var a = h[0]; var b = h[1]; var c = h[2]; var d = h[3]
        var e = h[4]; var f = h[5]; var g = h[6]; var k = h[7]
        for (i in 0 until 64) {
            val t1 = k + (e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)) + ((e and f) xor (e.inv() and g)) + K[i] + w[i]
            val t2 = (a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)) + ((a and b) xor (a and c) xor (b and c))
            k = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e; h[5] += f; h[6] += g; h[7] += k
    }

    private companion object {
        val K = (
            "428a2f9871374491b5c0fbcfe9b5dba53956c25b59f111f1923f82a4ab1c5ed5d807aa9812835b01243185be550c7dc372be5d7480deb1fe9bdc06a7c19bf174" +
                "e49b69c1efbe47860fc19dc6240ca1cc2de92c6f4a7484aa5cb0a9dc76f988da983e5152a831c66db00327c8bf597fc7c6e00bf3d5a7914706ca635114292967" +
                "27b70a852e1b21384d2c6dfc53380d13650a7354766a0abb81c2c92e92722c85a2bfe8a1a81a664bc24b8b70c76c51a3d192e819d6990624f40e3585106aa070" +
                "19a4c1161e376c082748774c34b0bcb5391c0cb34ed8aa4a5b9cca4f682e6ff3748f82ee78a5636f84c878148cc7020890befffaa4506cebbef9a3f7c67178f2"
        ).chunked(8).map { it.toLong(16).toInt() }.toIntArray()
    }
}
