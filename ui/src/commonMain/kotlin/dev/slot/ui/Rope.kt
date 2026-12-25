package dev.slot.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun RopeLine(modifier: Modifier = Modifier, sag: Dp = 0.dp, pegs: Boolean = false) {
    val x = LocalExtra.current
    Canvas(modifier) {
        val top = (if (pegs) 6.dp else 5.dp).toPx()
        val end = if (pegs) 7.dp.toPx() / size.width else -0.01f
        rope(end, 1 - end, top, sag.toPx(), x.rope, x.ropeShade, 5.dp.toPx())
        if (pegs) for (t in listOf(end, 1 - end)) { drawCircle(x.ropeShade, 6.dp.toPx(), Offset(t * size.width, top)); drawCircle(x.rope, 3.dp.toPx(), Offset(t * size.width, top)) }
    }
}

/** What a tag on the line stands for. The live version is the one in full colour. */
enum class Hang { Past, Live, Next }

class Tag(val title: String, val note: String?, val hang: Hang)

/** Lets the rope run off both sides of a phone's screen, past the margin of the page. */
@Composable
internal fun Modifier.bleed(): Modifier {
    if (!LocalCompact.current) return this
    val edge = PageEdge
    return layout { m, c ->
        val more = edge.roundToPx()
        val p = m.measure(c.copy(minWidth = c.maxWidth + more * 2, maxWidth = c.maxWidth + more * 2))
        layout(c.maxWidth, p.height) { p.place(-more, 0) }
    }
}

/** Softens the side where the line goes on, so that it doesn't look cut off. A phone's screen edge does that by itself. */
internal fun Modifier.fadeAt(before: () -> Boolean, after: () -> Boolean, on: Boolean) = if (!on) this else graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val w = 48.dp.toPx()
    if (before()) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, w), size = Size(w, size.height), blendMode = BlendMode.DstIn)
    if (after()) drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height), blendMode = BlendMode.DstIn)
}

/**
 * An app's versions, hung on its line in the order they came out. This is the version history, not a picture of it: choosing a tag
 * ([onChoose]) shows below what that version brought.
 */
@Composable
fun VersionLine(tags: List<Tag>, color: Color, modifier: Modifier = Modifier, chosen: Int = tags.lastIndex, onChoose: ((Int) -> Unit)? = null) {
    val scroll = rememberScrollState(Int.MAX_VALUE)
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    val calm = LocalCalm.current
    val compact = LocalCompact.current
    val feel = LocalHapticFeedback.current
    val wide = if (compact) 104.dp else 112.dp
    BoxWithConstraints(modifier.bleed().fillMaxWidth()) {
        val inner = maxOf(maxWidth, (wide + 14.dp) * tags.size + 48.dp)
        Box(Modifier.fadeAt({ scroll.canScrollBackward }, { scroll.canScrollForward }, !compact).horizontalScroll(scroll)) {
            Box(Modifier.width(inner).height(if (onChoose != null) 116.dp else 100.dp)) {
                Canvas(Modifier.matchParentSize()) {
                    val top = 9.dp.toPx()
                    if (compact) rope(-0.01f, 1.01f, top, 8.dp.toPx(), x.rope, x.ropeShade, 5.dp.toPx())
                    else {
                        // On a wide page the line hangs between two pegs.
                        rope(0.008f, 0.992f, top, 8.dp.toPx(), x.rope, x.ropeShade, 5.dp.toPx())
                        for (t in listOf(0.008f, 0.992f)) { drawCircle(x.ropeShade, 6.dp.toPx(), Offset(t * size.width, top)); drawCircle(x.rope, 3.dp.toPx(), Offset(t * size.width, top)) }
                    }
                }
                Row(Modifier.matchParentSize().padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp)) {
                    tags.forEachIndexed { i, tag ->
                        val on = i == chosen
                        val swing = remember { Animatable(if (i == tags.lastIndex && !calm) 6f else 0f) }
                        LaunchedEffect(Unit) { swing.animateTo(0f, spring(dampingRatio = 0.18f, stiffness = 28f)) }
                        // The chosen one is pulled down a little, as if somebody were reading it.
                        val cord by animateDpAsState(if (on && onChoose != null) 32.dp else 20.dp, spring(dampingRatio = 0.55f, stiffness = 300f))
                        Column(
                            Modifier.width(wide).padding(top = 11.dp).graphicsLayer { rotationZ = swing.value; transformOrigin = TransformOrigin(0.5f, 0f) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.width(2.dp).height(cord).background(x.rope))
                            val shape = RoundedCornerShape(13.dp)
                            val live = tag.hang == Hang.Live
                            val fill = when (tag.hang) { Hang.Live -> color; Hang.Past -> x.sheet; Hang.Next -> Color.Transparent }
                            val ink = if (live) Color.White else c.onSurface
                            Column(
                                Modifier.fillMaxWidth().clip(shape).background(fill)
                                    .then(if (tag.hang == Hang.Next) Modifier.border(1.5.dp, x.rope, shape) else Modifier)
                                    .then(if (onChoose != null) Modifier.selectable(on, role = Role.Tab) { if (!on) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); onChoose(i) } } else Modifier)
                                    .semantics(mergeDescendants = true) {}
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(tag.title, color = ink, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(10.sp, MaterialTheme.typography.titleMedium.fontSize, 0.5.sp))
                                tag.note?.let { Text(it, color = if (live) ink.copy(alpha = 0.86f) else c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
    BoxWithConstraints(modifier.bleed().fillMaxWidth().clearAndSetSemantics { contentDescription = stops.getOrElse(reached) { "" } }) {
        val edge = if (LocalCompact.current) 52.dp else 36.dp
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
