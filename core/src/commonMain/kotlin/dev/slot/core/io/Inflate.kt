package dev.slot.core.io

/** Raw DEFLATE decompression (RFC 1951). [expected] is the declared output size and a hard limit. */
expect fun inflate(data: ByteArray, expected: Int): ByteArray

/** Decompresses [packed] while it is read, so that a large app doesn't have to fit into memory. Can only be read from beginning to end. */
expect fun inflating(packed: ByteSource, size: Long): ByteSource

class BadDeflate(message: String) : IllegalArgumentException(message)

/** Plain Kotlin DEFLATE for the browser build. */
fun pureInflate(src: ByteArray, expected: Int): ByteArray {
    val out = ByteArray(expected)
    var outPos = 0
    var pos = 0
    var bitBuf = 0
    var bitCount = 0

    fun bits(n: Int): Int {
        while (bitCount < n) {
            if (pos >= src.size) throw BadDeflate("data ends early")
            bitBuf = bitBuf or ((src[pos++].toInt() and 0xff) shl bitCount)
            bitCount += 8
        }
        val v = bitBuf and ((1 shl n) - 1)
        bitBuf = bitBuf ushr n
        bitCount -= n
        return v
    }

    class Huffman(lengths: IntArray) {
        val count = IntArray(16)
        val symbol = IntArray(lengths.size)

        init {
            for (l in lengths) count[l]++
            count[0] = 0
            val offs = IntArray(16)
            for (i in 1 until 15) offs[i + 1] = offs[i] + count[i]
            for (s in lengths.indices) if (lengths[s] != 0) symbol[offs[lengths[s]]++] = s
        }
    }

    fun decode(h: Huffman): Int {
        var code = 0
        var first = 0
        var index = 0
        for (len in 1..15) {
            code = code or bits(1)
            val c = h.count[len]
            if (code - first < c) return h.symbol[index + (code - first)]
            index += c
            first = (first + c) shl 1
            code = code shl 1
        }
        throw BadDeflate("invalid code")
    }

    fun codes(lit: Huffman, dist: Huffman) {
        while (true) {
            var s = decode(lit)
            when {
                s < 256 -> {
                    if (outPos >= expected) throw BadDeflate("more data than declared")
                    out[outPos++] = s.toByte()
                }
                s == 256 -> return
                else -> {
                    s -= 257
                    if (s >= 29) throw BadDeflate("invalid length")
                    val len = LENGTH_BASE[s] + bits(LENGTH_EXTRA[s])
                    val d = decode(dist)
                    if (d >= 30) throw BadDeflate("invalid distance")
                    val back = DIST_BASE[d] + bits(DIST_EXTRA[d])
                    if (back > outPos || outPos + len > expected) throw BadDeflate("reference out of range")
                    repeat(len) {
                        out[outPos] = out[outPos - back]
                        outPos++
                    }
                }
            }
        }
    }

    var last: Boolean
    do {
        last = bits(1) == 1
        when (bits(2)) {
            0 -> {
                bitBuf = 0
                bitCount = 0
                if (pos + 4 > src.size) throw BadDeflate("data ends early")
                val len = (src[pos].toInt() and 0xff) or ((src[pos + 1].toInt() and 0xff) shl 8)
                pos += 4
                if (pos + len > src.size || outPos + len > expected) throw BadDeflate("stored block out of range")
                src.copyInto(out, outPos, pos, pos + len)
                pos += len
                outPos += len
            }
            1 -> codes(
                Huffman(IntArray(288) { if (it < 144) 8 else if (it < 256) 9 else if (it < 280) 7 else 8 }),
                Huffman(IntArray(30) { 5 }),
            )
            2 -> {
                val nLen = bits(5) + 257
                val nDist = bits(5) + 1
                val nCode = bits(4) + 4
                val lengths = IntArray(320)
                for (i in 0 until nCode) lengths[CODE_ORDER[i]] = bits(3)
                val lenCode = Huffman(lengths.copyOf(19))
                lengths.fill(0)
                var i = 0
                while (i < nLen + nDist) {
                    val s = decode(lenCode)
                    if (s < 16) {
                        lengths[i++] = s
                    } else {
                        val value = if (s == 16) lengths[if (i == 0) throw BadDeflate("no previous length") else i - 1] else 0
                        val n = if (s == 16) 3 + bits(2) else if (s == 17) 3 + bits(3) else 11 + bits(7)
                        if (i + n > nLen + nDist) throw BadDeflate("too many lengths")
                        repeat(n) { lengths[i++] = value }
                    }
                }
                codes(Huffman(lengths.copyOfRange(0, nLen)), Huffman(lengths.copyOfRange(nLen, nLen + nDist)))
            }
            else -> throw BadDeflate("invalid block type")
        }
    } while (!last)
    return if (outPos == expected) out else out.copyOf(outPos)
}

private val LENGTH_BASE = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
private val LENGTH_EXTRA = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
private val DIST_BASE = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
private val DIST_EXTRA = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
private val CODE_ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
