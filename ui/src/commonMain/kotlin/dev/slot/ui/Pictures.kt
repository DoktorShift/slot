package dev.slot.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.slot.core.apk.IconParts
import dev.slot.core.publish.PictureTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class PictureFormat(val mime: String) { Png("image/png"), Jpeg("image/jpeg") }

expect fun encodePicture(image: ImageBitmap, format: PictureFormat, quality: Int): ByteArray

/** Brings pictures into the shape and size the store accepts: at most [LIMIT] bytes each. */
object Pictures : PictureTool {
    private const val LIMIT = 500_000
    private const val ICON = 512
    private const val LONG_SIDE = 1920

    fun drawIcon(parts: IconParts): ImageBitmap? {
        val front = decodePicture(parts.foreground) ?: return null
        if (!parts.adaptive) return front
        // Launchers show the middle 72 of 108 units of an adaptive icon.
        val back = parts.background?.let { decodePicture(it) }
        return paint(ICON, ICON) { canvas, p ->
            val color = parts.backgroundColor?.let { Color(it) } ?: Color.White
            canvas.drawRect(Rect(0f, 0f, ICON.toFloat(), ICON.toFloat()), Paint().also { it.color = color.copy(alpha = 1f) })
            for (layer in listOfNotNull(back, front)) {
                val dx = layer.width / 6
                val dy = layer.height / 6
                canvas.drawImageRect(layer, IntOffset(dx, dy), IntSize(layer.width - 2 * dx, layer.height - 2 * dy), IntOffset.Zero, IntSize(ICON, ICON), p)
            }
        }
    }

    override suspend fun icon(parts: IconParts) = work {
        val image = drawIcon(parts) ?: return@work null
        fit(if (image.width > ICON) scale(image, ICON) else image)
    }

    override suspend fun square(picture: ByteArray) = work {
        val image = decodePicture(picture) ?: return@work null
        val side = minOf(image.width, image.height)
        val out = minOf(side, ICON)
        fit(paint(out, out) { c, p -> c.drawImageRect(image, IntOffset((image.width - side) / 2, (image.height - side) / 2), IntSize(side, side), IntOffset.Zero, IntSize(out, out), p) })
    }

    override suspend fun screenshot(picture: ByteArray) = work {
        val image = decodePicture(picture) ?: return@work null
        var side = minOf(LONG_SIDE, maxOf(image.width, image.height))
        while (side >= 480) {
            val small = scale(image, side)
            for (q in intArrayOf(90, 82, 72)) {
                val bytes = encodePicture(small, PictureFormat.Jpeg, q)
                if (bytes.size <= LIMIT) return@work PictureTool.Result(bytes, PictureFormat.Jpeg.mime, small.width, small.height)
            }
            side = side * 3 / 4
        }
        null
    }

    private fun fit(image: ImageBitmap): PictureTool.Result {
        val png = encodePicture(image, PictureFormat.Png, 100)
        if (png.size <= LIMIT) return PictureTool.Result(png, PictureFormat.Png.mime, image.width, image.height)
        return PictureTool.Result(encodePicture(image, PictureFormat.Jpeg, 88), PictureFormat.Jpeg.mime, image.width, image.height)
    }

    internal fun scale(image: ImageBitmap, longSide: Int): ImageBitmap {
        val k = longSide.toFloat() / maxOf(image.width, image.height)
        if (k >= 1f) return image
        // In halves, because skipping most of the points in one go leaves a face full of jagged edges.
        if (k < 0.5f) return scale(scale(image, (maxOf(image.width, image.height) + 1) / 2), longSide)
        val w = (image.width * k).roundToInt().coerceAtLeast(1)
        val h = (image.height * k).roundToInt().coerceAtLeast(1)
        return paint(w, h) { c, p -> c.drawImageRect(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(w, h), p) }
    }

    private fun paint(w: Int, h: Int, draw: (Canvas, Paint) -> Unit) = ImageBitmap(w, h).also { draw(Canvas(it), Paint().apply { filterQuality = FilterQuality.High; isAntiAlias = true }) }

    /** A picture that can't be read is an answer, not a crash. */
    private suspend fun work(block: () -> PictureTool.Result?): PictureTool.Result? = withContext(Dispatchers.Default) { runCatching(block).getOrNull() }
}

/** A code as a crisp picture, large enough for print. */
fun drawCode(text: String): ImageBitmap {
    val code = dev.slot.core.qr.QrCode.encode(text)
    val cell = 1200 / (code.size + 8)
    val side = cell * (code.size + 8)
    val image = ImageBitmap(side, side)
    val c = Canvas(image)
    c.drawRect(Rect(0f, 0f, side.toFloat(), side.toFloat()), Paint().also { it.color = Color.White })
    val ink = Paint().also { it.color = Color(0xFF13211B); it.isAntiAlias = false }
    for (y in 0 until code.size) for (x in 0 until code.size) if (code[x, y]) {
        val l = ((x + 4) * cell).toFloat()
        val t = ((y + 4) * cell).toFloat()
        c.drawRect(Rect(l, t, l + cell, t + cell), ink)
    }
    return image
}
