package dev.slot.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Safety
import dev.slot.core.model.SlotState
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Slot
import dev.slot.ui.res.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** The whole app. [opened] brings files the system hands over; [onUi] gives a menu bar access to the same actions. */
@Composable
fun SlotWindow(slot: Slot, host: Host, opened: Flow<PickedFile> = emptyFlow(), showApp: Flow<String> = emptyFlow(), onUi: (Ui) -> Unit = {}) {
    val state by slot.state.collectAsState()
    val loaded by slot.loaded.collectAsState()
    val scope = rememberCoroutineScope()
    val snacks = remember { SnackbarHostState() }
    val ui = remember(slot, host) { Ui(slot, host, scope, snacks).also(onUi) }
    LaunchedEffect(slot) { slot.load(); slot.keepTending() }
    LaunchedEffect(loaded) { if (loaded) opened.collect(ui::receive) }
    LaunchedEffect(loaded) { if (loaded) showApp.collect { id -> if (id.isEmpty()) ui.addFile() else slot.state.value.app(id)?.let { ui.openApp(it, afresh = true) } } }
    Tidings(slot, host, ui)
    SlotTheme(state.settings.theme, state.settings.reduceMotion || systemCalm()) {
        CompositionLocalProvider(LocalSlot provides slot, LocalHost provides host, LocalUi provides ui) {
            var hovering by remember { mutableStateOf(false) }
            Surface(
                Modifier.fillMaxSize().fileDrop({ hovering = it }) { files -> files.firstOrNull()?.let(ui::receive) }.onKeyEvent { e ->
                    val command = e.isMetaPressed || e.isCtrlPressed
                    when {
                        e.type != KeyEventType.KeyDown -> false
                        e.key == Key.Escape && ui.viewing != null -> { ui.viewing = null; true }
                        e.key == Key.Escape && ui.nav.canGoBack -> { ui.nav.back(); true }
                        command && e.key == Key.O -> { ui.addFile(); true }
                        command && e.key == Key.Comma -> { ui.nav.root(Route.Settings); true }
                        else -> false
                    }
                },
            ) {
                val viewing = ui.viewing
                // Whoever listens to the screen hears only the picture that is open.
                if (loaded) Box(if (viewing != null) Modifier.clearAndSetSemantics {} else Modifier) { Shell(ui, state) }
                Approval(slot, ui)
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), Alignment.TopCenter) { ApprovalPill(ui) }
                Crossfade(viewing) { v -> if (v != null) CompositionLocalProvider(LocalCompact provides (LocalWindowInfo.current.containerDpSize.width < 600.dp)) { Viewer(v) { ui.viewing = null } } }
                AnimatedVisibility(hovering, enter = fadeIn(), exit = fadeOut()) { DropCurtain() }
                val lift by animateDpAsState(ui.lift)
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp).padding(bottom = lift), Alignment.BottomCenter) {
                    SnackbarHost(snacks) { Snackbar(it, Modifier.widthIn(max = 520.dp), shape = MaterialTheme.shapes.medium) }
                }
            }
        }
    }
}

/** Some signers ask for a confirmation on their own page. slot names the page and leaves the decision to the person. */
@Composable
private fun Approval(slot: Slot, ui: Ui) {
    val page by slot.signers.approvalPage.collectAsState()
    val url = page ?: return
    fun close() { slot.signers.approvalPage.compareAndSet(url, null) }
    Dialog(s(Res.string.approval_title), ::close, s(Res.string.approval_open), { ui.host.open(url); close() }) {
        Lead(s(Res.string.approval_body, url.removePrefix("https://").substringBefore('/').substringAfterLast('@')))
    }
}

/** Tells the person about results while they're doing something else. */
@Composable
private fun Tidings(slot: Slot, host: Host, ui: Ui) {
    LaunchedEffect(slot) {
        var before = slot.state.value
        slot.state.collect { s ->
            // Whoever watches an app on its way sees it there.
            for ((app, words) in news(before, s)) if (app.job?.finished == true || ui.nav.current != Route.Progress(app.id)) host.notify(words)
            before = s
        }
    }
}

@Composable
private fun DropCurtain() = Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).padding(20.dp).border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge), Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.File, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Text(s(Res.string.drop_here), style = MaterialTheme.typography.headlineSmall)
    }
}

/** True on a phone, or in a window as narrow as one: full-width buttons, sheets from below, a bar at the bottom. */
val LocalCompact = staticCompositionLocalOf { false }

private val BAR = 64.dp

@Composable
private fun Shell(ui: Ui, state: SlotState) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val place = ui.nav.place
    val route = place.route
    val apps = state.apps
    val settings = state.settings
    val first = apps.isEmpty() && state.profiles.isEmpty()
    val wide = maxWidth >= 900.dp && !first
    val bar = maxWidth < 900.dp && !first
    val compact = maxWidth < 600.dp
    val calm = LocalCalm.current
    val pages = rememberSaveableStateHolder()
    val seek = remember { SeekableTransitionState(place) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(place) { if (seek.currentState !== place || seek.targetState !== place) seek.animateTo(place) }
    // The page behind shows through while the finger is still deciding.
    BackPress(
        ui.nav.canGoBack || ui.viewing != null,
        onPreview = { share -> if (ui.viewing == null) ui.nav.previous?.let { seek.seekTo(share.coerceIn(0f, 1f), it) } },
        onCancel = { if (ui.viewing == null) scope.launch { seek.animateTo(ui.nav.place) } },
        onBack = { if (ui.viewing != null) ui.viewing = null else ui.nav.back(); ui.nav.canGoBack },
    )
    LaunchedEffect(state.recovery.secretsVersion, state.recovery.place) {
        val r = ui.slot.state.value.recovery
        if (r.current || r.place == null) return@LaunchedEffect
        if (ui.slot.renewRecovery(ui.host::kept, ui.host::renew)) ui.say(Res.string.recovery_renewed) else ui.unrenewed = r.secretsVersion
    }
    CompositionLocalProvider(LocalWide provides wide, LocalCompact provides compact) {
        ui.asking?.let { LinkCheck(it) { ui.asking = null } }
        Row(Modifier.fillMaxSize()) {
            if (wide) Sidebar(ui, state, route)
            Box(Modifier.weight(1f).fillMaxHeight()) {
                rememberTransition(seek).AnimatedContent(
                    Modifier.fillMaxSize(), { travel(compact, calm) }, contentKey = { it.id },
                ) { p ->
                    pages.SaveableStateProvider(p.id) {
                        CompositionLocalProvider(LocalActive provides (p === ui.nav.place), LocalBarBelow provides if (bar && p.route.isTop) BAR else 0.dp) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { Screen(ui, p.route) }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(bar && route.isTop, Modifier.align(Alignment.BottomCenter), enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                    ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        BarItem(route == Route.Home, Icons.Apps, s(Res.string.your_apps)) { ui.nav.root(Route.Home) }
                        BarItem(route == Route.Profiles, Icons.People, s(Res.string.profiles)) { ui.nav.root(Route.Profiles) }
                        BarItem(route == Route.Settings, Icons.Settings, s(Res.string.settings)) { ui.nav.root(Route.Settings) }
                    }
                }
            }
        }
    }
}

/** Deeper pages come in from the side and leave the way they came. Neighbouring places just change. */
private fun AnimatedContentTransitionScope<Place>.travel(compact: Boolean, calm: Boolean): ContentTransform {
    val from = initialState
    val to = targetState
    val beside = from.depth == to.depth && from.route.isTop == to.route.isTop || from.route.isTop && to.route.isTop
    if (calm || beside) return fadeIn(tween(180)) togetherWith fadeOut(tween(90))
    val on = to.depth > from.depth || to.depth == from.depth && to.id > from.id
    if (!compact) {
        val d = if (on) 1 else -1
        return (fadeIn() + slideInHorizontally { d * it / 16 }) togetherWith (fadeOut() + slideOutHorizontally { -d * it / 24 })
    }
    val glide = spring(dampingRatio = 1f, stiffness = 420f, visibilityThreshold = IntOffset.VisibilityThreshold)
    val move = if (on) slideInHorizontally(glide) { it } togetherWith slideOutHorizontally(glide) { -it / 4 }
    else slideInHorizontally(glide) { -it / 4 } togetherWith slideOutHorizontally(glide) { it }
    return ContentTransform(move.targetContentEnter, move.initialContentExit, to.depth.toFloat(), null)
}

@Composable
private fun BarItem(on: Boolean, icon: ImageVector, text: String, go: () -> Unit) =
    ShortNavigationBarItem(on, go, { Icon(icon, null, Modifier.size(22.dp)) }, { Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1) })

/** How much of a page the bar at the bottom covers. */
private val LocalBarBelow = staticCompositionLocalOf { 0.dp }

/** True when the sidebar is there, which already offers what the top of a page would repeat. */
val LocalWide = staticCompositionLocalOf { false }

@Composable
private fun Sidebar(ui: Ui, state: SlotState, route: Route) {
    val at = when (route) {
        is Route.App -> route.appId; is Route.Insights -> route.appId; is Route.Comments -> route.appId; is Route.Progress -> route.appId; is Route.Setup -> route.appId; is Route.Edit -> route.appId; is Route.Pack -> route.appId; else -> null
    }
    Column(Modifier.width(256.dp).fillMaxHeight().background(LocalExtra.current.sidebar).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 14.dp)) {
        Spacer(Modifier.height(titleBarHeight()))
        SideItem(route == Route.Home, s(Res.string.your_apps), { ui.nav.root(Route.Home) }) { Icon(Icons.Apps, null, Modifier.size(21.dp)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp), Arrangement.spacedBy(1.dp)) {
            for (a in state.apps.filter { !it.removed }) SideItem(at == a.id, a.name, { ui.openApp(a, afresh = true) }, dot = attention(a, state.profile(a.profileId))) { AppIcon(a.icon(), a.name, a.id, 24.dp) }
            SideItem(false, s(Res.string.add_app), ui::addFile) { Icon(Icons.Plus, null, Modifier.size(21.dp)) }
        }
        SideItem(route == Route.Profiles || route is Route.Profile || route is Route.Thanks, s(Res.string.profiles), { ui.nav.root(Route.Profiles) }) { Icon(Icons.People, null, Modifier.size(21.dp)) }
        SideItem(route == Route.Settings, s(Res.string.settings), { ui.nav.root(Route.Settings) }) { Icon(Icons.Settings, null, Modifier.size(21.dp)) }
    }
}

@Composable
private fun SideItem(on: Boolean, text: String, onClick: () -> Unit, dot: Tone? = null, icon: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val x = LocalExtra.current
    Surface(onClick, Modifier.fillMaxWidth().heightIn(min = 42.dp).semantics { selected = on }, shape = MaterialTheme.shapes.small, color = if (on) c.secondaryContainer else Color.Transparent, contentColor = if (on) c.onSecondaryContainer else c.onSurface) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Box(Modifier.size(24.dp), Alignment.Center) { icon() }
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            dot?.let { Box(Modifier.size(8.dp).background(when (it) { Tone.Bad -> c.error; Tone.Warn -> x.warn; Tone.Good -> x.good; else -> c.primary }, CircleShape)) }
        }
    }
}

/**
 * One scrolling column with a comfortable measure. Its [title] moves into the bar once it has scrolled away; [barTitle] does so for
 * pages that open with something else. On the top pages of a phone the title stands in the bar from the start and shrinks there.
 *
 * What a page is for always stands in the same place: [footer] at the bottom of a phone, where the thumb is, and at the top right
 * elsewhere. [action] is at the bottom of a phone too and follows the text elsewhere.
 */
@Composable
fun Page(
    title: String? = null, barTitle: String? = title, back: Boolean = LocalUi.current.nav.canGoBack, width: Dp = 660.dp, centered: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}, footer: (@Composable () -> Unit)? = null, action: (@Composable () -> Unit)? = null,
    fab: (@Composable (expanded: Boolean) -> Unit)? = null, onRefresh: (suspend () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val ui = LocalUi.current
    val compact = LocalCompact.current
    val active = LocalActive.current
    val density = LocalDensity.current
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    val covered = LocalBarBelow.current
    val typing = compact && WindowInsets.ime.getBottom(density) > 0
    // While typing, the keyboard is all that stands at the bottom, so nothing goes out by a slip of the thumb.
    val bottom = (footer ?: action)?.takeIf { compact && !typing }
    val moved by remember { derivedStateOf { scroll.value > with(density) { 6.dp.toPx() } } }
    val gone by remember { derivedStateOf { scroll.value > with(density) { 52.dp.toPx() } } }
    LaunchedEffect(ui.nav.again) { if (active && ui.nav.again > 0) scroll.animateScrollTo(0) }

    Column(Modifier.fillMaxSize().imePadding().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        val top = ui.nav.place.route.isTop && !back
        val large = title?.takeIf { top && compact }
        val barColor by animateColorAsState(if (moved && compact) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface)
        Row(
            Modifier.fillMaxWidth().background(barColor).statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 6.dp).heightIn(min = if (large != null) 68.dp else 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // With the sidebar in sight, the way back from its own places is already there.
            val listed = LocalWide.current && ui.nav.place.depth <= 1 && (ui.nav.current is Route.App || ui.nav.current is Route.Progress || ui.nav.current is Route.Setup)
            if (back && !listed) IconAction(Icons.Back, s(Res.string.back), onClick = ui.nav::back) else Spacer(Modifier.width(14.dp))
            if (large != null) Text(
                large, Modifier.weight(1f).semantics { heading() }.graphicsLayer {
                    val k = 1f - 0.34f * (scroll.value / 44.dp.toPx()).coerceIn(0f, 1f)
                    scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0.5f)
                }, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            ) else Box(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                androidx.compose.animation.AnimatedVisibility(gone && barTitle != null, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
                    Text(barTitle.orEmpty(), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (footer != null && !compact) CompositionLocalProvider(LocalToolbar provides true) { footer() }
            actions()
            if (!compact) Spacer(Modifier.width(10.dp))
        }
        val body: @Composable () -> Unit = {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val tall = maxHeight
                Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.widthIn(max = width).fillMaxWidth().then(if (centered) Modifier.heightIn(min = tall) else Modifier)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = PageEdge).padding(top = 4.dp, bottom = 32.dp + covered + if (fab != null) 76.dp else 0.dp)
                            .then(if (bottom == null) Modifier.navigationBarsPadding() else Modifier),
                        verticalArrangement = if (centered) Arrangement.spacedBy(24.dp, Alignment.CenterVertically) else Arrangement.spacedBy(24.dp),
                    ) {
                        if (large == null) title?.let { Title(it) }
                        content()
                        if (action != null && !compact) action()
                    }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (onRefresh != null && compact) {
                var busy by remember { mutableStateOf(false) }
                PullToRefreshBox(busy, { busy = true; ui.run { try { onRefresh() } finally { busy = false } } }) { body() }
            } else body()
            fab?.let { Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 16.dp + covered)) { it(!moved) } }
        }
        bottom?.let {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // The line says that there is more to see below it, and goes away when there isn't.
                if (scroll.canScrollForward) Line() else Spacer(Modifier.height(1.dp))
                Box(Modifier.widthIn(max = width).fillMaxWidth().padding(horizontal = PageEdge, vertical = 12.dp).navigationBarsPadding()) { it() }
            }
        }
    }
    // Messages appear above whatever stands at the bottom of this page.
    val lift = covered + (if (fab != null) 72.dp else 0.dp) + if (bottom != null) 84.dp else 0.dp
    LaunchedEffect(active, lift) { if (active) ui.lift = lift }
}

/** The margin beside a page's column. */
val PageEdge: Dp @Composable get() = if (LocalCompact.current) 20.dp else 28.dp

@Composable
private fun Screen(ui: Ui, r: Route) {
    val state by ui.slot.state.collectAsState()
    /** An app can disappear while its page is open, for example when its draft is discarded. */
    @Composable
    fun app(id: String, show: @Composable (SlotApp) -> Unit) {
        val a = state.app(id)
        val active = LocalActive.current
        if (a != null) show(a) else LaunchedEffect(id, active) { if (active) ui.nav.root(Route.Home) }
    }
    when (r) {
        Route.Home -> HomeScreen(state)
        is Route.Check -> CheckScreen(r.file)
        is Route.Pack -> PackScreen(r.appId?.let { state.app(it) }, state)
        is Route.Setup -> app(r.appId) { SetupScreen(it, state) }
        is Route.Edit -> app(r.appId) { EditScreen(it, state) }
        is Route.App -> app(r.appId) { AppScreen(it, state) }
        is Route.Comments -> app(r.appId) { CommentsScreen(it, state.profile(it.profileId), r) }
        is Route.Insights -> app(r.appId) { InsightsScreen(it, state.profile(it.profileId)) }
        is Route.Progress -> app(r.appId) { ProgressScreen(it, state) }
        Route.Profiles -> ProfilesScreen(state)
        is Route.Profile -> ProfileScreen(r.id, state)
        is Route.Thanks -> ThanksScreen(r.profileId, state)
        is Route.Connect -> ConnectScreen(r.forApp)
        Route.Safety -> SafetyScreen(state)
        is Route.SaveRecovery -> RecoverySaver(r.anew) {
            // The first file goes straight on to the copy elsewhere, while the person is at it.
            if (ui.slot.state.value.recovery.safety == Safety.OnlyHere) ui.nav.swap(Route.CopyRecovery) else ui.nav.back()
        }
        Route.CopyRecovery -> CopySaver(state) { ui.nav.back() }
        Route.TryRecovery -> TryScreen()
        is Route.Restore -> RestoreScreen(r.file)
        Route.Settings -> SettingsScreen(state)
    }
}

/** The colour of the small mark beside an app, or null when all is quiet. */
fun attention(a: SlotApp, p: Profile?): Tone? = when {
    a.job?.trouble?.needsPerson == true -> Tone.Bad
    a.atDoor(p) -> if (p?.admission?.askedAt == null) Tone.Warn else Tone.Neutral
    a.job != null -> if (a.job!!.finished) Tone.Good else Tone.Neutral
    a.missing -> Tone.Warn
    a.draft != null -> Tone.Neutral
    else -> null
}
