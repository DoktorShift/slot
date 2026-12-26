package dev.slot.core

import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import dev.slot.core.model.Release
import dev.slot.core.net.Comment
import dev.slot.core.net.Feedback
import dev.slot.core.net.GitHubDownloads
import dev.slot.core.net.GitHubFile
import dev.slot.core.net.Insights
import dev.slot.core.net.conversations
import kotlinx.coroutines.runBlocking
import dev.slot.core.net.ThankYou
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InsightsTest {
    private val week = 604800L
    private val now = 20 * week
    private fun release(name: String, build: Long) = Release(name, build, publishedAt = now - build * week, sha256 = "", size = 0)
    private val releases = listOf(release("2", 3), release("1", 2), release("1", 1))

    private fun comment(id: Int, version: String = "", at: Long = now, mine: Boolean = false): Comment {
        val tags = arrayOf(arrayOf("v", version))
        return Comment(CommentEvent(id.toString().padStart(64, '0'), "b".repeat(64), at, tags, "Hello", "0".repeat(128)), "", null, mine)
    }

    @Test fun unavailableIsDifferentFromEmpty() {
        val offline = Insights(releases, null, now)
        assertNull(offline.replies)
        assertEquals(listOf(1, 1, 1, 0), offline.versions.counts)
        assertEquals(0, Insights(releases, Feedback(emptyList(), emptyList(), emptyList()), now).replies!!.count)
    }

    @Test fun windowsNeverOverlapOrCountFuturePosts() {
        val comments = (0..4).map { comment(it, at = now - it * week) } + comment(5, at = now + 1) + comment(6, at = now - week + 1)
        val replies = Insights(releases, Feedback(comments, emptyList(), emptyList()), now).replies!!
        assertEquals(listOf(1, 1, 1, 2), replies.weeks!!.counts)
        assertEquals(6, replies.count)
    }

    @Test fun aFullPageOfRecentPostsCannotProveEarlierWeeksWereQuiet() {
        val comments = List(200) { comment(it, mine = it % 2 == 0) }
        val replies = Insights(releases, Feedback(comments, emptyList(), emptyList()), now).replies!!
        assertEquals(100, replies.count)
        assertNull(replies.weeks)
    }

    @Test fun countEachOutsidePostOnceAndDoNotGuessItsVersion() {
        val comments = listOf(comment(0, "2"), comment(0, "2"), comment(1, "1"), comment(2), comment(3, "new"), comment(4, mine = true))
        val receipt = ThankYou("id", "a", "", null, "Lovely", now, 21)
        val replies = Insights(releases, Feedback(comments, listOf(receipt, receipt), emptyList()), now).replies!!
        assertEquals(4, replies.count)
        assertEquals(1, replies.profiles)
        assertEquals(3, replies.unassigned)
        assertEquals(listOf(1, 0, 0), releases.map(replies::forVersion))
        assertEquals(21L, replies.sats)
    }

    @Test fun aReplyUpdatesTheRightFilterWithoutLosingItsParent() {
        val root = comment(1, "1")
        fun reply(id: Int, mine: Boolean): Comment {
            val tags = arrayOf(arrayOf("e", root.id), arrayOf("k", "1111"), arrayOf("v", "2"))
            val event = CommentEvent(id.toString().padStart(64, '0'), "c".repeat(64), now + id, tags, "Harbour", "0".repeat(128))
            return Comment(event, if (mine) "Studio" else "Mira", null, mine)
        }
        val followUp = reply(2, false)
        val feedback = Feedback(listOf(root, followUp), emptyList(), emptyList())
        val answered = feedback.with(reply(3, true)).conversations().single()
        assertEquals(root, answered.thread.voice)
        assertEquals(listOf(followUp), answered.waiting)
        assertEquals(followUp, answered.match("mIRA", true, "2"))
        assertEquals(followUp, answered.match("harbour", false, "2"))
        assertNull(answered.match("Studio", true, null))
        assertNull(answered.match("", true, "1"))
        assertNull(answered.match("Mira", false, "1"))
        assertEquals(2, feedback.conversations().single().waiting.size)
    }

    @Test fun onlyExplicitPublicRepositoryLinksReachGitHub() = runBlocking {
        var request: String? = null
        val github = GitHubDownloads {
            request = it
            """[{"tag_name":"v3","assets":[{"name":"a.apk","download_count":0},{"name":"b.AppImage","download_count":1234},{"name":"notes.txt","download_count":9}]}]""".encodeToByteArray()
        }
        val link = "https://github.com/example/tide"
        for (invalid in listOf("https://example.com/a/b", "https://github.com/owner/..", "$link?key=1", "$link/extra", "$link#private")) {
            assertNull(github.check(invalid))
        }
        assertNull(request)
        assertEquals(listOf(GitHubFile("v3", "a.apk", 0), GitHubFile("v3", "b.AppImage", 1234)), github.check("$link.git/"))
        assertEquals("https://api.github.com/repos/example/tide/releases?per_page=5", request)
        assertNull(GitHubDownloads { null }.check(link))
        assertNull(GitHubDownloads { "{}".encodeToByteArray() }.check(link))
        assertEquals(emptyList(), GitHubDownloads { "[]".encodeToByteArray() }.check(link))
    }
}
