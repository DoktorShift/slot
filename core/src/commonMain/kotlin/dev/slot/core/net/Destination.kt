package dev.slot.core.net

/** What makes a link worth a second look. */
enum class Doubt {
    /** Its words name another place than the one it leads to. */
    Disguised,
    /** It speaks of the store, or looks like it, and isn't the store's own site. */
    NotTheStore,
    /** Its address has letters that only look familiar. */
    Letters,
    /** Its address is a bare number, which real sites don't use. */
    Number,
    /** It fetches a program or an archive. */
    Download,
}

/**
 * Where a link really leads. [url] is exactly what was examined and the only thing that may be opened. [site] is the part of the address
 * that somebody owns, such as example.org; what stands in front of it ([before]) can be anything the owner likes, and so can [path].
 * [said] is what the link shows.
 */
class Destination(val url: String, val before: String, val site: String, val path: String, val doubts: Set<Doubt>, val written: Boolean, val store: Boolean, val said: String = "") {
    /** The address as it is shown. */
    val address: String get() = before + site + path
}

/**
 * Reads [link] the way a browser does, because a stranger who hides something counts on the difference. [words] is what the link shows.
 * Null when it isn't an address on the public web, in which case it stays plain text.
 */
fun StoreConfig.destination(link: String, words: String): Destination? {
    val scheme = SCHEME.find(link) ?: return null
    // Browsers take a backslash for a slash, and what stands before an @ for a name to sign in with.
    val rest = link.substring(scheme.value.length).filter { it.code >= 32 && it !in HIDDEN }.replace('\\', '/')
    val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, end)
    val place = authority.substringAfterLast('@')
    val host = place.substringBefore(':').lowercase().trimEnd('.')
    val port = place.substringAfter(':', "")
    if (host.isEmpty() || '.' !in host || host.split('.').any { it.isEmpty() } || host.any { !it.isLetterOrDigit() && it != '.' && it != '-' } || port.any { it !in '0'..'9' }) return null
    val number = host.substringAfterLast('.').let { last -> last.all { it in '0'..'9' } || last.startsWith("0x") }
    val site = if (number) host else siteOf(host)
    val path = (if (port.isEmpty() || port == "443" || port == "80") "" else ":$port") + rest.substring(end).let { if (it == "/") "" else it }
    val own = host == hostOf(appPage)

    val said = words.filter { it !in HIDDEN }.trim()
    val written = bare(said) == bare(host + path) || bare(said) == bare(link)
    val doubts = buildSet {
        val named = NAMED.findAll(said.lowercase()).map { it.value }.filter { it.substringAfterLast('.') in ENDINGS || "://" in said || said.startsWith("www.") }
        if ('@' in authority || !written && named.any { siteOf(it.removePrefix("www.")) != site }) add(Doubt.Disguised)
        val plain = site.map { ALIKE[it] ?: it }.joinToString("").replace("-", "")
        if (!own && site != siteOf(hostOf(appPage)) && (!written && name.lowercase() in said.lowercase() || name.lowercase() in plain)) add(Doubt.NotTheStore)
        if (host.any { it.code > 127 } || host.split('.').any { it.startsWith("xn--") }) add(Doubt.Letters)
        if (number) add(Doubt.Number)
        if (rest.substring(end).substringBefore('?').substringBefore('#').substringAfterLast('/').substringAfterLast('.', "").lowercase() in PROGRAMS) add(Doubt.Download)
    }
    // Browsers ask for the safe connection first nowadays, and slot opens nothing else.
    return Destination("https://" + (if (port.isEmpty() || port == "80") host else "$host:$port") + rest.substring(end), host.removeSuffix(site), site, path, doubts, written, own, said)
}

private fun hostOf(page: String) = page.substringAfter("://").substringBefore('/').substringBefore(':')

/** The part of a name that is given to one owner. Knows the common places where many owners share one ending. */
private fun siteOf(host: String): String {
    val parts = host.split('.')
    if (parts.size <= 2) return host
    val shared = parts.takeLast(2).joinToString(".") in SHARED || parts.last().length == 2 && parts[parts.size - 2] in SECOND
    return parts.takeLast(if (shared) 3 else 2).joinToString(".")
}

private fun bare(address: String) = address.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
private val NAMED = Regex("""(?:[\p{L}0-9-]+\.)+\p{L}{2,}""")

/** Marks that change how a text reads without being seen. */
private val HIDDEN = (('\u200B'..'\u200F') + ('\u202A'..'\u202E') + ('\u2060'..'\u2069') + '\uFEFF' + '\u00AD').toSet()
private val ALIKE = mapOf('0' to 'o', '1' to 'l', '3' to 'e', '5' to 's', '2' to 'z', '4' to 'a')
private val SECOND = setOf("co", "com", "org", "net", "gov", "edu", "ac", "or", "ne", "go", "gob", "gouv")

/** Words such as notes.txt aren't addresses, so only endings that sites really have count as one. */
private val ENDINGS = setOf(
    "com", "org", "net", "dev", "app", "io", "de", "ch", "at", "eu", "me", "co", "uk", "fr", "es", "it", "nl", "pl", "us", "ca", "au", "br", "in", "jp", "cn", "ru",
    "info", "biz", "xyz", "online", "site", "store", "shop", "tech", "cloud", "page", "social", "gg", "to", "ai", "cc", "tv", "live", "link", "pub", "world", "support", "help",
)
private val PROGRAMS = setOf("apk", "aab", "apks", "xapk", "exe", "msi", "bat", "cmd", "scr", "ps1", "dmg", "pkg", "deb", "rpm", "appimage", "sh", "jar", "zip", "rar", "7z", "iso")
private val SHARED = setOf(
    "github.io", "gitlab.io", "codeberg.page", "netlify.app", "vercel.app", "pages.dev", "workers.dev", "r2.dev", "web.app", "firebaseapp.com", "herokuapp.com", "blogspot.com", "surge.sh",
    "onrender.com", "fly.dev", "lovable.app", "replit.app", "ngrok.io", "ngrok-free.app", "trycloudflare.com", "glitch.me", "wixsite.com", "weebly.com", "webflow.io", "framer.website",
    "notion.site", "azurewebsites.net", "amazonaws.com", "cloudfront.net", "wordpress.com", "tumblr.com",
)
