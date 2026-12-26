package dev.slot.core.net

import dev.slot.core.model.Release

private const val WEEK = 7 * 24 * 60 * 60L

/** Four equal windows, oldest first. Each includes its end and excludes the preceding window's end. */
class Weeks(times: List<Long>, private val now: Long) {
    fun end(index: Int) = now - (3 - index) * WEEK
    fun start(index: Int) = end(index) - WEEK
    val counts = (0..3).map { index ->
        times.count { it > start(index) && it <= end(index) }
    }
    val recent = counts.last()
    val previous = counts[2]
    val total = counts.sum()
}

/** One read of the conversation. A missing read must never look like an empty conversation. */
class Insights(releases: List<Release>, feedback: Feedback?, now: Long) {
    val versions = Weeks(releases.map { it.publishedAt }, now)
    val replies = feedback?.let { Replies(it, releases, now) }

    class Replies(feedback: Feedback, releases: List<Release>, now: Long) {
        private val comments = feedback.comments.filter { !it.fromMe && it.at in 1..now }.distinctBy { it.id }
        val count = comments.size
        val profiles = comments.distinctBy { it.by }.size
        // The relay query caps the conversation before our own posts are removed.
        val weeks = if (feedback.comments.size >= 200 && feedback.comments.minOf { it.at } > now - 4 * WEEK) null
            else Weeks(comments.map { it.at }, now)
        val thanks = feedback.thanks.filter { it.at in 1..now && it.sats > 0 }.distinctBy { it.id }
        val sats = thanks.sumOf { it.sats }

        // A version tag is a name, never a build number. Don't guess when two builds share it.
        private val unique = releases.groupingBy { it.versionName.trim() }.eachCount().filterValues { it == 1 }.keys
        private val tagged = comments.groupingBy { it.version?.takeIf(unique::contains) }.eachCount()
        val unassigned = tagged[null] ?: 0
        fun forVersion(release: Release) = tagged[release.versionName.trim()] ?: 0
    }
}
