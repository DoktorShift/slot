package dev.slot.core.io

/** Random access to bytes that may be far larger than memory: a file, a browser Blob, or an array. */
interface ByteSource {
    val size: Long

    /** Reads up to [length] bytes at [offset]. Shorter only when the source ends. */
    suspend fun read(offset: Long, length: Int): ByteArray
}

class MemorySource(private val bytes: ByteArray) : ByteSource {
    override val size: Long get() = bytes.size.toLong()

    override suspend fun read(offset: Long, length: Int): ByteArray {
        if (offset >= bytes.size) return ByteArray(0)
        val end = minOf(bytes.size.toLong(), offset + length).toInt()
        return bytes.copyOfRange(offset.toInt(), end)
    }
}

/** A part of a larger source. */
class Slice(private val whole: ByteSource, private val start: Long, override val size: Long) : ByteSource {
    init { require(start >= 0 && size >= 0 && start + size <= whole.size) { "part lies outside" } }

    override suspend fun read(offset: Long, length: Int): ByteArray =
        if (offset >= size) ByteArray(0) else whole.read(start + offset, minOf(length.toLong(), size - offset).toInt())
}

suspend fun ByteSource.readAll(limit: Long = 64L * 1024 * 1024): ByteArray {
    require(size <= limit) { "source of $size bytes is over the $limit byte limit" }
    return read(0, size.toInt())
}

/** SHA-256 of the whole source as lowercase hex, read in chunks. */
suspend fun ByteSource.sha256(onProgress: (Long) -> Unit = {}): String {
    val digest = Sha256()
    var offset = 0L
    while (offset < size) {
        val chunk = read(offset, 1 shl 20)
        check(chunk.isNotEmpty()) { "source ended early" }
        digest.update(chunk)
        offset += chunk.size
        onProgress(offset)
    }
    return digest.digest().toHex()
}

private const val HEX = "0123456789abcdef"

fun ByteArray.toHex(): String {
    val out = CharArray(size * 2)
    for (i in indices) {
        val b = this[i].toInt() and 0xff
        out[i * 2] = HEX[b shr 4]
        out[i * 2 + 1] = HEX[b and 15]
    }
    return out.concatToString()
}

fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "odd hex length" }
    return ByteArray(length / 2) { ((this[it * 2].digitToInt(16) shl 4) or this[it * 2 + 1].digitToInt(16)).toByte() }
}

/** Little-endian reader over an array. Every read is bounds-checked by the array itself. */
class Le(val b: ByteArray, var pos: Int = 0) {
    fun u8(): Int = b[pos++].toInt() and 0xff
    fun u16(): Int = u8() or (u8() shl 8)
    fun i32(): Int = u16() or (u16() shl 16)
    fun u32(): Long = i32().toLong() and 0xffffffffL
    fun i64(): Long = u32() or (u32() shl 32)
    fun bytes(n: Int): ByteArray {
        require(n >= 0 && n <= b.size - pos) { "read of $n bytes past the end" }
        return b.copyOfRange(pos, pos + n).also { pos += n }
    }
    val left: Int get() = b.size - pos
}
