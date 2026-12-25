package dev.slot.core.apk

import dev.slot.core.io.Le

/** One XML attribute. [resId] is Android's fixed id for the attribute, [data] the typed value. */
data class XmlAttribute(val name: String, val resId: Int, val type: Int, val data: Int, val string: String?) {
    val int: Int? get() = if (type in 0x10..0x1f) data else string?.toIntOrNull()
    val bool: Boolean? get() = if (type == 0x12) data != 0 else string?.toBooleanStrictOrNull()
    val reference: Int? get() = if (type == 0x01 && data != 0) data else null
}

class XmlElement(val name: String, val attributes: List<XmlAttribute>) {
    val children = mutableListOf<XmlElement>()

    fun attr(resId: Int, name: String): XmlAttribute? =
        attributes.firstOrNull { it.resId == resId } ?: attributes.firstOrNull { it.resId == 0 && it.name == name }

    fun child(name: String): XmlElement? = children.firstOrNull { it.name == name }

    fun descendants(name: String): Sequence<XmlElement> = sequence {
        for (c in children) {
            if (c.name == name) yield(c)
            yieldAll(c.descendants(name))
        }
    }
}

/** Android's compiled XML, as used for AndroidManifest.xml. */
object BinaryXml {
    fun parse(bytes: ByteArray): XmlElement {
        val r = Le(bytes)
        require(r.u16() == 0x0003) { "not a compiled XML file" }
        val headerSize = r.u16()
        val total = r.i32().coerceAtMost(bytes.size)
        var pos = headerSize
        var strings: StringPool? = null
        var resIds = IntArray(0)
        val stack = ArrayDeque<XmlElement>()
        var root: XmlElement? = null
        while (pos + 8 <= total) {
            r.pos = pos
            val type = r.u16()
            val hs = r.u16()
            val size = r.i32()
            require(size >= 8 && pos + size <= bytes.size) { "damaged XML chunk" }
            when (type) {
                0x0001 -> strings = StringPool.parse(bytes, pos)
                0x0180 -> {
                    r.pos = pos + hs
                    resIds = IntArray((size - hs) / 4) { r.i32() }
                }
                0x0102 -> {
                    val pool = requireNotNull(strings) { "XML has no strings" }
                    r.pos = pos + hs + 4
                    val name = pool[r.i32()].orEmpty()
                    val attrStart = r.u16()
                    val attrSize = r.u16()
                    val attrCount = r.u16()
                    val attrs = (0 until attrCount).map { i ->
                        r.pos = pos + hs + attrStart + i * attrSize + 4
                        val nameIdx = r.i32()
                        val rawIdx = r.i32()
                        r.pos += 3
                        val vt = r.u8()
                        val data = r.i32()
                        XmlAttribute(
                            pool[nameIdx].orEmpty(), resIds.getOrElse(nameIdx) { 0 }, vt, data,
                            if (rawIdx >= 0) pool[rawIdx] else if (vt == 3) pool[data] else null,
                        )
                    }
                    val el = XmlElement(name, attrs)
                    stack.lastOrNull()?.children?.add(el)
                    if (root == null) root = el
                    stack.addLast(el)
                }
                0x0103 -> stack.removeLastOrNull()
            }
            pos += size
        }
        return requireNotNull(root) { "XML has no content" }
    }
}

class StringPool private constructor(private val b: ByteArray, private val offsets: IntArray, private val data: Int, private val utf8: Boolean) {
    operator fun get(i: Int): String? {
        if (i !in offsets.indices) return null
        val r = Le(b, data + offsets[i])
        return if (utf8) {
            if (r.u8() and 0x80 != 0) r.u8()
            var n = r.u8()
            if (n and 0x80 != 0) n = ((n and 0x7f) shl 8) or r.u8()
            b.decodeToString(r.pos, r.pos + n)
        } else {
            var n = r.u16()
            if (n and 0x8000 != 0) n = ((n and 0x7fff) shl 16) or r.u16()
            CharArray(n) { r.u16().toChar() }.concatToString()
        }
    }

    companion object {
        fun parse(b: ByteArray, at: Int): StringPool {
            val r = Le(b, at + 2)
            val hs = r.u16()
            r.i32()
            val count = r.i32()
            r.i32()
            val flags = r.i32()
            val start = r.i32()
            require(count >= 0 && count <= (b.size - at) / 4) { "damaged string pool" }
            r.pos = at + hs
            return StringPool(b, IntArray(count) { r.i32() }, at + start, flags and 0x100 != 0)
        }
    }
}
