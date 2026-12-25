package dev.slot.core

import dev.slot.core.apk.IconParts
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.io.readAll
import dev.slot.core.model.Listing
import dev.slot.core.model.Release
import dev.slot.core.model.SetupNote
import dev.slot.core.model.SlotApp
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Intake
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.Slot
import dev.slot.core.publish.Versions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whatever someone began is still there after slot was closed, and version numbers explain themselves. */
class KeepTest {
    private val home = File.createTempFile("slot", "").apply { delete(); mkdirs() }
    private val scopes = mutableListOf<CoroutineScope>()
    private val none = object : PictureTool {
        override suspend fun icon(parts: IconParts) = PictureTool.Result(parts.foreground, "image/png", 512, 512)
        override suspend fun square(picture: ByteArray) = PictureTool.Result(picture, "image/png", 512, 512)
        override suspend fun screenshot(picture: ByteArray) = PictureTool.Result(picture, "image/png", 540, 960)
    }

    /** No store listens there, as on a train. */
    private val config = StoreConfig.Zapstore.isolated("ws://127.0.0.1:9", "http://127.0.0.1:9", "localhost")
    private suspend fun slot(): Slot {
        scopes.lastOrNull()?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also(scopes::add)
        return Slot(DesktopPlatform(home, keychain = false), config, none, scope).also { it.load() }
    }

    @AfterTest
    fun clean() { scopes.forEach { it.cancel() }; home.deleteRecursively() }

    @Test
    fun `a setup survives closing slot at every step`() = runBlocking {
        withTimeout(60_000) {
            val original = File(home, "tide.apk").apply { writeBytes(resource("tide.apk")) }
            var slot = slot()
            slot.hold(assertIs<Intake.Ready>(slot.inspect(DroppedFile(original))))
            original.delete()

            // Closed before the seal question was answered.
            slot = slot()
            val waiting = slot.state.value.checked.single()
            assertEquals("tide.apk", waiting.fileName)
            val again = assertNotNull(slot.reopen(waiting))
            assertContentEquals(resource("tide.apk"), again.readAll())
            val intake = assertIs<Intake.Ready>(slot.inspect(again))
            slot.hold(intake)
            assertEquals(waiting, slot.state.value.checked.single(), "the same file isn't copied twice")
            val app = slot.accept(intake).id
            assertTrue(slot.state.value.checked.isEmpty())

            // Closed while typing who it's from. The last keystroke counts too.
            val picture = slot.icon(DroppedFile(File(home, "me.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }))!!
            slot.keep { slot.editSetup(app) { SetupNote("Nordwa", picture, fresh = true) } }
            slot.keep { slot.editSetup(app) { it.copy(name = "Nordwand") } }
            slot.saved()
            slot = slot()
            val note = slot.state.value.app(app)!!.setup
            assertEquals("Nordwand", note.name)
            assertContentEquals(byteArrayOf(1, 2, 3), assertNotNull(slot.reopen(note.picture!!)).readAll())

            // Closed while describing it.
            slot.editListing(app, slot.state.value.app(app)!!.listing.copy(summary = "Tides", description = "All about tides"))
            slot = slot()
            assertEquals("All about tides", slot.state.value.app(app)!!.listing.description)
            assertNotNull(slot.platform.storage.open(slot.state.value.app(app)!!.draft!!.file.name))
            assertEquals(1, slot.platform.storage.list().count { it.startsWith("app-") }, "nothing is left lying around")
            assertEquals(0, slot.platform.storage.list().count { it.startsWith("in-") })
        }
    }

    @Test
    fun `changes to a live listing wait and can be taken back`() = runBlocking {
        val live = Listing("Tide", "Old")
        var slot = slot()
        slot.update { it.withApp(SlotApp("com.example.tide", "Tide", listing = live, releases = listOf(Release("1.0.0", 1, "", 1, "", 1)))) }
        slot.editListing("com.example.tide", live.copy(summary = "New"))
        slot.editListing("com.example.tide", live.copy(summary = "Newer"))
        slot = slot()
        var app = slot.state.value.app("com.example.tide")!!
        assertTrue(app.edited && app.listing.summary == "Newer" && app.before == live)
        slot.undoListing(app.id)
        app = slot.state.value.app(app.id)!!
        assertTrue(!app.edited && app.listing == live && app.before == null)
        slot.editListing(app.id, live.copy(summary = "x"))
        slot.editListing(app.id, live)
        assertTrue(!slot.state.value.app(app.id)!!.edited, "typing it back is the same as taking it back")
    }

    @Test
    fun `version numbers follow what changed`() {
        assertEquals(listOf("1.2.4", "1.3.0", "2.0.0"), Versions.next("1.2.3")!!.all)
        assertEquals(listOf("1.0.1", "1.1", "2.0"), Versions.next("1.0")!!.all)
        assertEquals(listOf("3.0.1", "3.1", "4.0"), Versions.next("v3")!!.all)
        assertEquals("1.0.1", Versions.next("1.0.0+7")!!.fix)
        assertEquals("1.4.1", Versions.next("1.4-beta")!!.fix)
        assertNull(Versions.next("Spring"))
        val history = listOf(Release("1.0.1", 2, "", 2, "", 1), Release("1.0", 1, "", 1, "", 1))
        // App tools that never change their number.
        assertEquals("1.0.2", Versions.free("1.0", 3, history))
        assertEquals("1.1", Versions.free("1.1", 3, history))
        assertEquals("1.0", Versions.free("1.0", 1, history), "the same build may keep its name")
        assertEquals("Spring+3", Versions.free("Spring", 3, history + Release("Spring", 2, "", 1, "", 1)))
        assertEquals("1.2.0", Versions.clean(" 1.2.0 /@"))
    }
}
