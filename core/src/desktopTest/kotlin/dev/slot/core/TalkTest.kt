package dev.slot.core

import com.vitorpamplona.quartz.nip19Bech32.toNpub
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import dev.slot.core.io.hexToBytes
import dev.slot.core.net.Comment
import dev.slot.core.net.Mentions
import dev.slot.core.net.Said
import dev.slot.core.net.ThankYou
import dev.slot.core.net.threads
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The order of a conversation, and what becomes of the addresses in it. */
class TalkTest {
    private val app = "32267:${"a".repeat(64)}:org.example.tide"

    private fun said(id: Char, at: Long, to: Char? = null, version: String? = null): Comment {
        val parent = if (to == null) arrayOf(arrayOf("a", app), arrayOf("k", "32267")) else arrayOf(arrayOf("e", to.toString().repeat(64)), arrayOf("k", "1111"))
        val tags = arrayOf(arrayOf("A", app), arrayOf("K", "32267"), *parent) + (version?.let { arrayOf(arrayOf("v", it)) } ?: emptyArray())
        return Comment(CommentEvent(id.toString().repeat(64), "b".repeat(64), at, tags, "$id", "0".repeat(128)), "", null, false)
    }

    private fun Said.shape(): String = voice.text + if (answers.isEmpty()) "" else answers.joinToString(",", "(", ")") { it.shape() }

    @Test
    fun `newest first, answers below in the order they were written`() {
        val all = listOf(said('1', 100), said('2', 300), said('3', 500, to = '1'), said('4', 200, to = '1'), said('5', 600, to = '4'))
        assertEquals("2 1(4(5),3)", threads(all).joinToString(" ") { it.shape() })
        assertEquals(3, threads(all).last().size)
    }

    @Test
    fun `an answer to something that is gone stands by itself`() =
        assertEquals("7 6", threads(listOf(said('6', 10, to = '9'), said('7', 20))).joinToString(" ") { it.shape() })

    @Test
    fun `thank-yous with words stand between the comments`() {
        fun thanks(id: String, at: Long, text: String) = ThankYou(id, "c".repeat(64), "", null, text, at, 21)
        assertEquals("2 Lovely 1", threads(listOf(said('1', 100), said('2', 300)), listOf(thanks("x", 200, "Lovely"), thanks("y", 400, " "))).joinToString(" ") { it.shape() })
    }

    @Test
    fun `knows the version a comment is about`() {
        assertEquals("1.4 Montreal", said('1', 1, version = "1.4 Montreal ").version)
        assertEquals(null, said('1', 1, version = " ").version)
    }

    @Test
    fun `people become names, and names can't smuggle links`() {
        val key = "d".repeat(64)
        val npub = key.hexToBytes().toNpub()
        val link = { k: String -> "https://store.example/$k" }
        assertEquals(listOf(key), Mentions.people("Thanks nostr:$npub, and $npub again"))
        assertEquals("Thanks [@Mara](https://store.example/$key)!", Mentions.readable("Thanks nostr:$npub!", mapOf(key to "Mara"), link))
        assertEquals("[@Evil https://bad.example](https://store.example/$key)", Mentions.readable(npub, mapOf(key to "[Evil](https://bad.example)".replace("](", " ")), link))
        assertTrue(Mentions.readable(npub, emptyMap(), link).startsWith("[@npub1"))
        // Inside a web address and as a link's target it stays what it is.
        for (kept in listOf("https://njump.me/$npub", "[Mara](nostr:$npub)", "npub1qqqqqqqqqqqqqqqqqqqqqqqqqqqqqq")) assertEquals(kept, Mentions.readable(kept, emptyMap(), link))
    }

    @Test
    fun `long texts end at a word`() {
        val text = Mentions.readable("word ".repeat(1000), emptyMap()) { it }
        assertTrue(text.length <= 2001 && text.endsWith("word…"), text.takeLast(20))
    }
}
