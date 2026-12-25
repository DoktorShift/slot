package dev.slot.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

actual fun decodePicture(bytes: ByteArray): ImageBitmap? = runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

actual fun encodePicture(image: ImageBitmap, format: PictureFormat, quality: Int): ByteArray {
    val kind = when (format) { PictureFormat.Png -> EncodedImageFormat.PNG; PictureFormat.Jpeg -> EncodedImageFormat.JPEG }
    return Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(kind, quality)?.bytes ?: error("picture can't be encoded")
}
