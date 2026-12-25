package dev.slot.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.slot.core.model.SlotApp
import dev.slot.ui.res.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

// The things a person has to keep, as things: the chest is the recovery file, the brass key its password. What matters hangs on slot's rope,
// and the sloth stays awake until all of it is safe.

/** A luggage tag. Its upper corners are cut, so that it hangs from its middle. */
private object TagShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val cut = minOf(26.dp.toPx(), size.width / 4)
        val soft = 7.dp.toPx()
        val round = 16.dp.toPx()
        val corners = listOf(
            Offset(cut, 0f) to soft, Offset(size.width - cut, 0f) to soft, Offset(size.width, cut * 0.74f) to soft,
            Offset(size.width, size.height) to round, Offset(0f, size.height) to round, Offset(0f, cut * 0.74f) to soft,
        )
        Outline.Generic(Path().apply {
            corners.forEachIndexed { i, (p, r) ->
                val a = corners[(i + corners.size - 1) % corners.size].first - p
                val b = corners[(i + 1) % corners.size].first - p
                val from = p + a * (r / a.getDistance())
                val to = p + b * (r / b.getDistance())
                if (i == 0) moveTo(from.x, from.y) else lineTo(from.x, from.y)
                quadraticTo(p.x, p.y, to.x, to.y)
            }
            close()
        })
    }
}

/** Lets something that hangs swing out once, the way a thing does that was just hung up. */
@Composable
private fun Modifier.swinging(by: Float): Modifier {
    val calm = LocalCalm.current
    val swing = remember { Animatable(if (calm) 0f else by) }
    LaunchedEffect(Unit) { swing.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 34f)) }
    return graphicsLayer { rotationZ = swing.value; transformOrigin = TransformOrigin(0.5f, 0f) }
}

/** Paper stays paper at night, only the light on it is lower. So what is written on it keeps its colours, too. */
private val Ink = Color(0xFF4A2E0E)
private val StampRed = Color(0xFFA8321F)
private val StampGreen = Color(0xFF1F6B4D)

@Composable
private fun night() = MaterialTheme.colorScheme.surface.red < 0.5f

/** Paper on a string. For what somebody should read, write down or compare. */
@Composable
fun PaperTag(modifier: Modifier = Modifier, cord: Dp = 24.dp, sway: Float = 2.2f, padding: PaddingValues = PaddingValues(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 18.dp), content: @Composable ColumnScope.() -> Unit) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    Box(modifier.swinging(sway), propagateMinConstraints = true) {
        Surface(Modifier.padding(top = cord), shape = TagShape, color = if (night()) Color(0xFFE5D2B0) else c.tertiaryContainer, contentColor = Ink, shadowElevation = 3.dp) {
            Column(Modifier.padding(padding), content = content)
        }
        Canvas(Modifier.matchParentSize()) {
            val hole = Offset(size.width / 2, cord.toPx() + 15.dp.toPx())
            drawCircle(c.surface, 5.dp.toPx(), hole)
            drawCircle(x.ropeShade, 6.dp.toPx(), hole, style = Stroke(2.5.dp.toPx()))
            drawLine(x.rope, Offset(size.width / 2, 0f), hole, 2.dp.toPx())
        }
    }
}

/** A verdict in two or three words, stamped onto the paper. */
@Composable
fun Stamp(text: String, good: Boolean, modifier: Modifier = Modifier) {
    val color = if (good) StampGreen else StampRed
    Text(
        text, modifier.graphicsLayer { rotationZ = -3f }.border(2.dp, color.copy(alpha = 0.75f), MaterialTheme.shapes.extraSmall).padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 15.sp, lineHeight = 18.sp), color = color, maxLines = 1,
    )
}

/** The password beside its key, on the rope. Its last group is marked, because that is what comes next. */
@Composable
fun PasswordTag(password: String, title: String, mark: Boolean, inWindow: Boolean = false) {
    val ui = LocalUi.current
    val x = LocalExtra.current
    Box(Modifier.fillMaxWidth()) {
        RopeLine((if (inWindow) Modifier else Modifier.bleed()).fillMaxWidth().height(24.dp), 7.dp, pegs = inWindow || !LocalCompact.current)
        PaperTag(Modifier.fillMaxWidth().padding(top = 9.dp, end = 62.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Quiet(s(Res.string.copy), { ui.copy(password, secret = true) }, color = Ink)
            }
            FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = password }, Arrangement.spacedBy(18.dp), Arrangement.spacedBy(6.dp)) {
                val groups = password.split('-')
                groups.forEachIndexed { i, g ->
                    Column(Modifier.width(IntrinsicSize.Max)) {
                        Text(g, style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.2.sp, fontSize = if (groups.size == 1) 20.sp else 25.sp), softWrap = groups.size == 1)
                        if (mark && i == groups.lastIndex) Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFFA67C45), MaterialTheme.shapes.extraSmall))
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(top = 7.dp).width(48.dp).swinging(-7f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(2.dp).height(30.dp).background(x.rope))
            Image(painterResource(Res.drawable.safe_key), null, Modifier.height(124.dp))
        }
    }
}

/** What stands in the fields after typing. After a mistake the next letter begins again, and whoever pastes the whole password gets its end. */
fun nextLast(before: String, typed: String, right: String): String {
    val signs = typed.lowercase().filter { it.isLetterOrDigit() }
    return when {
        signs.length > before.length + 1 -> signs.takeLast(right.length)
        signs.length <= right.length -> signs
        before != right -> signs.takeLast(1)
        else -> before
    }
}

/** Four fields for four letters. They say at once whether what was written down is right. */
@Composable
fun LastFour(value: String, right: String, label: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val x = LocalExtra.current
    val calm = LocalCalm.current
    val feel = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val good = value == right
    val wrong = value.length == right.length && !good
    val shake = remember { Animatable(0f) }
    LaunchedEffect(wrong, good) {
        if (good) feel.performHapticFeedback(HapticFeedbackType.Confirm)
        if (wrong) {
            feel.performHapticFeedback(HapticFeedbackType.Reject)
            if (!calm) for (to in listOf(9f, -7f, 5f, -3f, 0f)) shake.animateTo(to, tween(52))
        }
    }
    BasicTextField(
        value, { onChange(nextLast(value, it, right)) },
        Modifier.semantics { contentDescription = label }.graphicsLayer { translationX = shake.value.dp.toPx() }, singleLine = true, interactionSource = source,
        cursorBrush = SolidColor(Color.Transparent), keyboardActions = KeyboardActions(onDone = { onDone() }),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (i in right.indices) {
                        val now = focused && i == value.length
                        val edge by animateColorAsState(if (good) x.good else if (wrong) c.error else if (now) c.primary else c.outlineVariant)
                        val fill by animateColorAsState(if (good) x.goodSoft else if (wrong) c.errorContainer else x.sheet)
                        Box(Modifier.size(58.dp, 64.dp).background(fill, MaterialTheme.shapes.small).border(if (now || good || wrong) 2.dp else 1.5.dp, edge, MaterialTheme.shapes.small), Alignment.Center) {
                            Text(value.getOrNull(i)?.toString().orEmpty(), style = MaterialTheme.typography.headlineMedium, color = if (good) x.good else if (wrong) c.onErrorContainer else c.onSurface)
                        }
                    }
                }
                Box(Modifier.matchParentSize().alpha(0f)) { inner() }
            }
        },
    )
}

private const val LID = 16
private const val LID_ROW = 4
private const val CHEST_SHAPE = 0.874f

/** What is missing is pale, like a thing one only remembers. */
private val Pale by lazy { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
private const val PALE = 0.34f

/** The recovery file. The lid falls shut and the key turns, or the other way round. */
@Composable
fun Chest(open: Boolean, height: Dp, modifier: Modifier = Modifier, pale: Boolean = false) {
    val sheet = imageResource(Res.drawable.safe_chest)
    val calm = LocalCalm.current
    val at = remember { Animatable(if (open) 0f else LID - 1f) }
    LaunchedEffect(open) { val to = if (open) 0f else LID - 1f; if (calm) at.snapTo(to) else at.animateTo(to, tween(950, easing = LinearEasing)) }
    Canvas(modifier.size(height * CHEST_SHAPE, height)) {
        val w = sheet.width / LID_ROW
        val h = sheet.height / (LID / LID_ROW)
        if (w < 8) return@Canvas // still loading
        val i = at.value.roundToInt().coerceIn(0, LID - 1)
        val k = minOf(size.width / w, size.height / h)
        drawImage(
            sheet, IntOffset(i % LID_ROW * w, i / LID_ROW * h), IntSize(w, h), IntOffset(((size.width - w * k) / 2).toInt(), (size.height - h * k).toInt()), IntSize((w * k).toInt(), (h * k).toInt()),
            alpha = if (pale) PALE else 1f, colorFilter = if (pale) Pale else null, filterQuality = FilterQuality.Medium,
        )
    }
}

/** The closed chest on its handle. The space the open lid would need is left out. */
@Composable
fun HungChest(pale: Boolean) = Box(Modifier.height(96.dp), Alignment.TopCenter) { Chest(false, 118.dp, Modifier.wrapContentHeight(Alignment.Top, unbounded = true).offset(y = (-26).dp), pale) }

/** The person's own apps come out of the open chest. Those whose key isn't in it stay pale. */
@Composable
fun Treasure(apps: List<SlotApp>, lacking: Set<String>, open: Boolean) {
    val calm = LocalCalm.current
    Box(Modifier.fillMaxWidth().height(if (open) 268.dp else 208.dp), Alignment.BottomCenter) {
        Chest(open, 200.dp)
        if (open) Row(Modifier.align(Alignment.TopCenter), Arrangement.spacedBy(12.dp)) {
            apps.take(5).forEachIndexed { i, a ->
                val rise = remember { Animatable(if (calm) 1f else 0f) }
                LaunchedEffect(Unit) { delay(620L + i * 110); rise.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 130f)) }
                val low = if (i % 2 == 0) 14.dp else 0.dp
                Box(Modifier.offset(y = low).graphicsLayer {
                    val v = rise.value
                    alpha = (v * 2).coerceIn(0f, 1f) * if (a.name in lacking) PALE else 1f
                    translationY = (1 - v) * 90.dp.toPx(); scaleX = 0.4f + 0.6f * v; scaleY = scaleX
                }) { AppIcon(a.icon(), a.name, a.id, 58.dp) }
            }
        }
    }
}

private val Moonlight = Color(0xFFF8F0E0)

/** The button on the green panel. */
@Composable
fun Bright(text: String, onClick: () -> Unit) = Button(
    onClick, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(Moonlight, Color(0xFF17463A)), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
) { Text(text, style = MaterialTheme.typography.labelLarge) }

@Composable
fun Dim(text: String, onClick: () -> Unit) = Quiet(text, onClick, color = Moonlight)

/** The sloth on its watch over the chest. It sleeps as soon as everything is safe, and says in one sentence what is left to do. */
@Composable
fun Watch(title: String, text: String, asleep: Boolean, modifier: Modifier = Modifier, actions: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val compact = LocalCompact.current
    val green = if (night()) c.secondaryContainer else c.secondary
    @Composable fun words() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.semantics { heading() }, style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
        Text(text, Modifier.widthIn(max = 400.dp), style = MaterialTheme.typography.bodyLarge, color = Moonlight.copy(alpha = 0.84f))
    }
    @Composable fun sloth(height: Dp) = Crossfade(asleep, animationSpec = tween(700)) { Image(painterResource(if (it) Res.drawable.safe_asleep else Res.drawable.safe_awake), null, Modifier.height(height)) }
    Surface(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.shapes.extraLarge, green, Moonlight) {
        // The chest stands on the panel's lower edge.
        if (compact) Column(Modifier.padding(start = 22.dp, top = 24.dp, end = 14.dp)) {
            Box(Modifier.padding(end = 8.dp)) { words() }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                Column(Modifier.weight(1f).padding(top = 18.dp, bottom = 18.dp), Arrangement.spacedBy(2.dp)) { actions() }
                Box(Modifier.padding(top = 14.dp)) { sloth(154.dp) }
            }
        } else Row(Modifier.padding(start = 32.dp, end = 30.dp), Arrangement.spacedBy(24.dp), Alignment.Bottom) {
            Column(Modifier.weight(1f).padding(top = 30.dp, bottom = 28.dp), Arrangement.spacedBy(20.dp)) {
                words()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) { actions() }
            }
            Box(Modifier.padding(top = 22.dp)) { sloth(218.dp) }
        }
    }
}

/** Something a person should have. [there] when they do. */
class Belonging(val title: String, val note: String, val there: Boolean, val onClick: () -> Unit, val picture: @Composable (pale: Boolean) -> Unit)

/** What belongs together, side by side on the rope. A gap is easier to see here than in a list. */
@Composable
fun OnTheRope(things: List<Belonging>) {
    val x = LocalExtra.current
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        RopeLine(Modifier.bleed().fillMaxWidth().height(28.dp), 12.dp, pegs = !LocalCompact.current)
        Row(Modifier.fillMaxWidth().padding(top = 11.dp), Arrangement.spacedBy(4.dp)) {
            things.forEachIndexed { i, t ->
                val middle = i in 1..<things.lastIndex
                Column(
                    Modifier.weight(1f).padding(top = if (middle) 7.dp else 4.dp).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = t.onClick)
                        .semantics(mergeDescendants = true) { stateDescription = t.note }.padding(bottom = 12.dp, start = 4.dp, end = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.then(if (t.there) Modifier else Modifier.swinging(if (i % 2 == 0) 6f else -6f)), horizontalAlignment = Alignment.CenterHorizontally) {
                        // The rope sags in the middle, but the words below stay on one line.
                        Box(Modifier.width(2.dp).height(if (middle) 32.dp else 20.dp).background(x.rope.copy(alpha = if (t.there) 1f else 0.6f)))
                        Box(Modifier.height(if (middle) 81.dp else 96.dp), Alignment.TopCenter) { t.picture(!t.there) }
                    }
                    Text(t.title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    Text(t.note, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = if (t.there) x.good else c.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun Keepsake(picture: DrawableResource, height: Dp, pale: Boolean = false, modifier: Modifier = Modifier) =
    Image(painterResource(picture), null, modifier.height(height), alpha = if (pale) PALE else 1f, colorFilter = if (pale) Pale else null)

/** A place to put something, large enough to be recognised before it is read. */
@Composable
fun Place(picture: DrawableResource, title: String, note: String, color: Color, chosen: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val lift by animateFloatAsState(if (chosen) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 260f))
    Surface(onClick, modifier.semantics { selected = chosen }, enabled, MaterialTheme.shapes.large, color, c.onSurface, border = if (chosen) BorderStroke(2.5.dp, c.primary) else null) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(112.dp).graphicsLayer { translationY = -lift * 5.dp.toPx(); rotationZ = -lift * 2 }, Alignment.Center) { Keepsake(picture, 108.dp) }
            Text(title, Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(note, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Room for the highlight on both sides, while the text stays in line with everything else. */
private fun Modifier.wider(by: Dp) = layout { m, c ->
    val more = by.roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + more * 2, maxWidth = c.maxWidth + more * 2))
    layout(c.maxWidth, p.height) { p.place(-more, 0) }
}

/** A question as people ask it. The answer opens below it, so nobody has to read what they already know. */
@Composable
fun Question(question: String, answer: String) {
    var open by rememberSaveable(question) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 45f else 0f)
    Column {
        Row(
            Modifier.wider(10.dp).fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { open = !open }.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 14.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
        ) {
            Text(question, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp))
            Icon(Icons.Plus, null, Modifier.size(20.dp).graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open) { Text(answer, Modifier.widthIn(max = 560.dp).padding(bottom = 20.dp, end = 36.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Line()
    }
}

/** A page's first words, with what they are about beside them. */
@Composable
fun Opening(title: String, text: String, picture: @Composable () -> Unit) {
    if (LocalCompact.current) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) { Title(title, Modifier.weight(1f)); picture() }
        Lead(text)
    } else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(28.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) { Title(title, large = true); Lead(text) }
        picture()
    }
}
