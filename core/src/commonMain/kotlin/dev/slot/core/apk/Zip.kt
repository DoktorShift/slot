package dev.slot.core.apk

import dev.slot.core.io.ByteSource
import dev.slot.core.io.Le
import dev.slot.core.io.inflate

class NotAnArchive(message: String) : IllegalArgumentException(message)

data class ZipEntry(val name: String, val method: Int, val compressedSize: Long, val size: Long, val headerOffset: Long)

/** Reads a ZIP through its central directory, the way Android does. */
class Zip private constructor(
    private val source: ByteSource,
    val entries: Map<String, ZipEntry>,
    val centralDirectoryOffset: Long,
) {
    operator fun contains(name: String) = name in entries

    /** The entry's bytes, or null when it is absent. [limit] guards against decompression bombs. */
    suspend fun read(name: String, limit: Int = 48 * 1024 * 1024): ByteArray? {
        val e = entries[name] ?: return null
        if (e.size > limit || e.compressedSize > limit) throw NotAnArchive("$name is too large to read")
        val header = Le(source.read(e.headerOffset, 30))
        if (header.left < 30 || header.i32() != 0x04034b50) throw NotAnArchive("$name has no local header")
        header.pos = 26
        val skip = 30 + header.u16() + header.u16()
        val data = source.read(e.headerOffset + skip, e.compressedSize.toInt())
        if (data.size.toLong() != e.compressedSize) throw NotAnArchive("$name is cut off")
        return when (e.method) {
            0 -> data
            8 -> inflate(data, e.size.toInt())
            else -> throw NotAnArchive("$name uses compression ${e.method}")
        }
    }

    companion object {
        private const val MAX_ENTRIES = 200_000

        suspend fun open(source: ByteSource): Zip {
            val tailSize = minOf(source.size, 65_557L).toInt()
            if (tailSize < 22) throw NotAnArchive("too small")
            val tailStart = source.size - tailSize
            val tail = source.read(tailStart, tailSize)
            var eocd = -1
            for (i in tail.size - 22 downTo 0) {
                if (Le(tail, i).i32() == 0x06054b50 && Le(tail, i + 20).u16() == tail.size - i - 22) {
                    eocd = i
                    break
                }
            }
            if (eocd < 0) throw NotAnArchive("no directory")
            val end = Le(tail, eocd + 10)
            val count = end.u16()
            val dirSize = end.u32()
            val dirOffset = end.u32()
            if (dirOffset + dirSize > source.size || dirSize > 64 * 1024 * 1024) throw NotAnArchive("directory out of range")
            val dir = Le(source.read(dirOffset, dirSize.toInt()))
            val entries = LinkedHashMap<String, ZipEntry>()
            while (dir.left >= 46 && entries.size < MAX_ENTRIES) {
                if (dir.i32() != 0x02014b50) break
                dir.pos += 6
                val method = dir.u16()
                dir.pos += 8
                val compressed = dir.u32()
                val size = dir.u32()
                val nameLen = dir.u16()
                val extraLen = dir.u16()
                val commentLen = dir.u16()
                dir.pos += 8
                val header = dir.u32()
                val name = dir.bytes(nameLen).decodeToString()
                dir.pos += extraLen + commentLen
                entries[name] = ZipEntry(name, method, compressed, size, header)
            }
            if (entries.isEmpty() && count > 0) throw NotAnArchive("directory is damaged")
            return Zip(source, entries, dirOffset)
        }
    }
}
