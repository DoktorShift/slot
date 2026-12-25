package dev.slot.core.publish

import dev.slot.core.model.Release

/**
 * Version numbers as people read them. Phones compare the build number, which slot looks after by
 * itself. This one is only for eyes, so it can follow what changed instead of what a tool wrote.
 */
object Versions {
    /** The next number after a small fix, something new, and a big change. */
    data class Next(val fix: String, val feature: String, val major: String) {
        val all get() = listOf(fix, feature, major)
    }

    private val NUMBERS = Regex("^[vV]?(\\d{1,6})(?:\\.(\\d{1,6}))?(?:\\.(\\d{1,6}))?(?![\\d.])")

    /** Null when [current] isn't made of numbers. Two-part numbers stay short where they can. */
    fun next(current: String): Next? {
        val m = NUMBERS.find(current.trim()) ?: return null
        val (a, b, c) = m.groupValues.drop(1).map { it.toIntOrNull() }
        val end = if (c != null) ".0" else ""
        return Next("$a.${b ?: 0}.${(c ?: 0) + 1}", "$a.${(b ?: 0) + 1}$end", "${a!! + 1}.0$end")
    }

    /** True when another release already carries this name. Two alike would leave people guessing. */
    fun taken(name: String, build: Long, history: List<Release>) = history.any { it.versionName.equals(name.trim(), ignoreCase = true) && it.versionCode != build }

    /** A free name for [build] when the file repeats an old one, as many app tools do. */
    fun free(name: String, build: Long, history: List<Release>): String {
        if (!taken(name, build, history)) return name
        var next = name
        repeat(200) {
            next = next(next)?.fix ?: return "$name+$build"
            if (!taken(next, build, history)) return next
        }
        return "$name+$build"
    }

    fun clean(typed: String) = typed.filter { !it.isWhitespace() && it != '@' && it != '/' }.take(24)
}
