package dev.slot.core.io

actual class Sha256 {
    private val pure = PureSha256()
    actual fun update(data: ByteArray) = pure.update(data)
    actual fun digest(): ByteArray = pure.digest()
}

/** Browsers take a file as a whole, so nothing is gained by reading in parts. */
actual fun inflating(packed: ByteSource, size: Long): ByteSource = object : ByteSource {
    override val size = size
    override suspend fun read(offset: Long, length: Int): ByteArray {
        require(offset == 0L && length.toLong() == size) { "can only be read as a whole" }
        return pureInflate(packed.read(0, packed.size.toInt()), length).also { if (it.size != length) throw BadDeflate("data ends early") }
    }
}

actual fun inflate(data: ByteArray, expected: Int): ByteArray = pureInflate(data, expected)
