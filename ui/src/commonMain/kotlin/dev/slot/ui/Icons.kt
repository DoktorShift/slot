package dev.slot.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** One family of line icons: 24 units, 1.8 thick, round ends. */
object Icons {
    private fun line(name: String, vararg paths: String, mirror: Boolean = false): Lazy<ImageVector> = lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            for (p in paths) addPath(PathParser().parsePathString(p).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }.build()
    }

    private fun circle(x: Number, y: Number, r: Number) = "M${x.toFloat() - r.toFloat()} ${y}a$r $r 0 1 0 ${r.toFloat() * 2} 0a$r $r 0 1 0 ${r.toFloat() * -2} 0"

    val Chart by line("chart", "M4 20h16", "M6 16v-5M12 16V4M18 16V8")
    val Bubble by line("bubble", "M5 18C3 16 2.5 14 2.5 11.5C2.5 6.5 6.7 3 12 3S21.5 6.5 21.5 11.5S17.5 20 12 20Q10 20 8.5 19.5L4 21Z", "M8 10h8M8 14h5")
    val Refresh by line("refresh", "M20 6v5h-5", "M20 11a8 8 0 1 0-1.6 6")
    val Search by line("search", circle(10, 10, 6.5), "M15 15L21 21")
    val Back by line("back", "M19 12H5", "M11.5 5.5L5 12l6.5 6.5", mirror = true)
    val Forward by line("forward", "M9 5.5l6.5 6.5L9 18.5", mirror = true)
    val Close by line("close", "M6 6l12 12", "M18 6L6 18")
    val More by line("more", circle(12, 5.5, 0.55), circle(12, 12, 0.55), circle(12, 18.5, 0.55))
    val Plus by line("plus", "M12 5v14", "M5 12h14")
    val Check by line("check", "M5 12.5l4.6 4.6L19 7.5")
    val Copy by line("copy", "M9 9h9a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2z", "M5.5 15H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v.5")
    val Share by line("share", "M12 15V4", "M8 7.5L12 3.5l4 4", "M5 13v5a2.5 2.5 0 0 0 2.5 2.5h9A2.5 2.5 0 0 0 19 18v-5")
    val Open by line("open", "M14 4h6v6", "M20 4l-9 9", "M18 14v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4")
    val File by line("file", "M13.5 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8.5z", "M13.5 3v5.5H19", "M12 17.5v-5", "M9.8 14.4L12 12.2l2.2 2.2")
    val Box by line("box", "M12 2.900l8 4.500v9.200l-8 4.500-8-4.500V7.400z", "M4.300 7.500L12 11.900l7.700-4.400", "M12 12v9", "M8 5.200l7.900 4.500")
    val Key by line("key", circle(8, 15.5, 4), "M11 12.5L19.5 4", "M16 7.5l2.7 2.7")
    val Seal by line("seal", "M12 2.8l7.5 2.7v6c0 4.6-3.1 8.1-7.5 9.7-4.4-1.6-7.5-5.1-7.5-9.7v-6z", "M8.8 11.8l2.3 2.3 4.2-4.4")
    val Person by line("person", circle(12, 8, 4), "M4.5 20.5c.9-3.9 3.8-6 7.5-6s6.6 2.1 7.5 6")
    val People by line("people", circle(9.5, 8.5, 3.5), "M3 19.5c.7-3.3 3.2-5 6.5-5s5.8 1.7 6.5 5", "M16 5.3a3.4 3.4 0 0 1 0 6.4", "M18.2 14.9c1.6.8 2.6 2.4 3 4.6")
    val Apps by line("apps", "M5.5 4h3A1.5 1.5 0 0 1 10 5.5v3A1.5 1.5 0 0 1 8.500 10h-3A1.5 1.5 0 0 1 4 8.500v-3A1.5 1.5 0 0 1 5.500 4z", "M15.500 4h3A1.5 1.5 0 0 1 20 5.500v3a1.5 1.5 0 0 1-1.500 1.500h-3A1.5 1.5 0 0 1 14 8.500v-3A1.5 1.5 0 0 1 15.500 4z", "M5.500 14h3a1.5 1.5 0 0 1 1.500 1.500v3A1.5 1.5 0 0 1 8.500 20h-3A1.5 1.5 0 0 1 4 18.500v-3A1.5 1.5 0 0 1 5.500 14z", "M15.500 14h3a1.5 1.5 0 0 1 1.500 1.500v3a1.5 1.5 0 0 1-1.500 1.500h-3a1.5 1.5 0 0 1-1.500-1.500v-3a1.5 1.5 0 0 1 1.500-1.500z")
    val Settings by line("settings", "M4 7h9", "M17.500 7H20", circle(15.2, 7, 2.2), "M4 17h2.500", "M11 17h9", circle(8.8, 17, 2.2))
    val Trash by line("trash", "M4.500 6.500h15", "M9 6.500V5a1.500 1.500 0 0 1 1.500-1.500h3A1.500 1.500 0 0 1 15 5v1.500", "M6.500 6.500l.8 12.200A2 2 0 0 0 9.300 20.500h5.400a2 2 0 0 0 2-1.800l.8-12.200", "M10.200 10.500v6", "M13.800 10.500v6")
    val Clock by line("clock", circle(12, 12, 8.5), "M12 7.500V12l3 2")
    val Phone by line("phone", "M8.500 2.800h7a2 2 0 0 1 2 2v14.400a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2V4.800a2 2 0 0 1 2-2z", "M11 18.300h2")
    val Info by line("info", circle(12, 12, 8.5), "M12 11.300v4.700", "M12 8v.1")
    val Alert by line("alert", "M10.300 4.300L2.900 17.200A2 2 0 0 0 4.600 20.200h14.800a2 2 0 0 0 1.700-3L13.700 4.300a2 2 0 0 0-3.400 0z", "M12 9.500v4", "M12 16.800v.1")
    val Image by line("image", "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", circle(9, 9, 1.6), "M20 15l-4.200-4.200L6.500 20")
    val Code by line("code", "M4 4h6v6H4z", "M14 4h6v6h-6z", "M4 14h6v6H4z", "M14 14h2.500v2.500H14z", "M20 14v1", "M17.500 20H20v-2.500", "M14 20v-.5")
    val Undo by line("undo", "M8.500 5L4 9.500 8.500 14", "M4.500 9.500H14a5 5 0 0 1 0 10h-3.500", mirror = true)
    val Reply by line("reply", "M9.500 6L4.500 11l5 5", "M5 11h8.500a6 6 0 0 1 6 6v1", mirror = true)
    val Down by line("down", "M5.500 9l6.500 6.500L18.500 9")
    val Pencil by line("pencil", "M4 20l.9-4.200L16 4.700a1.900 1.900 0 0 1 2.700 0l.6.6a1.900 1.900 0 0 1 0 2.700L8.200 19.100z", "M14 6.800l3.200 3.200")
    val Save by line("save", "M12 4v11", "M8 11.500l4 4 4-4", "M5 16v2a2.500 2.500 0 0 0 2.500 2.500h9A2.500 2.500 0 0 0 19 18v-2")
    val Heart by line("heart", "M12 20s-7.500-4.600-7.500-10A4.200 4.200 0 0 1 12 7.300 4.200 4.200 0 0 1 19.500 10c0 5.400-7.500 10-7.500 10z")
    val Eye by line("eye", "M2.800 12S6 5.500 12 5.500 21.200 12 21.200 12 18 18.500 12 18.500 2.800 12 2.800 12z", circle(12, 12, 2.8))
    val EyeOff by line("eyeoff", "M9.700 5.800A9 9 0 0 1 12 5.500c6 0 9.200 6.500 9.200 6.500a16 16 0 0 1-2.400 3.300", "M6.300 7.300A15.500 15.500 0 0 0 2.800 12S6 18.500 12 18.500a9 9 0 0 0 4.600-1.300", "M3.500 3.500l17 17")
    val Link by line("link", "M10 14a4 4 0 0 0 5.700 0l3.200-3.200a4 4 0 0 0-5.700-5.700l-1 1", "M14 10a4 4 0 0 0-5.700 0l-3.200 3.200a4 4 0 0 0 5.700 5.700l1-1")
    val Tag by line("tag", "M4 12.200V5.500A1.500 1.500 0 0 1 5.500 4h6.700a2 2 0 0 1 1.400.6l6 6a2 2 0 0 1 0 2.800l-6.200 6.200a2 2 0 0 1-2.800 0l-6-6A2 2 0 0 1 4 12.200z", circle(8.7, 8.7, 0.9))
    val Text by line("text", "M5 6.500h14", "M5 12h14", "M5 17.500h8.500")
    val Cloud by line("cloud", "M7 18.500a4.500 4.500 0 0 1-.6-9A6 6 0 0 1 18 10.700a4 4 0 0 1-.5 7.800z")
    val CloudOff by line("cloudoff", "M7 18.500a4.500 4.500 0 0 1-.6-9A6 6 0 0 1 18 10.700a4 4 0 0 1-.5 7.800z", "M4 4l16 16")
}
