package dev.slot.core.apk

/** Protocol-buffer reader for the few messages inside an app bundle (.aab). */
class Proto(private val b: ByteArray, private var pos: Int = 0, private val end: Int = b.size) {
    class Field(val number: Int, val wire: Int, val varint: Long, val start: Int, val stop: Int)

    fun next(): Field? {
        if (pos >= end) return null
        val key = varint()
        val number = (key ushr 3).toInt()
        return when (val wire = (key and 7).toInt()) {
            0 -> Field(number, wire, varint(), 0, 0)
            1 -> fixed(number, wire, 8)
            2 -> {
                val len = varint().toInt()
                require(len >= 0 && len <= end - pos) { "damaged bundle data" }
                Field(number, wire, 0, pos, pos + len).also { pos += len }
            }
            5 -> fixed(number, wire, 4)
            else -> throw IllegalArgumentException("damaged bundle data")
        }
    }

    private fun fixed(number: Int, wire: Int, n: Int): Field {
        var v = 0L
        for (i in 0 until n) v = v or ((b[pos + i].toLong() and 0xff) shl (8 * i))
        pos += n
        return Field(number, wire, v, 0, 0)
    }

    private fun varint(): Long {
        var v = 0L
        var shift = 0
        while (true) {
            val x = b[pos++].toInt()
            v = v or ((x and 0x7f).toLong() shl shift)
            if (x and 0x80 == 0) return v
            shift += 7
            require(shift < 70) { "damaged bundle data" }
        }
    }

    fun message(f: Field) = Proto(b, f.start, f.stop)
    fun text(f: Field) = b.decodeToString(f.start, f.stop)
    fun fields(): List<Field> = generateSequence { next() }.toList()
}

/** A compiled value in a bundle, in the same terms as the binary format: a type code and 32 bits. */
data class ProtoItem(val type: Int, val data: Int, val string: String?, val file: String? = null) {
    companion object {
        fun parse(p: Proto): ProtoItem? {
            for (f in p.fields()) {
                val m = if (f.wire == 2) p.message(f) else continue
                when (f.number) {
                    1 -> {
                        var id = 0
                        var attribute = false
                        var dynamic = false
                        for (r in m.fields()) when (r.number) {
                            1 -> attribute = r.varint == 1L
                            2 -> id = r.varint.toInt()
                            5 -> dynamic = m.message(r).fields().any { it.number == 1 && it.varint != 0L }
                        }
                        return ProtoItem(if (attribute) (if (dynamic) 0x08 else 0x02) else (if (dynamic) 0x07 else 0x01), id, null)
                    }
                    2, 3, 4 -> return ProtoItem(3, 0, m.fields().firstOrNull { it.number == 1 }?.let(m::text).orEmpty())
                    5 -> {
                        val path = m.fields().firstOrNull { it.number == 1 }?.let(m::text).orEmpty()
                        return ProtoItem(3, 0, path, path)
                    }
                    6 -> return ProtoItem(0x12, 0, null)
                    7 -> {
                        val v = m.next() ?: return null
                        val n = v.varint.toInt()
                        return when (v.number) {
                            1 -> ProtoItem(0, 0, null)
                            2 -> ProtoItem(0, 1, null)
                            3 -> ProtoItem(0x04, n, null)
                            4, 13 -> ProtoItem(0x05, n, null)
                            5, 14 -> ProtoItem(0x06, n, null)
                            6 -> ProtoItem(0x10, n, null)
                            7 -> ProtoItem(0x11, n, null)
                            8 -> ProtoItem(0x12, if (n != 0) -1 else 0, null)
                            9 -> ProtoItem(0x1c, n, null)
                            10 -> ProtoItem(0x1d, n, null)
                            11 -> ProtoItem(0x1e, n, null)
                            12 -> ProtoItem(0x1f, n, null)
                            else -> null
                        }
                    }
                }
            }
            return null
        }
    }
}

object ProtoXml {
    fun parse(bytes: ByteArray): XmlElement = requireNotNull(node(Proto(bytes))) { "bundle manifest is empty" }

    private fun node(p: Proto): XmlElement? {
        val f = p.fields().firstOrNull { it.number == 1 } ?: return null
        val e = p.message(f)
        var name = ""
        val attrs = mutableListOf<XmlAttribute>()
        val children = mutableListOf<XmlElement>()
        for (x in e.fields()) when (x.number) {
            3 -> name = e.text(x)
            4 -> attrs += attribute(e.message(x))
            5 -> node(e.message(x))?.let(children::add)
        }
        return XmlElement(name, attrs).also { it.children += children }
    }

    private fun attribute(p: Proto): XmlAttribute {
        var name = ""
        var value = ""
        var id = 0
        var item: ProtoItem? = null
        for (f in p.fields()) when (f.number) {
            2 -> name = p.text(f)
            3 -> value = p.text(f)
            5 -> id = f.varint.toInt()
            6 -> item = ProtoItem.parse(p.message(f))
        }
        return XmlAttribute(name, id, item?.type ?: 3, item?.data ?: 0, item?.string ?: value.takeIf { item == null })
    }
}

/** Name and icon lookups in a bundle's resources.pb. */
class ProtoResources private constructor(private val entries: Map<Int, List<ResourceValue>>) : Resources {
    override fun values(id: Int) = entries[id].orEmpty()

    companion object {
        fun parse(bytes: ByteArray): ProtoResources {
            val out = HashMap<Int, List<ResourceValue>>()
            val table = Proto(bytes)
            for (pf in table.fields()) {
                if (pf.number != 2) continue
                val pkg = table.message(pf)
                val fields = pkg.fields()
                val pkgId = fields.firstOrNull { it.number == 1 }?.let { id(pkg.message(it)) } ?: 0x7f
                for (tf in fields.filter { it.number == 3 }) {
                    val type = pkg.message(tf)
                    val typeFields = type.fields()
                    val typeId = typeFields.firstOrNull { it.number == 1 }?.let { id(type.message(it)) } ?: continue
                    for (ef in typeFields.filter { it.number == 3 }) {
                        val entry = type.message(ef)
                        val ff = entry.fields()
                        val entryId = ff.firstOrNull { it.number == 1 }?.let { id(entry.message(it)) } ?: 0
                        out[(pkgId shl 24) or (typeId shl 16) or entryId] = ff.filter { it.number == 6 }.mapNotNull { configValue(entry.message(it)) }
                    }
                }
            }
            return ProtoResources(out)
        }

        private fun id(p: Proto) = p.fields().firstOrNull { it.number == 1 }?.varint?.toInt() ?: 0

        private fun configValue(p: Proto): ResourceValue? {
            var language = ""
            var density = 0
            var sdk = 0
            var item: ProtoItem? = null
            for (f in p.fields()) when (f.number) {
                1 -> {
                    val c = p.message(f)
                    for (x in c.fields()) when (x.number) {
                        3 -> language = c.text(x).take(2)
                        18 -> density = x.varint.toInt()
                        24 -> sdk = x.varint.toInt()
                    }
                }
                2 -> {
                    val v = p.message(f)
                    v.fields().firstOrNull { it.number == 4 }?.let { item = ProtoItem.parse(v.message(it)) }
                }
            }
            return item?.let { ResourceValue(it.type, it.data, it.string, language, density, sdk) }
        }
    }
}
