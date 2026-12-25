package dev.slot.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.slot.core.model.Settings
import dev.slot.core.model.SlotApp
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Slot
import dev.slot.ui.res.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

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
    LaunchedEffect(loaded) { if (loaded) showApp.collect { id -> slot.state.value.app(id)?.let(ui::openApp) } }
    Tidings(slot, host, ui)
    SlotTheme(state.settings.theme, state.settings.reduceMotion || systemCalm()) {
        CompositionLocalProvider(LocalSlot provides slot, LocalHost provides host, LocalUi provides ui) {
            var hovering by remember { mutableStateOf(false) }
            BackPress(ui.nav.canGoBack) { ui.nav.back() }
            Surface(
                Modifier.fillMaxSize().fileDrop({ hovering = it }) { files -> files.firstOrNull()?.let(ui::receive) }.onKeyEvent { e ->
                    val command = e.isMetaPressed || e.isCtrlPressed
                    when {
                        e.type != KeyEventType.KeyDown -> false
                        e.key == Key.Escape && ui.nav.canGoBack -> { ui.nav.back(); true }
                        command && e.key == Key.O -> { ui.addFile(); true }
                        command && e.key == Key.Comma -> { ui.nav.root(Route.Settings); true }
                        else -> false
                    }
                },
            ) {
                if (loaded) Shell(ui, state.apps, state.settings)
                Approval(slot, ui)
                AnimatedVisibility(hovering, enter = fadeIn(), exit = fadeOut()) { DropCurtain() }
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), Alignment.BottomCenter) {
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
        var before = emptyMap<String, Pair<Boolean, Boolean>>()
        slot.state.collect { s ->
            val now = s.apps.associate { a -> a.id to ((a.job?.finished == true) to (a.job?.trouble?.automatic == false)) }
            for (a in s.apps) {
                val old = before[a.id] ?: continue
                val new = now.getValue(a.id)
                val watching = ui.nav.current == Route.Progress(a.id)
                if (new.first && !old.first) host.notify(org.jetbrains.compose.resources.getString(Res.string.notify_live, a.name))
                else if (new.second && !old.second && !watching) host.notify(org.jetbrains.compose.resources.getString(Res.string.notify_attention, a.name))
            }
            before = now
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

@Composable
private fun Shell(ui: Ui, apps: List<SlotApp>, settings: Settings) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val route = ui.nav.current
    val first = apps.isEmpty() && ui.slot.state.value.profiles.isEmpty()
    val wide = maxWidth >= 900.dp
    val top = route == Route.Home || route == Route.Profiles || route == Route.Settings
    CompositionLocalProvider(LocalWide provides (wide && !first)) { Row(Modifier.fillMaxSize()) {
        if (wide && !first) Sidebar(ui, apps, route)
        Column(Modifier.weight(1f)) {
            val calm = LocalCalm.current
            AnimatedContent(
                route, Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (calm) fadeIn() togetherWith fadeOut()
                    else {
                        val d = if (ui.nav.forward) 1 else -1
                        (fadeIn() + slideInHorizontally { d * it / 14 }) togetherWith (fadeOut() + slideOutHorizontally { -d * it / 22 })
                    }
                },
                // A changed file or step is a new page; the same page keeps its state.
                contentKey = { it },
            ) { r -> Screen(ui, r) }
            if (!wide && !first && top) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                BarItem(route == Route.Home, Icons.Apps, s(Res.string.your_apps)) { ui.nav.root(Route.Home) }
                BarItem(route == Route.Profiles, Icons.People, s(Res.string.profiles)) { ui.nav.root(Route.Profiles) }
                BarItem(route == Route.Settings, Icons.Settings, s(Res.string.settings)) { ui.nav.root(Route.Settings) }
            }
        }
    } }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(on: Boolean, icon: ImageVector, text: String, go: () -> Unit) =
    NavigationBarItem(on, go, { Icon(icon, null, Modifier.size(22.dp)) }, label = { Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1) })

/** True when the sidebar is there, which already offers what the top of a page would repeat. */
val LocalWide = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun Sidebar(ui: Ui, apps: List<SlotApp>, route: Route) {
    val at = when (route) {
        is Route.App -> route.appId; is Route.Progress -> route.appId; is Route.Setup -> route.appId; is Route.Edit -> route.appId; else -> null
    }
    Column(Modifier.width(256.dp).fillMaxHeight().background(LocalExtra.current.sidebar).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 14.dp)) {
        Spacer(Modifier.height(titleBarHeight()))
        SideItem(route == Route.Home, s(Res.string.your_apps), { ui.nav.root(Route.Home) }) { Icon(Icons.Apps, null, Modifier.size(21.dp)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp), Arrangement.spacedBy(1.dp)) {
            for (a in apps.filter { !it.removed }) SideItem(at == a.id, a.name, { ui.openApp(a) }, dot = attention(a)) { AppIcon(a.icon(), a.name, a.id, 24.dp) }
        }
        SideItem(false, s(Res.string.add_app), ui::addFile) { Icon(Icons.Plus, null, Modifier.size(21.dp)) }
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
            dot?.let { Box(Modifier.size(8.dp).background(when (it) { Tone.Bad -> c.error; Tone.Warn -> x.warn; Tone.Good -> x.good; else -> c.primary }, androidx.compose.foundation.shape.CircleShape)) }
        }
    }
}

/** One scrolling column with a comfortable measure. [footer] stays in reach at the bottom. */
@Composable
fun Page(
    modifier: Modifier = Modifier, title: String? = null, back: Boolean = LocalUi.current.nav.canGoBack, width: Dp = 660.dp, centered: Boolean = false,
    actions: @Composable () -> Unit = {}, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val ui = LocalUi.current
    Column(modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 8.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            if (back) IconButton(ui.nav::back) { Icon(Icons.Back, s(Res.string.back), Modifier.size(22.dp)) } else Spacer(Modifier.width(14.dp))
            Spacer(Modifier.weight(1f))
            actions()
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val tall = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.widthIn(max = width).fillMaxWidth().then(if (centered) Modifier.heightIn(min = tall) else Modifier).padding(horizontal = 24.dp).padding(top = 6.dp, bottom = 36.dp)
                        .then(if (footer == null) Modifier.navigationBarsPadding() else Modifier),
                    verticalArrangement = if (centered) Arrangement.spacedBy(22.dp, Alignment.CenterVertically) else Arrangement.spacedBy(22.dp),
                ) {
                    title?.let { Title(it) }
                    content()
                }
            }
        }
        footer?.let {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 0.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Line()
                    Box(Modifier.widthIn(max = width).fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).navigationBarsPadding()) { it() }
                }
            }
        }
    }
}

@Composable
private fun Screen(ui: Ui, r: Route) {
    val state by ui.slot.state.collectAsState()
    /** An app can disappear while its page is open, for example when its draft is discarded. */
    @Composable
    fun app(id: String, show: @Composable (SlotApp) -> Unit) {
        val a = state.app(id)
        if (a != null) show(a) else LaunchedEffect(id) { if (ui.nav.current == r) ui.nav.root(Route.Home) }
    }
    when (r) {
        Route.Home -> HomeScreen(state)
        is Route.Check -> CheckScreen(r.file)
        is Route.Setup -> app(r.appId) { SetupScreen(it, state) }
        is Route.Edit -> app(r.appId) { EditScreen(it, state) }
        is Route.App -> app(r.appId) { AppScreen(it, state) }
        is Route.Progress -> app(r.appId) { ProgressScreen(it, state) }
        Route.Profiles -> ProfilesScreen(state)
        is Route.Profile -> ProfileScreen(r.id, state)
        is Route.Thanks -> ThanksScreen(r.profileId, state)
        is Route.Connect -> ConnectScreen(r.forApp)
        Route.SaveRecovery -> Page { RecoverySaver(state, onSaved = { ui.nav.back() }) }
        is Route.Restore -> RestoreScreen(r.file)
        Route.Settings -> SettingsScreen(state)
    }
}

/** The colour of the small mark beside an app, or null when all is quiet. */
fun attention(a: SlotApp): Tone? = when {
    a.job?.trouble?.automatic == false -> Tone.Bad
    a.job?.trouble == dev.slot.core.model.Trouble.NotAdmitted -> Tone.Warn
    a.job != null -> if (a.job!!.finished) Tone.Good else Tone.Neutral
    a.missing -> Tone.Warn
    a.draft != null -> Tone.Neutral
    else -> null
}
