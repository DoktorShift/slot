package dev.slot.core.net

import com.vitorpamplona.quartz.nip01Core.relay.normalizer.RelayUrlNormalizer
import com.vitorpamplona.quartz.nip19Bech32.Nip19Parser
import com.vitorpamplona.quartz.nip19Bech32.entities.NEvent
import com.vitorpamplona.quartz.nip19Bech32.entities.NProfile
import com.vitorpamplona.quartz.nip19Bech32.entities.NPub
import com.vitorpamplona.quartz.nip19Bech32.toNpub
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import dev.slot.core.io.hexToBytes

/** Something a person left on an app's page. */
sealed interface Voice {
    val id: String
    /** Their public key. */
    val by: String
    /** Their name, empty when nobody knows it. */
    val author: String
    val picture: String?
    /** What they wrote, with mentions as links that carry a name. */
    val text: String
    val at: Long
}

class Comment(
    val event: CommentEvent, override val author: String, override val picture: String?, val fromMe: Boolean, val answered: Boolean = false, override val text: String = event.content,
) : Voice {
    override val id get() = event.id
    override val by get() = event.pubKey
    override val at get() = event.createdAt

    /** The comment this one answers. Null when it is about the app itself. */
    val replyTo: String? get() = event.replyEventIds().firstOrNull()

    /** The version it was written about, as Zapstore notes it. */
    val version: String? get() = event.tag("v")?.trim()?.ifEmpty { null }
}

/** A thank-you that arrived in the developer's own wallet, with the words that came along. */
class ThankYou(override val id: String, override val by: String, override val author: String, override val picture: String?, override val text: String, override val at: Long, val sats: Long) : Voice

/** A comment and everything that was said under it. */
class Said(val voice: Voice, val answers: List<Said> = emptyList()) {
    /** How many answers there are, however deep. */
    val size: Int = answers.sumOf { 1 + it.size }
}

/** What people say about an app, from the places Zapstore itself reads. */
class Feedback(val comments: List<Comment>, val thanks: List<ThankYou>, val reports: List<String>) {
    val thanksSats: Long get() = thanks.sumOf { it.sats }
    val threads: List<Said> by lazy { threads(comments, thanks) }

    /** With something just written here, before the store repeats it. */
    fun with(new: Comment) = Feedback(listOf(new) + comments.filter { it.id != new.id }, thanks, reports)
}

/**
 * Comments in Zapstore's order: the newest first, with their answers below them, oldest first. An answer to something that
 * isn't here stands by itself. Thank-yous stand between them when words came along; the others only count.
 */
fun threads(comments: List<Comment>, thanks: List<ThankYou> = emptyList()): List<Said> {
    val here = comments.mapTo(HashSet()) { it.id }
    val under = comments.groupBy { c -> c.replyTo?.takeIf { it in here && it != c.id } }
    fun said(c: Comment): Said = Said(c, under[c.id].orEmpty().sortedBy { it.at }.map(::said))
    return (under[null].orEmpty().map(::said) + thanks.filter { it.text.isNotBlank() }.map { Said(it) }).sortedByDescending { it.voice.at }
}

/** Finds people and records that a text mentions by their public address, and turns them into links a person can read. */
internal object Mentions {
    // Not inside a web address or the target of a link, which would break both.
    private val ENTITY = Regex("""(?<![A-Za-z0-9/:=]|]\()(?:nostr:)?((?:npub|nprofile|note|nevent|naddr)1[023456789acdefghjklmnpqrstuvwxyz]{20,})""")
    private const val MOST = 2_000
    private const val VIEWER = "https://njump.me/"

    fun people(text: String): List<String> = ENTITY.findAll(text).mapNotNull { person(it.groupValues[1]) }.distinct().toList()

    fun readable(text: String, names: Map<String, String>, personLink: (String) -> String): String = ENTITY.replace(text.trim().shortened()) { m ->
        val address = m.groupValues[1]
        val key = person(address)
        // A name is somebody else's text. It must not be able to end the link and start another one.
        val name = key?.let { names[it] }?.filter { it !in "[]()*_`\n" }?.trim()?.take(40)
        when {
            key != null -> "[@${name?.ifEmpty { null } ?: address.brief()}](${personLink(key)})"
            Nip19Parser.uriToRoute(address) != null -> "[${address.brief()}]($VIEWER$address)"
            else -> m.value
        }
    }

    fun link(event: CommentEvent, relay: String) = VIEWER + NEvent.create(event.id, event.pubKey, event.kind, RelayUrlNormalizer.normalizeOrNull(relay))

    private fun person(address: String): String? = when (val e = runCatching { Nip19Parser.uriToRoute(address)?.entity }.getOrNull()) {
        is NPub -> e.hex
        is NProfile -> e.hex
        else -> null
    }

    private fun String.brief() = take(9) + "…" + takeLast(4)

    /** Cut at a space, so that no address is cut in half. */
    private fun String.shortened(): String {
        if (length <= MOST) return this
        val cut = take(MOST)
        val space = cut.indexOfLast { it.isWhitespace() }
        return cut.take(if (space > MOST / 2) space else MOST).trimEnd() + "…"
    }
}

/** Where a public key is a person with a name, a picture and apps. */
fun StoreConfig.personLink(publicKey: String) = "$personPage/${publicKey.hexToBytes().toNpub()}"

/** One comment on a page of its own, to pass on. */
fun StoreConfig.commentLink(c: Comment) = Mentions.link(c.event, relay)
