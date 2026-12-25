package dev.slot.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import dev.slot.core.model.Picture
import dev.slot.ui.res.*
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Pictures that are open over everything else, and the one it began with. */
class Viewing(val pictures: List<Picture>, val name: String, val start: Int)

/** What the strip needs of a picture. The full one is only kept while someone looks at it. */
private const val SMALL = 760

/** Width by height. A picture from the store tells its shape only once it is here; until then it is taken for a phone's screen. */
internal fun Picture.ratio(image: ImageBitmap? = null): Float {
    val (w, h) = if (image != null) image.width to image.height else width to height
    return if (w > 0 && h > 0) (w.toFloat() / h).coerceIn(0.42f, 2.2f) else 0.5f
}

/** An app's pictures in a row, as the store shows them. Any of them opens large. */
@Composable
fun PictureStrip(pictures: List<Picture>, name: String) {
    val ui = LocalUi.current
    val compact = LocalCompact.current
    val list = rememberLazyListState()
    LazyRow(
        Modifier.bleed().fillMaxWidth().height(if (compact) 216.dp else 232.dp).fadeAt({ list.canScrollBackward }, { list.canScrollForward }, !compact),
        list, PaddingValues(horizontal = if (compact) PageEdge else 0.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(pictures) { i, p ->
            var round by remember(p) { mutableIntStateOf(0) }
            val look = look(p, SMALL, round)
            val label = s(if (look.failed) Res.string.picture_failed else Res.string.picture_open, i + 1, pictures.size)
            Surface(
                { if (look.failed) round++ else ui.viewing = Viewing(pictures, name, i) },
                Modifier.fillMaxHeight().aspectRatio(p.ratio(look.image), matchHeightConstraintsFirst = true).semantics { contentDescription = label; role = Role.Button },
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.outline,
            ) {
                val image = look.image
                if (image != null) Image(image, null, Modifier.fillMaxSize().border(0.5.dp, LocalExtra.current.hairline, MaterialTheme.shapes.medium), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
                else Box(contentAlignment = Alignment.Center) { Icon(if (look.failed) Icons.Undo else Icons.Image, null, Modifier.size(24.dp)) }
            }
        }
    }
}

private val Dark = Color(0xFF0A0F0C)

/** One picture as large as the window. Swipe or use the arrows for the next, pinch or tap twice to come closer, pull down to leave. */
@Composable
fun Viewer(v: Viewing, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(v.start.coerceIn(v.pictures.indices)) { v.pictures.size }
    val focus = remember { FocusRequester() }
    val pull = remember { Animatable(0f) }
    var close by remember { mutableStateOf(false) }
    val far = with(LocalDensity.current) { 110.dp.toPx() }
    fun step(by: Int) { scope.launch { pager.animateScrollToPage((pager.currentPage + by).coerceIn(v.pictures.indices)) } }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(pager.currentPage) { close = false }
    val title = s(Res.string.picture_place, pager.currentPage + 1, v.pictures.size)
    Box(
        Modifier.fillMaxSize().background(Dark.copy(alpha = 1f - 0.5f * (abs(pull.value) / (far * 4)).coerceIn(0f, 1f))).semantics { paneTitle = v.name }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                    Key.DirectionLeft -> { step(-1); true }
                    Key.DirectionRight -> { step(1); true }
                    Key.Escape -> { onClose(); true }
                    else -> false
                }
            }.focusRequester(focus).focusable()
            .draggable(
                rememberDraggableState { d -> scope.launch { pull.snapTo(pull.value + d) } }, Orientation.Vertical, enabled = !close,
                onDragStopped = { speed -> if (abs(pull.value) > far || abs(speed) > 2_400f) onClose() else pull.animateTo(0f) },
            ),
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize().graphicsLayer { translationY = pull.value }, beyondViewportPageCount = 1, pageSpacing = 16.dp, userScrollEnabled = !close) { i ->
            val small = look(v.pictures[i], SMALL)
            val image = look(v.pictures[i], 0).image ?: small.image
            val label = s(Res.string.picture_place, i + 1, v.pictures.size)
            Closer(i == pager.currentPage, image, label, { if (i == pager.currentPage) close = it }, onClose)
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(10.dp)) {
            Round(Icons.Close, s(Res.string.close), Modifier.align(Alignment.TopEnd), onClick = onClose)
            if (v.pictures.size > 1) {
                Text(title, Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = Color.White, style = MaterialTheme.typography.labelMedium)
                if (!LocalCompact.current) {
                    Round(Icons.Forward, s(Res.string.picture_before), Modifier.align(Alignment.CenterStart).rotate(180f), pager.currentPage > 0) { step(-1) }
                    Round(Icons.Forward, s(Res.string.picture_after), Modifier.align(Alignment.CenterEnd), pager.currentPage < v.pictures.lastIndex) { step(1) }
                }
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, modifier: Modifier, shown: Boolean = true, onClick: () -> Unit) {
    if (shown) Surface(onClick, modifier.size(48.dp).semantics { contentDescription = label; role = Role.Button }, shape = CircleShape, color = Color.White.copy(alpha = 0.16f), contentColor = Color.White) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp)) }
    }
}

/**
 * A picture one can come closer to. At its normal size one finger belongs to the pages around it; closer in it moves the picture,
 * never past its edge. [onClose] is a tap beside the picture.
 */
@Composable
private fun Closer(active: Boolean, image: ImageBitmap?, label: String, onCloser: (Boolean) -> Unit, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var room by remember { mutableStateOf(Size.Zero) }
    val leave by rememberUpdatedState(onClose)
    val tell by rememberUpdatedState(onCloser)
    // How large the picture is inside the window before any zoom.
    val shown = image?.let { val k = minOf(room.width / it.width, room.height / it.height); Size(it.width * k, it.height * k) } ?: Size.Zero
    val size by rememberUpdatedState(shown)
    fun move(to: Float, at: Offset, by: Offset) {
        val next = to.coerceIn(1f, 5f)
        val middle = Offset(room.width / 2, room.height / 2)
        // What is under the fingers stays there.
        val moved = (shift + middle - at) * (next / scale) + at - middle + by
        val x = ((size.width * next - room.width) / 2).coerceAtLeast(0f)
        val y = ((size.height * next - room.height) / 2).coerceAtLeast(0f)
        scale = next
        shift = Offset(moved.x.coerceIn(-x, x), moved.y.coerceIn(-y, y))
        tell(next > 1f)
    }
    LaunchedEffect(active) { if (!active) { scale = 1f; shift = Offset.Zero } }
    Box(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { if (room != it.toSize()) { room = it.toSize(); scale = 1f; shift = Offset.Zero; tell(false) } }.pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = { at -> if (scale > 1f) { scale = 1f; shift = Offset.Zero; tell(false) } else move(2.5f, at, Offset.Zero) },
                onTap = { at -> if (scale == 1f && (abs(at.x - room.width / 2) > size.width / 2 || abs(at.y - room.height / 2) > size.height / 2)) leave() },
            )
        }.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val e = awaitPointerEvent()
                    if (e.changes.count { it.pressed } > 1 || scale > 1f) {
                        val at = e.calculateCentroid().let { if (it == Offset.Unspecified) Offset(room.width / 2, room.height / 2) else it }
                        move(scale * e.calculateZoom(), at, e.calculatePan())
                        e.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                } while (e.changes.any { it.pressed })
            }
        },
        Alignment.Center,
    ) {
        if (image != null) Image(image, label, Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = shift.x; translationY = shift.y }, contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
        else LoadingIndicator(color = Color.White)
    }
}
