package dev.slot.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use

actual fun decodePicture(bytes: ByteArray, most: Long): ImageBitmap? = runCatching {
    // The codec only reads the first bytes, where the size stands.
    val fits = Data.makeFromBytes(bytes).use { data -> Codec.makeFromData(data).use { it.width.toLong() * it.height in 1..most } }
    if (fits) Image.makeFromEncoded(bytes).toComposeImageBitmap() else null
}.getOrNull()

actual fun encodePicture(image: ImageBitmap, format: PictureFormat, quality: Int): ByteArray {
    val kind = when (format) { PictureFormat.Png -> EncodedImageFormat.PNG; PictureFormat.Jpeg -> EncodedImageFormat.JPEG }
    return Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(kind, quality)?.bytes ?: error("picture can't be encoded")
}
