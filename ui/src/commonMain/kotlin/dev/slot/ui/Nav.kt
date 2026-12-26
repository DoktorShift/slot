package dev.slot.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import dev.slot.core.platform.PickedFile

sealed interface Route {
    data object Home : Route
    /** Reads a file and decides with the person what happens to its seal. */
    class Check(val file: PickedFile) : Route
    /** A message for the AI that wrote the app. [appId]: the app it makes the next version of. */
    data class Pack(val appId: String? = null) : Route
    /** Everything between a checked file and pressing publish. */
    data class Setup(val appId: String) : Route
    data class Edit(val appId: String) : Route
    data class App(val appId: String) : Route
    data class Insights(val appId: String) : Route
    data class Comments(val appId: String, val version: String? = null, val thread: String? = null, val unanswered: Boolean = false, val match: String? = null) : Route
    data class Progress(val appId: String) : Route
    data object Profiles : Route
    data class Profile(val id: String) : Route
    data class Thanks(val profileId: String) : Route
    /** [forApp]: the app that is assigned to the new profile. */
    data class Connect(val forApp: String? = null) : Route
    /** Everything about the recovery file on one page. */
    data object Safety : Route
    /** [anew]: with a new password. */
    data class SaveRecovery(val anew: Boolean = false) : Route
    data object CopyRecovery : Route
    data object TryRecovery : Route
    data class Restore(val file: PickedFile? = null) : Route
    data object Settings : Route
}

/** The three places the bar at the bottom of a phone leads to. */
val Route.isTop: Boolean get() = this == Route.Home || this == Route.Profiles || this == Route.Settings

/** One visit to a route. What was scrolled or opened there is remembered under its [id]. */
class Place(val route: Route, val id: Int, val depth: Int)

/** False for a page that only shows through during a back gesture or a transition. Such a page never navigates. */
val LocalActive = compositionLocalOf { true }

class Navigator {
    private val stack = mutableStateListOf(Place(Route.Home, 0, 0))
    private var visits = 0
    val place: Place get() = stack.last()
    val previous: Place? get() = stack.getOrNull(stack.size - 2)
    val current: Route get() = place.route
    val canGoBack: Boolean get() = stack.size > 1

    /** Counts presses on the place one is at already, which take a page back to its top. */
    var again by mutableIntStateOf(0)
        private set

    // The top places are always the same visit, so switching between them keeps where one was.
    private fun visit(r: Route, depth: Int) = Place(r, when (r) { Route.Home -> 0; Route.Profiles -> -1; Route.Settings -> -2; else -> ++visits }, depth)

    fun go(r: Route) {
        if (r != current) stack.add(visit(r, stack.size))
    }

    /** Replaces the current step, so that going back doesn't reopen a finished one. */
    fun swap(r: Route) {
        stack[stack.lastIndex] = visit(r, stack.lastIndex)
    }

    /** Switches to a top-level place. Its only way back is home. */
    fun root(r: Route) {
        if (r == current) { again++; return }
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (r != Route.Home) stack.add(visit(r, 1))
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}
