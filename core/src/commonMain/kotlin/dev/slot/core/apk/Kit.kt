package dev.slot.core.apk

import dev.slot.core.io.ByteSource
import dev.slot.core.model.Listing

/**
 * What an AI or a build job hands over in one ZIP: the app, and next to it what its page in the store needs. The page is described by
 * Zapstore's own `zapstore.yaml`, so the same folder also works with Zapstore's tool for developers. See docs/package.md.
 */
class Kit internal constructor(private val zip: Zip, internal val app: ZipEntry, val listing: Listing, val notes: String, val nips: List<String>, private val icon: String?, private val shots: List<String>) {
    val hasIcon: Boolean get() = icon != null
    val pictures: Int get() = shots.size

    /** True when there is more than the app itself. */
    val hasPage: Boolean get() = hasIcon || pictures > 0 || notes.isNotEmpty() || listing != Listing()

    suspend fun icon(): ByteArray? = icon?.let { picture(it) }

    /** One picture at a time, because a phone may not have room for all of them at once. A damaged one is left out. */
    suspend fun picture(index: Int): ByteArray? = shots.getOrNull(index)?.let { picture(it) }

    private suspend fun picture(name: String): ByteArray? = try {
        zip.read(name, 32 * 1024 * 1024)
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
        throw e
    } catch (_: RuntimeException) {
        null
    }

    /** The app inside, readable like a file of its own when it was packed without compression. */
    internal suspend fun plainApp(): ByteSource? = zip.plain(app)
    internal suspend fun packedApp(): ByteSource = zip.packed(app)

    companion object {
        const val PICTURES = 8
        private val bitmap = setOf("png", "jpg", "jpeg", "webp")

        /** Null when the ZIP is an app itself, or doesn't hold exactly one complete app. */
        suspend fun find(zip: Zip): Kit? {
            if ("AndroidManifest.xml" in zip || "base/manifest/AndroidManifest.xml" in zip) return null
            // What macOS adds to every ZIP isn't part of anything.
            val files = zip.entries.values.filter { e -> !e.name.endsWith("/") && e.name.split('/').none { it == "__MACOSX" || it.startsWith("._") } }
            val names = files.map { it.name }.toSet()
            val page = files.filter { it.name.substringAfterLast('/').lowercase() in setOf("zapstore.yaml", "zapstore.yml") }.minByOrNull { it.name.count { c -> c == '/' } }
            val home = page?.name?.substringBeforeLast('/', "")
            val told = page?.let { runCatching { zip.read(it.name, 256 * 1024)?.decodeToString() }.getOrNull() }?.let(Page::read).orEmpty()

            fun inside(path: String): String? = resolve(home.orEmpty(), path)?.takeIf { it in names }
            fun picture(path: String) = inside(path)?.takeIf { it.substringAfterLast('.').lowercase() in bitmap }

            val apps = files.filter { it.name.substringAfterLast('.').lowercase() in setOf("apk", "aab") }
            val app = told.text("release_source")?.let(::inside)?.let { n -> apps.firstOrNull { it.name == n } }
                ?: apps.singleOrNull()
                ?: apps.singleOrNull { "universal" in it.name.lowercase() }
                ?: apps.singleOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: return null

            // A picture that was forgotten in the description is still found where it belongs.
            val near = home ?: app.name.substringBeforeLast('/', "")
            fun beside(folder: String) = names.filter { it.substringBeforeLast('/', "") == join(near, folder) && it.substringAfterLast('.').lowercase() in bitmap }.sorted()
            val icon = told.text("icon")?.let(::picture) ?: beside("").firstOrNull { it.substringAfterLast('/').lowercase().startsWith("icon.") }
            val shots = told.list("images").mapNotNull(::picture).ifEmpty { listOf("images", "screenshots").firstNotNullOfOrNull { f -> beside(f).ifEmpty { null } }.orEmpty() }
            val notes = (told.text("release_notes")?.let(::inside) ?: names.firstOrNull { it == join(near, "notes.md") })?.let { runCatching { zip.read(it, 256 * 1024)?.decodeToString() }.getOrNull() }
            return Kit(zip, app, Page.listing(told), Page.newest(notes.orEmpty()), Page.nips(told), icon, shots.distinct().take(PICTURES))
        }

        /** A ZIP that only wraps another one, as some build services make them. */
        fun wrapped(zip: Zip): ZipEntry? = zip.entries.values.filter { !it.name.endsWith("/") && !it.name.startsWith("__MACOSX/") }.singleOrNull()?.takeIf { it.name.endsWith(".zip", ignoreCase = true) }

        private fun join(folder: String, name: String) = listOf(folder, name).filter { it.isNotEmpty() }.joinToString("/")

        /** Only files in the package itself count, never an address and nothing above its folder. */
        private fun resolve(home: String, path: String): String? {
            if ("://" in path || path.startsWith("/")) return null
            val parts = home.split('/').filter { it.isNotEmpty() }.toMutableList()
            for (p in path.replace('\\', '/').split('/')) when (p) {
                "", "." -> {}
                ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                else -> parts += p
            }
            return parts.joinToString("/")
        }
    }
}

private fun Map<String, List<String>>.text(key: String) = get(key)?.firstOrNull()?.takeIf { it.isNotBlank() }
private fun Map<String, List<String>>.list(key: String) = get(key).orEmpty().filter { it.isNotBlank() }

/**
 * Reads the simple part of YAML that `zapstore.yaml` consists of: names with a text, a longer text or a list. It is more patient than the
 * standard, because a colon in a sentence is no reason to lose the whole page.
 */
internal object Page {
    fun read(text: String): Map<String, List<String>> {
        val lines = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\t", "  ").split('\n')
        val out = LinkedHashMap<String, List<String>>()
        var i = 0
        while (i < lines.size) {
            val m = key.matchEntire(lines[i++]) ?: continue
            val rest = m.groupValues[2].trim()
            val from = i
            // Everything deeper belongs to this name, and so do the dashes of a list that isn't indented.
            while (i < lines.size && (lines[i].isBlank() || lines[i].startsWith(" ") || lines[i].startsWith("- ") || lines[i].startsWith("#"))) i++
            val below = lines.subList(from, i)
            out[m.groupValues[1].lowercase()] = when {
                block.matches(rest) -> listOf(block(below, rest))
                rest.startsWith("[") -> flow((listOf(rest) + below.map { plain(it) }).joinToString(" "))
                rest.isEmpty() || rest.startsWith("#") -> below.map { it.trim() }.filter { it.startsWith("- ") }.map { scalar(it.drop(2)) }
                else -> {
                    val more = below.filter { it.isNotBlank() && !it.trim().startsWith("#") }.joinToString("") { " " + it.trim() }
                    listOf(scalar(rest + more))
                }
            }
        }
        return out
    }

    private val key = Regex("""["']?([A-Za-z_][A-Za-z0-9_-]*)["']?\s*:(?:\s+(.*)|)""")
    private val block = Regex("""[|>][+-]?[0-9]?[+-]?(\s+#.*)?""")

    private fun block(below: List<String>, style: String): String {
        val depth = below.filter { it.isNotBlank() }.minOfOrNull { l -> l.length - l.trimStart().length } ?: 0
        val lines = below.map { it.drop(depth).trimEnd() }
        if (style.startsWith("|")) return lines.joinToString("\n").trim()
        // Folded: single breaks become spaces, empty lines start a new paragraph, and lists keep their shape.
        val s = StringBuilder()
        for ((n, l) in lines.withIndex()) {
            val before = lines.getOrNull(n - 1)
            if (n > 0) s.append(if (l.isEmpty() || before!!.isEmpty() || l.startsWith(" ") || l.startsWith("- ") || l.startsWith("* ") || l.startsWith("#")) "\n" else " ")
            s.append(l)
        }
        return s.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    private fun flow(text: String): List<String> {
        val out = mutableListOf<String>()
        val s = StringBuilder()
        var quote: Char? = null
        for (c in text.drop(1)) when {
            quote != null -> { s.append(c); if (c == quote) quote = null }
            (c == '"' || c == '\'') && s.isBlank() -> { quote = c; s.append(c) }
            c == ',' || c == ']' -> { out += scalar(s.toString()); s.clear(); if (c == ']') break }
            else -> s.append(c)
        }
        return out.filter { it.isNotEmpty() }
    }

    private fun plain(line: String) = line.replace(comment, "").trim()
    private val comment = Regex("""(^|\s)#.*$""")

    private fun scalar(raw: String): String {
        val t = raw.trim()
        if (t.startsWith("'")) return t.drop(1).let { it.substring(0, end(it, '\'')) }.replace("''", "'")
        if (t.startsWith("\"")) {
            val body = t.drop(1).let { it.substring(0, end(it, '"')) }
            return escape.replace(body) { m -> when (val c = m.groupValues[1]) { "n" -> "\n"; "t" -> " "; else -> if (c.length == 5) c.drop(1).toInt(16).toChar().toString() else c } }
        }
        return plain(t)
    }

    private val escape = Regex("""\\(u[0-9a-fA-F]{4}|.)""")

    /** Where a quoted text ends. Without a closing mark, all of it counts. */
    private fun end(text: String, quote: Char): Int {
        var i = 0
        while (i < text.length) {
            if (quote == '"' && text[i] == '\\') i++
            else if (text[i] == quote) { if (quote == '\'' && text.getOrNull(i + 1) == quote) i++ else return i }
            i++
        }
        return text.length
    }

    /** What the store page takes over, within its limits. Blanks that nobody filled in are left out. */
    fun listing(told: Map<String, List<String>>): Listing {
        fun text(key: String) = told.text(key)?.trim()?.takeUnless { it.startsWith("(") && it.endsWith(")") || it.startsWith("<") && it.endsWith(">") || it == "null" || it == "~" || it.endsWith("…") }.orEmpty()
        fun link(key: String) = text(key).takeIf { address.matches(it) && !example.containsMatchIn(it) }.orEmpty()
        return Listing(
            name = text("name").oneLine().take(50), summary = text("summary").oneLine().take(120), description = text("description").take(8000),
            categories = told.list("tags").map { it.trim().trimStart('#').lowercase() }.filter { it.isNotEmpty() && it.length <= 40 }.distinct().take(10),
            website = link("website"), sourceCode = link("repository"), license = text("license").oneLine().take(48),
        )
    }

    /** The Nostr standards an app speaks, as the store writes them: 01, 46, B7. In the order of Zapstore's own tool. */
    fun nips(told: Map<String, List<String>>): List<String> =
        told.list("supported_nips").mapNotNull { nip.matchEntire(it.trim().uppercase())?.groupValues?.get(1)?.padStart(2, '0') }.distinct().sorted().take(100)

    private val nip = Regex("""(?:NIP)?[- ]?([0-9A-F]{1,3})""")

    private fun String.oneLine() = replace(Regex("\\s+"), " ").trim()
    private val address = Regex("""https://[^\s/]+\.[^\s]+""")
    private val example = Regex("""^https://([^/]*\.)?example\.(com|org|net)|/example/|//localhost""")

    /** From a list of all changes, the newest part. A text without such parts is taken as it is. */
    fun newest(text: String): String {
        val lines = text.replace("\r\n", "\n").lines()
        val starts = lines.indices.filter { release.containsMatchIn(lines[it]) }
        val first = starts.firstOrNull { "unreleased" !in lines[it].lowercase() } ?: return text.trim().take(4000)
        val next = starts.firstOrNull { it > first } ?: lines.size
        return lines.subList(first + 1, next).joinToString("\n").trim().take(4000)
    }

    private val release = Regex("""^##\s+(\[?v?\d+(\.\d+)*|\[?unreleased)""", RegexOption.IGNORE_CASE)
}
