package dev.slot.core.net

/** Keep a matching reply with its parent, even when only the reply matched a search or version. */
class ConversationItem(val thread: Said) {
    val posts: List<Voice> = buildList {
        fun visit(node: Said) {
            add(node.voice)
            node.answers.forEach(::visit)
        }
        visit(thread)
    }
    private val comments = posts.filterIsInstance<Comment>()
    private val answered = comments.filter { it.fromMe }.mapNotNull { it.replyTo }.toSet()
    val waiting = comments.filter { !it.fromMe && !it.answered && it.id !in answered }
    val latest = posts.maxOf { it.at }

    fun match(query: String, unanswered: Boolean, version: String?): Voice? {
        val candidates = if (unanswered) waiting else posts
        return candidates.firstOrNull {
            (version == null || it is Comment && !it.fromMe && it.version == version) &&
                (query.isBlank() || it.author.contains(query, true) || it.text.contains(query, true))
        }
    }
}

fun Feedback.conversations() = threads.map(::ConversationItem).sortedByDescending { it.latest }
