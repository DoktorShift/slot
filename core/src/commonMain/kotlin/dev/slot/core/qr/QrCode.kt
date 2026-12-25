package dev.slot.core.qr

/**
 * A QR code in byte mode, as defined in ISO/IEC 18004. Medium error correction, or the light one for long texts that are only shown on
 * a screen: nothing scratches it there, and larger squares help a camera far more.
 */
class QrCode private constructor(val size: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int) = dark[y * size + x]

    companion object {
        private class Level(val bits: Int, val perBlock: IntArray, val blocks: IntArray)
        private val LIGHT = Level(
            1, intArrayOf(7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30),
            intArrayOf(1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25),
        )
        private val MEDIUM = Level(
            0, intArrayOf(10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28),
            intArrayOf(1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49),
        )

        fun encode(text: String, light: Boolean = false): QrCode {
            val level = if (light) LIGHT else MEDIUM
            val data = text.encodeToByteArray()
            val version = (1..40).firstOrNull { capacity(it, level) * 8 >= 4 + (if (it < 10) 8 else 16) + data.size * 8 } ?: throw IllegalArgumentException("text is too long for a code")
            val bits = Bits()
            bits.add(4, 4)
            bits.add(data.size, if (version < 10) 8 else 16)
            data.forEach { bits.add(it.toInt() and 0xff, 8) }
            val capacity = capacity(version, level) * 8
            bits.add(0, minOf(4, capacity - bits.size))
            bits.add(0, (8 - bits.size % 8) % 8)
            var pad = 0xec
            while (bits.size < capacity) { bits.add(pad, 8); pad = pad xor 0xfd }
            return (0..7).map { build(version, interleave(version, level, bits.bytes()), it, level) }.minBy { it.penalty() }
        }

        private fun rawModules(v: Int): Int {
            var n = (16 * v + 128) * v + 64
            if (v >= 2) {
                val a = v / 7 + 2
                n -= (25 * a - 10) * a - 55
                if (v >= 7) n -= 36
            }
            return n
        }

        private fun capacity(v: Int, l: Level) = rawModules(v) / 8 - l.perBlock[v - 1] * l.blocks[v - 1]

        private fun interleave(v: Int, l: Level, data: ByteArray): ByteArray {
            val blocks = l.blocks[v - 1]
            val ecLen = l.perBlock[v - 1]
            val raw = rawModules(v) / 8
            val short = blocks - raw % blocks
            val shortLen = raw / blocks - ecLen
            val divisor = divisor(ecLen)
            var k = 0
            val parts = (0 until blocks).map { i ->
                val d = data.copyOfRange(k, k + shortLen + if (i < short) 0 else 1)
                k += d.size
                d to remainder(d, divisor)
            }
            val out = ArrayList<Byte>(raw)
            for (i in 0..shortLen) for ((d, _) in parts) if (i < d.size) out.add(d[i])
            for (i in 0 until ecLen) for ((_, e) in parts) out.add(e[i])
            return out.toByteArray()
        }

        private fun mul(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11d)
                z = z xor (((y ushr i) and 1) * x)
            }
            return z
        }

        private fun divisor(degree: Int): IntArray {
            val r = IntArray(degree).also { it[degree - 1] = 1 }
            var root = 1
            repeat(degree) {
                for (j in r.indices) {
                    r[j] = mul(r[j], root)
                    if (j + 1 < r.size) r[j] = r[j] xor r[j + 1]
                }
                root = mul(root, 2)
            }
            return r
        }

        private fun remainder(data: ByteArray, divisor: IntArray): ByteArray {
            val r = IntArray(divisor.size)
            for (b in data) {
                val f = (b.toInt() and 0xff) xor r[0]
                r.copyInto(r, 0, 1)
                r[r.size - 1] = 0
                for (i in r.indices) r[i] = r[i] xor mul(divisor[i], f)
            }
            return ByteArray(r.size) { r[it].toByte() }
        }

        private fun alignment(v: Int): IntArray {
            if (v == 1) return IntArray(0)
            val n = v / 7 + 2
            val step = (v * 8 + n * 3 + 5) / (n * 4 - 4) * 2
            val out = IntArray(n)
            out[0] = 6
            var pos = v * 4 + 10
            for (i in n - 1 downTo 1) { out[i] = pos; pos -= step }
            return out
        }

        private fun build(v: Int, data: ByteArray, mask: Int, l: Level): QrCode {
            val n = v * 4 + 17
            val m = BooleanArray(n * n)
            val fixed = BooleanArray(n * n)
            fun set(x: Int, y: Int, on: Boolean) { m[y * n + x] = on; fixed[y * n + x] = true }
            for (i in 0 until n) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
            for ((cx, cy) in listOf(3 to 3, n - 4 to 3, 3 to n - 4)) for (dy in -4..4) for (dx in -4..4) {
                val d = maxOf(if (dx < 0) -dx else dx, if (dy < 0) -dy else dy)
                val x = cx + dx
                val y = cy + dy
                if (x in 0 until n && y in 0 until n) set(x, y, d != 2 && d != 4)
            }
            val al = alignment(v)
            for (i in al.indices) for (j in al.indices) {
                if (i == 0 && j == 0 || i == 0 && j == al.size - 1 || i == al.size - 1 && j == 0) continue
                for (dy in -2..2) for (dx in -2..2) set(al[i] + dx, al[j] + dy, maxOf(if (dx < 0) -dx else dx, if (dy < 0) -dy else dy) != 1)
            }
            val kind = (l.bits shl 3) or mask
            var rem = kind
            repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
            val format = ((kind shl 10) or rem) xor 0x5412
            fun f(i: Int) = (format ushr i) and 1 != 0
            for (i in 0..5) set(8, i, f(i))
            set(8, 7, f(6)); set(8, 8, f(7)); set(7, 8, f(8))
            for (i in 9..14) set(14 - i, 8, f(i))
            for (i in 0..7) set(n - 1 - i, 8, f(i))
            for (i in 8..14) set(8, n - 15 + i, f(i))
            set(8, n - 8, true)
            if (v >= 7) {
                var r = v
                repeat(12) { r = (r shl 1) xor ((r ushr 11) * 0x1f25) }
                val info = (v shl 12) or r
                for (i in 0..17) {
                    val on = (info ushr i) and 1 != 0
                    set(n - 11 + i % 3, i / 3, on)
                    set(i / 3, n - 11 + i % 3, on)
                }
            }
            var i = 0
            var right = n - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (vert in 0 until n) for (j in 0..1) {
                    val x = right - j
                    val y = if ((right + 1) and 2 == 0) n - 1 - vert else vert
                    if (!fixed[y * n + x] && i < data.size * 8) {
                        m[y * n + x] = (data[i ushr 3].toInt() ushr (7 - (i and 7))) and 1 != 0
                        i++
                    }
                }
                right -= 2
            }
            for (y in 0 until n) for (x in 0 until n) if (!fixed[y * n + x]) {
                val flip = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                }
                if (flip) m[y * n + x] = !m[y * n + x]
            }
            return QrCode(n, m)
        }
    }

    /** Prefers patterns that cameras read easily. */
    private fun penalty(): Int {
        var p = 0
        for (pass in 0..1) for (a in 0 until size) {
            var run = 0
            var last = false
            var window = 0
            for (b in 0 until size) {
                val on = if (pass == 0) this[b, a] else this[a, b]
                if (b > 0 && on == last) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else { run = 1; last = on }
                window = ((window shl 1) or (if (on) 1 else 0)) and 0x7ff
                if (b >= 10 && (window == 0x5d0 || window == 0x05d)) p += 40
            }
        }
        for (y in 0 until size - 1) for (x in 0 until size - 1) if (this[x, y] == this[x + 1, y] && this[x, y] == this[x, y + 1] && this[x, y] == this[x + 1, y + 1]) p += 3
        val share = dark.count { it } * 20 - size * size * 10
        p += (if (share < 0) -share else share) / (size * size) * 10
        return p
    }

    private class Bits {
        private val b = ArrayList<Boolean>()
        val size get() = b.size
        fun add(v: Int, n: Int) { for (i in n - 1 downTo 0) b.add((v ushr i) and 1 != 0) }
        fun bytes() = ByteArray(b.size / 8) { i -> (0..7).fold(0) { a, j -> (a shl 1) or if (b[i * 8 + j]) 1 else 0 }.toByte() }
    }
}
