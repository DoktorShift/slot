package dev.slot.core.publish

import dev.slot.core.model.Release

/** The ways to name versions. Whoever doesn't care for numbers with points needn't have any. */
enum class Naming {
    /** 1, 2, 3 */
    Count,
    /** 2026.12, 2027.1 */
    Month,
    /** 1.0, 1.0.1, 1.1, 2.0 */
    Steps,
    /** 981549, the number of the newest Bitcoin block */
    Block,
    /** Spring, First light */
    Words,
}

/**
 * Version names as people read them. Phones compare the build number, which slot looks after by
 * itself. This one is only for eyes, so it can follow what changed instead of what a tool wrote.
 *
 * A name is a number, words, or a number with words after it, as in 1.3 Lima.
 */
object Versions {
    /** The next number after a small fix, something new, and a big change. */
    data class Next(val fix: String, val feature: String, val major: String) {
        val all get() = listOf(fix, feature, major)
    }

    private val NUMBERS = Regex("^[vV]?(\\d{1,6})(?:\\.(\\d{1,6}))?(?:\\.(\\d{1,6}))?(?![\\d.])")

    /** Six or seven digits in the range the Bitcoin chain passes through between mid 2025 and about 2031. */
    val BLOCKS = 900_000L..1_199_999L

    /** From A to Z, short, and written the same in every language slot speaks. */
    val CITIES = listOf(
        "Amsterdam", "Bergen", "Cartagena", "Dakar", "Edinburgh", "Fukuoka", "Granada", "Helsinki", "Izmir", "Jakarta", "Kyoto", "Lima", "Montreal",
        "Nairobi", "Oslo", "Porto", "Quito", "Rosario", "Santiago", "Tallinn", "Utrecht", "Valencia", "Windhoek", "Xalapa", "York", "Zagreb",
    )

    private val TITLED = Regex("^([vV]?\\d+(?:\\.\\d+)*)\\s+([^\\d\\s(].*)$")
    private val EARLY = Regex("^(alpha|beta|rc|pre|preview|test|dev)\\b", RegexOption.IGNORE_CASE)
    private val COUNT = Regex("^[vV]?(\\d{1,4})$")
    private val MONTH = Regex("^20\\d\\d\\.(1[0-2]|0?[1-9])(\\.\\d{1,3})?$")

    /** The number, and the words after it. Either can be empty. */
    fun split(name: String): Pair<String, String> {
        val all = name.trim()
        TITLED.find(all)?.let { return it.groupValues[1] to it.groupValues[2] }
        return if (NUMBERS.find(all) != null) all to "" else "" to all
    }

    fun join(number: String, title: String) = "$number $title".trim()

    fun isCity(title: String) = CITIES.any { it.equals(title, ignoreCase = true) }

    /** The city after the last one used, from A to Z and then again. */
    fun city(history: List<Release>): String {
        val last = history.sortedByDescending { it.versionCode }.firstNotNullOfOrNull { r -> CITIES.indexOfFirst { it.equals(split(r.versionName).second, ignoreCase = true) }.takeIf { it >= 0 } }
        return CITIES[((last ?: -1) + 1) % CITIES.size]
    }

    fun naming(name: String): Naming = split(name).first.let {
        when {
            it.isEmpty() -> Naming.Words
            it.substringBefore('.').toLongOrNull() in BLOCKS -> Naming.Block
            MONTH.matches(it) -> Naming.Month
            COUNT.matches(it) -> Naming.Count
            else -> Naming.Steps
        }
    }

    /**
     * The next number in one of the ways, after everything in [history]. [now] is in seconds and [block] the newest block, where it is known.
     * Null for words, which only a person can find.
     */
    fun suggest(how: Naming, build: Long, history: List<Release>, now: Long, block: Long? = null): String? = when (how) {
        Naming.Count -> {
            // Also after 1.4.2 comes 2, so that it reads as newer. Years don't count.
            val last = history.mapNotNull { NUMBERS.find(it.versionName.trim())?.groupValues?.get(1)?.toIntOrNull() }.filter { it < 1900 }.maxOrNull() ?: 0
            "${last + 1}"
        }
        Naming.Month -> {
            val month = month(now)
            generateSequence(1) { it + 1 }.map { if (it == 1) month else "$month.$it" }.first { !used(it, build, history) }
        }
        Naming.Steps -> {
            val last = history.filter { naming(it.versionName) == Naming.Steps }.maxByOrNull { it.versionCode }?.let { split(it.versionName).first }
            free(last?.let { next(it)?.feature } ?: "${(suggest(Naming.Count, build, history, now)!!)}.0", build, history)
        }
        Naming.Block -> block?.let { b -> generateSequence(1) { it + 1 }.map { if (it == 1) "$b" else "$b.$it" }.first { !used(it, build, history) } }
        Naming.Words -> null
    }

    /** The way the last version was named. */
    fun way(history: List<Release>): Naming? = history.maxByOrNull { it.versionCode }?.let { naming(it.versionName) }

    /** What a new file is called at first: as its tool says, unless the person has chosen a way of their own before. */
    fun propose(name: String, build: Long, history: List<Release>, now: Long, block: Long? = null): String {
        val way = way(history)
        val chosen = way == Naming.Count || way == Naming.Month || way == Naming.Block
        val next = (if (chosen && way != naming(name)) suggest(way!!, build, history, now, block) else null) ?: free(name, build, history)
        val (number, title) = split(next)
        val (before, city) = split(history.maxByOrNull { it.versionCode }?.versionName.orEmpty())
        if (before.isEmpty() || !isCity(city) || number.isEmpty() || title.isNotEmpty()) return next
        return join(number, if (next(before)?.fix == number) city else city(history))
    }

    /** The next names after [current] by how much has changed. A fix stays in its city, anything bigger moves on to the next. */
    fun steps(current: String, history: List<Release>): Next? {
        val (number, title) = split(current)
        val next = next(number) ?: return null
        val new = if (isCity(title)) city(history) else ""
        return Next(join(next.fix, title), join(next.feature, new), join(next.major, new))
    }

    /** The year and month of a moment, as in 2026.12. */
    fun month(seconds: Long, ahead: Int = 0): String {
        // Days to a date, counted in years that begin in March.
        val z = seconds.floorDiv(86_400L) + 719_468
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val mp = (5 * (doe - (365 * yoe + yoe / 4 - yoe / 100)) + 2) / 153
        val month = if (mp < 10) mp + 3 else mp - 9
        val all = (yoe + era * 400 + (if (month <= 2) 1 else 0)) * 12 + month - 1 + ahead
        return "${all / 12}.${all % 12 + 1}"
    }

    /** One of [steps], for somebody whose version carries [title] now. Whoever left the city out keeps it out, and own words stay. */
    fun take(step: String, title: String): String = split(step).let { (number, city) -> if (isCity(title) && city.isNotEmpty()) step else join(number, title) }

    /** Null when [current] isn't made of numbers. Two-part numbers stay short where they can. */
    fun next(current: String): Next? {
        val m = NUMBERS.find(current.trim()) ?: return null
        val (a, b, c) = m.groupValues.drop(1).map { it.toIntOrNull() }
        val end = if (c != null) ".0" else ""
        return Next("$a.${b ?: 0}.${(c ?: 0) + 1}", "$a.${(b ?: 0) + 1}$end", "${a!! + 1}.0$end")
    }

    /** True when another release already carries this name. Two alike would leave people guessing. */
    fun taken(name: String, build: Long, history: List<Release>) = history.any { it.versionName.equals(name.trim(), ignoreCase = true) && it.versionCode != build }

    /** The same for a number alone. 1.3 is also gone when 1.3 Lima is out, but not after 1.3 beta. */
    private fun used(number: String, build: Long, history: List<Release>) = history.any { r ->
        r.versionCode != build && split(r.versionName).let { (n, title) -> n.equals(number, ignoreCase = true) && !EARLY.containsMatchIn(title) }
    }

    /** A free name for [build] when the file repeats an old one, as many app tools do. */
    fun free(name: String, build: Long, history: List<Release>): String {
        val (number, title) = split(name)
        if (!taken(name, build, history) && (number.isEmpty() || title.isNotEmpty() || !used(number, build, history))) return name
        var next = number.ifEmpty { return "$name+$build" }
        repeat(200) {
            next = next(next)?.fix ?: return "$name+$build"
            if (!used(next, build, history)) return join(next, title)
        }
        return "$name+$build"
    }

    /** What may be typed. The two signs left out have a meaning in the store's records. A space at the end may still become a second word. */
    fun clean(typed: String) = typed.filter { it != '@' && it != '/' }.replace(Regex("\\s+"), " ").trimStart().take(24)
}
