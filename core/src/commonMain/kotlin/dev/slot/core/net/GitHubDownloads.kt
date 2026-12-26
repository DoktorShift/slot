package dev.slot.core.net

import dev.slot.core.publish.Slot
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Downloads belong to a file in a public repository. Never infer a Zapstore version or an install from them. */
data class GitHubFile(val tag: String, val name: String, val downloads: Long)

class GitHubDownloads(private val read: suspend (String) -> ByteArray?) {
    constructor(slot: Slot) : this({ url ->
        // An isolated test store must never reach a public service.
        if (slot.config == StoreConfig.Zapstore) slot.platform.http.fetch(url, 2_000_000, 12_000) else null
    })

    /** Only the repository name leaves the device, on an explicit request. Null means unavailable. */
    suspend fun check(link: String): List<GitHubFile>? {
        val repo = repository(link) ?: return null
        return try {
            val bytes = read("https://api.github.com/repos/$repo/releases?per_page=5") ?: return null
            Json.parseToJsonElement(bytes.decodeToString()).jsonArray.take(5).flatMap { item ->
                val release = item.jsonObject
                val tag = release.getValue("tag_name").jsonPrimitive.content
                release.getValue("assets").jsonArray.mapNotNull { asset ->
                    val file = asset.jsonObject
                    val name = file.getValue("name").jsonPrimitive.content
                    if (name.substringAfterLast('.', "").lowercase() !in installers) return@mapNotNull null
                    val count = file.getValue("download_count").jsonPrimitive.long
                    require(count >= 0)
                    GitHubFile(tag, name, count)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val installers = setOf("apk", "dmg", "exe", "msi", "deb", "appimage")
        private val project = Regex("https://github[.]com/([a-zA-Z0-9-]{1,39}/[a-zA-Z0-9_.-]{1,100})/?")

        fun repository(link: String): String? = project.matchEntire(link.trim())?.groupValues?.get(1)
            ?.removeSuffix(".git")?.takeUnless { it.substringAfter('/').trim('.').isEmpty() }
    }
}
