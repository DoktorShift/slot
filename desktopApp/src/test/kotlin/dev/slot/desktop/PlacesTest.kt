package dev.slot.desktop

import dev.slot.core.model.Spot
import dev.slot.ui.STRANGE_PIXELS
import dev.slot.ui.decodePicture
import dev.slot.ui.nextLast
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlacesTest {
    private val home = File.createTempFile("home", "").apply { delete(); mkdirs() }.canonicalFile

    @AfterTest
    fun clean() { home.deleteRecursively() }

    @Test
    fun `slot knows what kind of place a folder is`() {
        fun spot(path: String) = File(home, path).let { it.parentFile.mkdirs(); Places.spotOf(it, home) }
        assertEquals(Spot.Loose, spot("Downloads/My apps.slotrecovery"))
        assertEquals(Spot.Loose, spot("Desktop/a.slotrecovery"))
        assertEquals(Spot.Cloud, spot("Library/Mobile Documents/com~apple~CloudDocs/a.slotrecovery"))
        assertEquals(Spot.Cloud, spot("Library/CloudStorage/GoogleDrive-x/My Drive/a.slotrecovery"))
        assertEquals(Spot.Cloud, spot("Dropbox/safe/a.slotrecovery"))
        assertEquals(Spot.Cloud, spot("OneDrive - Work/a.slotrecovery"))
        assertTrue(spot("megaproject/a.slotrecovery") != Spot.Cloud, "a name that only begins like a cloud is none")
        // A project, at any depth, and even inside a cloud folder.
        File(home, "code/tide/.git").mkdirs()
        assertEquals(Spot.Project, spot("code/tide/keys/a.slotrecovery"))
        File(home, "Dropbox/app").mkdirs(); File(home, "Dropbox/app/package.json").writeText("{}")
        assertEquals(Spot.Project, spot("Dropbox/app/a.slotrecovery"))
        // Something a tool dropped among the downloads, or into the home folder, makes neither a project.
        File(home, "Downloads/package.json").writeText("{}"); File(home, ".git").mkdirs()
        assertEquals(Spot.Loose, spot("Downloads/a.slotrecovery"))
        assertTrue(spot("Papers/a.slotrecovery") in setOf(Spot.Device, Spot.Loose))
    }

    @Test
    fun `a small file that unfolds into a giant picture is refused unopened`() {
        // 30 000 by 30 000 points of nothing, which would take 3.6 GB.
        val bomb = emptyPng(30_000, 30_000)
        assertTrue(bomb.size < 500_000, "small enough for Zapstore's own limit: ${bomb.size}")
        val before = System.nanoTime()
        assertNull(decodePicture(bomb, STRANGE_PIXELS))
        assertNull(decodePicture(bomb))
        assertTrue(System.nanoTime() - before < 1_000_000_000L)
        assertNull(decodePicture("not a picture".toByteArray(), STRANGE_PIXELS))
        assertNull(decodePicture(ByteArray(0), STRANGE_PIXELS))
        for (kind in listOf("png", "jpg", "gif")) {
            val face = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB), kind, it) }.toByteArray()
            assertEquals(640, assertNotNull(decodePicture(face, STRANGE_PIXELS), kind).width)
        }
    }

    private fun emptyPng(w: Int, h: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun part(name: String, data: ByteArray) = DataOutputStream(out).run { writeInt(data.size); val b = name.toByteArray() + data; write(b); writeInt(CRC32().apply { update(b) }.value.toInt()) }
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        part("IHDR", ByteArrayOutputStream().also { DataOutputStream(it).run { writeInt(w); writeInt(h); write(byteArrayOf(1, 0, 0, 0, 0)) } }.toByteArray())
        val row = ByteArray(1 + (w + 7) / 8)
        part("IDAT", ByteArrayOutputStream().also { b -> DeflaterOutputStream(b, Deflater(9)).use { d -> repeat(h) { d.write(row) } } }.toByteArray())
        part("IEND", ByteArray(0))
        return out.toByteArray()
    }

    @Test
    fun `the save dialog starts at the place that was chosen`() {
        assertNull(Places.near(Spot.Cloud, home), "nothing to offer without a cloud folder")
        val dropbox = File(home, "Dropbox").apply { mkdirs() }
        assertEquals(dropbox to "Dropbox", Places.near(Spot.Cloud, home))
        val drive = File(home, "Library/CloudStorage/GoogleDrive-somebody@example.org").apply { mkdirs() }
        assertEquals(drive to "Google Drive", Places.near(Spot.Cloud, home), "the account's address stays off the screen")
        val icloud = File(home, "Library/Mobile Documents/com~apple~CloudDocs").apply { mkdirs() }
        assertEquals(icloud to "iCloud Drive", Places.near(Spot.Cloud, home))
        assertNull(Places.near(Spot.Unknown, home))
    }

    @Test
    fun `the last four letters forgive typing mistakes`() {
        assertEquals("a", nextLast("", "A", "ab3d"))
        assertEquals("ab3d", nextLast("", "wxyz-2345-6789-kmnp-ab3d", "ab3d"), "the whole password pasted")
        assertEquals("ab3", nextLast("ab3x", "ab3", "ab3d"), "taken back")
        assertEquals("a", nextLast("ab3x", "ab3xa", "ab3d"), "a letter after a mistake begins again")
        assertEquals("ab3d", nextLast("ab3d", "ab3dq", "ab3d"), "what is right stays")
    }
}
