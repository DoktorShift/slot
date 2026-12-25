package dev.slot.desktop

import dev.slot.core.model.Spot
import java.io.File
import java.nio.file.Files

/** Tells what kind of place a folder is, so that slot can say whether a file is safe there. */
internal object Places {
    private val CLOUDS = listOf("icloud", "dropbox", "onedrive", "google drive", "googledrive", "nextcloud", "owncloud", "pcloud", "proton drive", "protondrive", "mega", "tresorit", "box sync", "syncthing")

    fun spotOf(file: File, home: File = File(System.getProperty("user.home"))): Spot {
        val folder = file.absoluteFile.parentFile ?: return Spot.Unknown
        val parents = generateSequence(folder) { it.parentFile }.toList()
        val below = parents.takeWhile { it != home }
        val common = listOf("Downloads", "Desktop", "Documents").map { File(home, it) }
        // A stray package.json among the downloads doesn't make them a project.
        if (below.any { p -> File(p, ".git").exists() || p !in common && MARKS.any { File(p, it).exists() } }) return Spot.Project
        val library = File(home, "Library")
        if (folder.startsWith(File(library, "Mobile Documents")) || folder.startsWith(File(library, "CloudStorage"))) return Spot.Cloud
        // Only folders below the person's own count, or a user called Mega would always be in the cloud.
        if (below.any { cloud(it.name.lowercase()) }) return Spot.Cloud
        // With this setting, macOS keeps both of these folders in iCloud.
        val synced = File(library, "Mobile Documents/com~apple~CloudDocs/Desktop").exists()
        if (synced && (folder.startsWith(File(home, "Desktop")) || folder.startsWith(File(home, "Documents")))) return Spot.Cloud
        if (away(folder, home)) return Spot.Stick
        val loose = common.take(2) + listOf(File(System.getProperty("java.io.tmpdir")))
        return if (loose.any { folder.startsWith(it) }) Spot.Loose else Spot.Device
    }

    /** "OneDrive - Work" and "Dropbox (Private)" are the real thing, "megaproject" isn't. */
    private fun cloud(name: String) = CLOUDS.any { name == it || name.startsWith(it) && !name[it.length].isLetterOrDigit() }

    /** What makes a folder somebody's project. */
    private val MARKS = listOf("package.json", "build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "pubspec.yaml")

    /** True on a stick, a disk of its own or a server. On Windows a second letter is often the same disk, so the system is asked. */
    private fun away(folder: File, home: File): Boolean = runCatching {
        val store = Files.getFileStore(folder.toPath())
        if (System.getProperty("os.name").startsWith("Windows")) store.getAttribute("volume:isRemovable") == true || folder.path.startsWith("\\\\")
        else listOf("/Volumes", "/media", "/run/media", "/mnt").any { folder.startsWith(File(it)) } && store != Files.getFileStore(home.toPath())
    }.getOrDefault(false)
}
