package dev.slot.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Where the rope is at [t] of its width, for a rope that sags by [sag]. */
private fun ropeY(t: Float, top: Float, sag: Float) = top + sag * 4 * t * (1 - t)

/** A twisted cord. The short slanted strokes are what makes it read as rope and not as a rule. */
private fun DrawScope.rope(from: Float, to: Float, top: Float, sag: Float, color: Color, shade: Color, thick: Float) {
    val steps = 48
    val path = Path()
    for (i in 0..steps) {
        val t = from + (to - from) * i / steps
        val x = t * size.width
        val y = ropeY(t, top, sag)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(thick, cap = StrokeCap.Round))
    val gap = thick * 1.7f
    var x = from * size.width + gap
    while (x < to * size.width - gap / 2) {
        val y = ropeY(x / size.width, top, sag)
        drawLine(shade, Offset(x - thick * 0.38f, y + thick * 0.34f), Offset(x + thick * 0.38f, y - thick * 0.34f), thick * 0.24f, StrokeCap.Round)
        x += gap
    }
}

@Composable
fun RopeLine(modifier: Modifier = Modifier, sag: Dp = 0.dp) {
    val x = LocalExtra.current
    Canvas(modifier) { rope(-0.01f, 1.01f, 5.dp.toPx(), sag.toPx(), x.rope, x.ropeShade, 5.dp.toPx()) }
}

class Tag(val title: String, val note: String?, val filled: Boolean = true)

/** An app's versions, hung on its line. The newest hangs at the end. */
@Composable
fun VersionLine(tags: List<Tag>, color: Color, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState(Int.MAX_VALUE)
    val x = LocalExtra.current
    val calm = LocalCalm.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val inner = maxOf(maxWidth, 128.dp * tags.size + 48.dp)
        Box(Modifier.horizontalScroll(scroll)) {
            Box(Modifier.width(inner).height(132.dp)) {
                Canvas(Modifier.matchParentSize()) { rope(-0.01f, 1.01f, 12.dp.toPx(), 9.dp.toPx(), x.rope, x.ropeShade, 5.dp.toPx()) }
                Row(Modifier.matchParentSize().padding(horizontal = 24.dp), Arrangement.spacedBy(20.dp)) {
                    tags.forEachIndexed { i, tag ->
                        val last = i == tags.lastIndex
                        val swing = remember { Animatable(if (last && !calm) 7f else 0f) }
                        LaunchedEffect(Unit) { swing.animateTo(0f, spring(dampingRatio = 0.18f, stiffness = 28f)) }
                        Column(
                            Modifier.width(108.dp).padding(top = 14.dp).graphicsLayer { rotationZ = swing.value; transformOrigin = TransformOrigin(0.5f, 0f) }
                                .clearAndSetSemantics { contentDescription = listOfNotNull(tag.title, tag.note).joinToString(", ") },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.width(2.dp).height(22.dp).background(x.rope))
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (tag.filled) color else MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val on = if (tag.filled) Color.White else MaterialTheme.colorScheme.onSurface
                                Text(tag.title, color = on, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                tag.note?.let { Text(it, color = on.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The way to the store. The parcel moves from stop to stop; [within] is how far it got between two of them. */
@Composable
fun JourneyLine(stops: List<String>, reached: Int, within: Float, moving: Boolean, modifier: Modifier = Modifier, parcel: @Composable () -> Unit) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val calm = LocalCalm.current
    val goal = if (stops.size < 2) 1f else ((reached + within.coerceIn(0f, 1f)) / (stops.size - 1)).coerceIn(0f, 1f)
    val at by animateFloatAsState(goal, if (calm) tween(200) else spring(dampingRatio = 0.72f, stiffness = 60f))
    val sway = if (moving && !calm) rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart)).value else 0f
    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = stops.getOrElse(reached) { "" } }) {
        val edge = 36.dp
        val full = maxWidth
        val run = full - edge * 2
        Column {
            Box(Modifier.fillMaxWidth().height(118.dp)) {
                Canvas(Modifier.matchParentSize()) {
                    val top = 12.dp.toPx()
                    val sag = 12.dp.toPx()
                    rope(-0.01f, 1.01f, top, sag, x.rope, x.ropeShade, 5.dp.toPx())
                    stops.forEachIndexed { i, _ ->
                        val t = (edge.toPx() + run.toPx() * i / (stops.size - 1).coerceAtLeast(1)) / size.width
                        val p = Offset(t * size.width, ropeY(t, top, sag))
                        val done = i <= reached
                        drawCircle(if (done) c.primary else x.ropeShade, 6.5.dp.toPx(), p)
                        if (!done) drawCircle(c.surface, 3.dp.toPx(), p)
                    }
                }
                val t = (edge + run * at) / full
                val drop = 12.dp + 12.dp * (4 * t * (1 - t))
                Column(
                    Modifier.offset(edge + run * at - 32.dp, drop).width(64.dp).graphicsLayer {
                        rotationZ = 3.2f * sin(sway * 2 * PI.toFloat())
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.width(2.dp).height(20.dp).background(x.rope))
                    parcel()
                }
            }
            Box(Modifier.fillMaxWidth().height(24.dp)) {
                stops.forEachIndexed { i, s ->
                    val center = edge + run * i / (stops.size - 1).coerceAtLeast(1)
                    val wide = (run / (stops.size - 1).coerceAtLeast(1)).coerceAtMost(130.dp)
                    val left = (center - wide / 2).coerceIn(0.dp, full - wide)
                    Text(
                        s, Modifier.offset(left).width(wide), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        textAlign = if (left == 0.dp) TextAlign.Start else if (left == full - wide) TextAlign.End else TextAlign.Center,
                        color = if (i <= reached) c.onSurface else c.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
