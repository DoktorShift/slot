package dev.slot.core.io

actual class Sha256 {
    private val pure = PureSha256()
    actual fun update(data: ByteArray) = pure.update(data)
    actual fun digest(): ByteArray = pure.digest()
}

actual fun inflate(data: ByteArray, expected: Int): ByteArray = pureInflate(data, expected)
