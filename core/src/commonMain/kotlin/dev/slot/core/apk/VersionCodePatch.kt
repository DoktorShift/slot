package dev.slot.core.apk

import dev.slot.core.io.Le

/** Changes the build number inside a compiled manifest in place. The size stays the same. */
object VersionCodePatch {
    fun apply(manifest: ByteArray, versionCode: Long): ByteArray {
        val out = manifest.copyOf()
        val r = Le(out)
        r.pos = 2
        var pos = r.u16()
        var resIds = IntArray(0)
        while (pos + 8 <= out.size) {
            r.pos = pos
            val type = r.u16()
            val header = r.u16()
            val size = r.i32()
            require(size >= 8) { "damaged manifest" }
            if (type == 0x0180) {
                r.pos = pos + header
                resIds = IntArray((size - header) / 4) { r.i32() }
            }
            if (type == 0x0102) {
                r.pos = pos + header + 8
                val start = r.u16()
                val each = r.u16()
                val count = r.u16()
                var done = false
                for (i in 0 until count) {
                    val at = pos + header + start + i * each
                    r.pos = at + 4
                    val id = resIds.getOrElse(r.i32()) { 0 }
                    if (id == 0x0101021b || id == 0x01010576) {
                        val value = if (id == 0x0101021b) versionCode.toInt() else (versionCode ushr 32).toInt()
                        put(out, at + 8, -1)
                        out[at + 15] = 0x10
                        put(out, at + 16, value)
                        done = done || id == 0x0101021b
                    }
                }
                require(done) { "manifest has no build number" }
                return out
            }
            pos += size
        }
        error("manifest has no content")
    }

    private fun put(b: ByteArray, at: Int, v: Int) {
        for (i in 0 until 4) b[at + i] = (v ushr (8 * i)).toByte()
    }
}
