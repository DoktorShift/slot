package dev.slot.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.platform.PickedFile
import kotlin.coroutines.cancellation.CancellationException
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

actual val canDrop = false

/** Large photos are read at a reduced size: a phone has little memory to spare for one picture. */
actual fun decodePicture(bytes: ByteArray, most: Long): ImageBitmap? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    if (size.outWidth <= 0 || size.outHeight <= 0 || size.outWidth.toLong() * size.outHeight > most) return null
    var sample = 1
    while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= 2200) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })?.asImageBitmap()
}

actual fun encodePicture(image: ImageBitmap, format: PictureFormat, quality: Int): ByteArray = ByteArrayOutputStream().also {
    image.asAndroidBitmap().compress(when (format) { PictureFormat.Png -> Bitmap.CompressFormat.PNG; PictureFormat.Jpeg -> Bitmap.CompressFormat.JPEG }, quality, it)
}.toByteArray()

@Composable
actual fun Modifier.fileDrop(onHover: (Boolean) -> Unit, onFiles: (List<PickedFile>) -> Unit): Modifier = this

actual fun formatDate(epochSeconds: Long, locale: String): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(locale)).withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(epochSeconds))

@Composable
actual fun BackPress(enabled: Boolean, onPreview: suspend (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Boolean) = PredictiveBackHandler(enabled) { gesture ->
    try {
        gesture.collect { onPreview(it.progress) }
        onBack()
    } catch (e: CancellationException) {
        onCancel()
        throw e
    }
}

@Composable
actual fun systemCalm(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
actual fun titleBarHeight(): Dp = 0.dp
