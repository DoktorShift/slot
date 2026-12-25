package dev.slot.core

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import dev.slot.core.qr.QrCode
import kotlin.test.Test
import kotlin.test.assertEquals

class QrTest {
    @Test
    fun `an independent reader reads every size`() {
        for (light in listOf(false, true)) for (n in listOf(1, 14, 60, 120, 200, 330, 440, 700, 1500, 2300)) {
            val text = (0 until n).joinToString("") { "slot:/?=&%7wsrelay"[(it * 7 + n) % 18].toString() }
            val code = QrCode.encode(text, light)
            val scale = 4
            val side = (code.size + 8) * scale
            val px = IntArray(side * side) { i ->
                val x = i % side / scale - 4
                val y = i / side / scale - 4
                if (x in 0 until code.size && y in 0 until code.size && code[x, y]) 0 else 0xffffff
            }
            val read = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, px))), mapOf(DecodeHintType.PURE_BARCODE to true))
            assertEquals(text, read.text, "$n characters, light: $light")
        }
    }
}
