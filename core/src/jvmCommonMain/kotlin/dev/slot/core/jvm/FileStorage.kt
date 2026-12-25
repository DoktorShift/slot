package dev.slot.core.jvm

import dev.slot.core.io.ByteSource
import dev.slot.core.platform.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

open class DiskFile(val file: File) : ByteSource {
    override val size: Long get() = file.length()

    override suspend fun read(offset: Long, length: Int): ByteArray = withContext(Dispatchers.IO) {
        RandomAccessFile(file, "r").use { f ->
            if (offset >= f.length()) return@use ByteArray(0)
            f.seek(offset)
            ByteArray(minOf(length.toLong(), f.length() - offset).toInt()).also { f.readFully(it) }
        }
    }
}

/** Files in one private folder. Names never contain a path. */
class FileStorage(val folder: File) : Storage {
    init {
        folder.mkdirs()
        // Anything still called .part was being written when slot stopped.
        folder.listFiles { f -> f.name.endsWith(PART) }?.forEach { it.delete() }
    }

    fun file(name: String): File {
        require(name.isNotEmpty() && name.none { it == '/' || it == '\\' || it == ':' } && name != ".." && name != ".") { "unsafe file name" }
        return File(folder, name)
    }

    override suspend fun readText(name: String) = withContext(Dispatchers.IO) { file(name).takeIf { it.isFile }?.readText() }
    override suspend fun writeText(name: String, text: String) = write(name, text.encodeToByteArray())

    override suspend fun write(name: String, bytes: ByteArray) = replace(name) { it.write(bytes) }

    override suspend fun import(name: String, source: ByteSource, onProgress: (Long) -> Unit) = replace(name) { out ->
        var offset = 0L
        while (offset < source.size) {
            val chunk = source.read(offset, 1 shl 20)
            check(chunk.isNotEmpty()) { "source ended early" }
            out.write(chunk)
            offset += chunk.size
            onProgress(offset)
        }
    }

    /** Writes beside the target, flushes to disk, then swaps it in one step. */
    suspend fun replace(name: String, write: suspend (FileOutputStream) -> Unit) = withContext(Dispatchers.IO) {
        val target = file(name)
        val part = File(folder, "$name.${System.nanoTime()}$PART")
        try {
            FileOutputStream(part).use { write(it); it.fd.sync() }
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            part.delete()
        }
        Unit
    }

    override suspend fun open(name: String): ByteSource? = file(name).takeIf { it.isFile }?.let(::DiskFile)
    override suspend fun delete(name: String) { withContext(Dispatchers.IO) { file(name).delete() } }
    override suspend fun list(): List<String> = folder.list()?.toList().orEmpty()

    private companion object { const val PART = ".part" }
}
