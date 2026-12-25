package dev.slot.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.slot.core.platform.PickedFile

sealed interface Route {
    data object Home : Route
    /** Reads a file and decides with the person what happens to its seal. */
    class Check(val file: PickedFile) : Route
    /** Everything between a checked file and pressing publish. */
    data class Setup(val appId: String) : Route
    data class Edit(val appId: String) : Route
    data class App(val appId: String) : Route
    data class Progress(val appId: String) : Route
    data object Profiles : Route
    data class Profile(val id: String) : Route
    data class Thanks(val profileId: String) : Route
    /** [forApp]: the app that is assigned to the new profile. */
    data class Connect(val forApp: String? = null) : Route
    data object SaveRecovery : Route
    data class Restore(val file: PickedFile? = null) : Route
    data object Settings : Route
}

class Navigator {
    private val stack = mutableStateListOf<Route>(Route.Home)
    val current: Route get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    /** Decides the direction of the transition. */
    var forward by mutableStateOf(true)
        private set

    fun go(r: Route) {
        if (r == current) return
        forward = true
        stack.add(r)
    }

    /** Replaces the current step, so that going back doesn't reopen a finished one. */
    fun swap(r: Route) {
        forward = true
        stack[stack.lastIndex] = r
    }

    /** Switches to a top-level place. Its only way back is home. */
    fun root(r: Route) {
        if (r == current) return
        forward = true
        stack.clear()
        stack.add(Route.Home)
        if (r != Route.Home) stack.add(r)
    }

    fun back() {
        if (stack.size > 1) {
            forward = false
            stack.removeAt(stack.lastIndex)
        }
    }
}
