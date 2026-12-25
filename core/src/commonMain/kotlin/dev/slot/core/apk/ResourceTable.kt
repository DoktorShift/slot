package dev.slot.core.apk

import dev.slot.core.io.Le

/** A value of a resource in one configuration. */
data class ResourceValue(val type: Int, val data: Int, val string: String?, val language: String, val density: Int, val sdk: Int)

/** Resolves names, icons and colours by resource id. Works the same for APKs and bundles. */
fun interface Resources {
    fun values(id: Int): List<ResourceValue>

    /** Follows references and picks the default-language text. */
    fun text(id: Int, depth: Int = 0): String? {
        val vs = values(id)
        val v = vs.firstOrNull { it.language.isEmpty() } ?: vs.firstOrNull { it.language == "en" } ?: vs.firstOrNull() ?: return null
        return v.string ?: if (v.type == 1 && depth < 8) text(v.data, depth + 1) else null
    }

    /** File paths for a drawable or mipmap, largest first. */
    fun files(id: Int, depth: Int = 0): List<Pair<String, Int>> =
        values(id).flatMap { v ->
            when {
                v.string != null -> listOf(v.string to v.density)
                v.type == 1 && depth < 8 -> files(v.data, depth + 1)
                else -> emptyList()
            }
        }.sortedByDescending { if (it.second in 1..0xfff0) it.second else 0 }

    fun color(id: Int, depth: Int = 0): Int? {
        val v = values(id).firstOrNull() ?: return null
        return when {
            v.type in 0x1c..0x1f -> v.data
            v.type == 1 && depth < 8 -> color(v.data, depth + 1)
            else -> null
        }
    }
}

/** Reads resources.arsc just far enough to resolve an app's name and icon. */
class ResourceTable private constructor(
    private val b: ByteArray,
    private val strings: StringPool,
    private val types: Map<Int, List<TypeChunk>>,
) : Resources {
    private class TypeChunk(val pos: Int, val headerSize: Int, val flags: Int, val count: Int, val start: Int, val language: String, val density: Int, val sdk: Int)

    override fun values(id: Int): List<ResourceValue> {
        val entry = id and 0xffff
        return types[id ushr 16].orEmpty().mapNotNull { t ->
            val r = Le(b, t.pos + t.headerSize)
            val offset: Int = when {
                t.flags and 1 != 0 -> {
                    var found = -1
                    for (i in 0 until t.count) {
                        val idx = r.u16()
                        val off = r.u16() * 4
                        if (idx == entry) { found = off; break }
                    }
                    found
                }
                entry >= t.count -> -1
                t.flags and 2 != 0 -> { r.pos += entry * 2; r.u16().let { if (it == 0xffff) -1 else it * 4 } }
                else -> { r.pos += entry * 4; r.i32() }
            }
            if (offset < 0) return@mapNotNull null
            r.pos = t.pos + t.start + offset
            val first = r.u16()
            val flags = r.u16()
            if (flags and 8 != 0) {
                val vt = flags ushr 8
                val data = r.i32()
                return@mapNotNull ResourceValue(vt, data, if (vt == 3) strings[data] else null, t.language, t.density, t.sdk)
            }
            if (flags and 1 != 0) return@mapNotNull null
            r.pos += first - 4
            r.pos += 3
            val vt = r.u8()
            val data = r.i32()
            ResourceValue(vt, data, if (vt == 3) strings[data] else null, t.language, t.density, t.sdk)
        }
    }

    companion object {
        fun parse(b: ByteArray): ResourceTable {
            val r = Le(b)
            require(r.u16() == 0x0002) { "not a resource table" }
            var pos = r.u16()
            var pool: StringPool? = null
            val types = HashMap<Int, MutableList<TypeChunk>>()
            while (pos + 8 <= b.size) {
                r.pos = pos
                val type = r.u16()
                val hs = r.u16()
                val size = r.i32()
                if (size < 8 || pos + size > b.size) break
                if (type == 0x0001 && pool == null) pool = StringPool.parse(b, pos)
                if (type == 0x0200) readPackage(b, pos, hs, size, types)
                pos += size
            }
            return ResourceTable(b, requireNotNull(pool) { "resource table has no strings" }, types)
        }

        private fun readPackage(b: ByteArray, at: Int, headerSize: Int, size: Int, out: HashMap<Int, MutableList<TypeChunk>>) {
            val r = Le(b, at + 8)
            val pkg = r.i32() and 0xff
            var pos = at + headerSize
            while (pos + 8 <= at + size) {
                r.pos = pos
                val type = r.u16()
                val hs = r.u16()
                val chunk = r.i32()
                if (chunk < 8) break
                if (type == 0x0201) {
                    val typeId = r.u8()
                    val flags = r.u8()
                    r.u16()
                    val count = r.i32()
                    val start = r.i32()
                    val config = r.pos
                    val language = if (b[config + 8].toInt() == 0) "" else charArrayOf(b[config + 8].toInt().toChar(), b[config + 9].toInt().toChar()).concatToString()
                    val density = Le(b, config + 14).u16()
                    val sdk = Le(b, config + 24).u16()
                    out.getOrPut((pkg shl 8) or typeId) { mutableListOf() }.add(TypeChunk(pos, hs, flags, count, start, language, density, sdk))
                }
                pos += chunk
            }
        }
    }
}
