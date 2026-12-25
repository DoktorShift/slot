package dev.slot.core

import dev.slot.core.apk.IconParts
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.io.readAll
import dev.slot.core.model.Admission
import dev.slot.core.model.Door
import dev.slot.core.model.Job
import dev.slot.core.model.JobKind
import dev.slot.core.model.Listing
import dev.slot.core.model.Profile
import dev.slot.core.model.Release
import dev.slot.core.model.SetupNote
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Intake
import dev.slot.core.publish.Naming
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.Slot
import dev.slot.core.publish.Versions
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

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
        assertEquals("1.2.0 ", Versions.clean(" 1.2.0 /@"))
        assertEquals("First light", Versions.clean("  First \n light"))
    }

    @Test
    fun `waiting at the door stays waiting while slot looks again`() {
        val me = Profile("a".repeat(64), "Nordwand", admission = Admission(Door.Closed, askedAt = 50))
        val app = SlotApp("com.example.tide", "Tide", profileId = me.id, job = Job("j", JobKind.Release, stop = Stop.Admission, trouble = Trouble.NotAdmitted, startedAt = 40))
        val looking = app.copy(job = app.job!!.copy(trouble = null))
        assertTrue(app.atDoor(me) && looking.atDoor(me), "each look clears the trouble for a moment, and the page must not jump")
        assertTrue(!looking.atDoor(me.copy(admission = Admission())), "a first look isn't a wait")
        assertTrue(!app.justIn(me))
        val open = me.copy(admission = me.admission.copy(door = Door.Open, openedAt = 60))
        assertTrue(!looking.atDoor(open) && looking.justIn(open))
        assertTrue(!looking.copy(job = looking.job!!.copy(startedAt = 90)).justIn(open), "the next publication is business as usual")
    }

    @Test
    fun `versions can be named without knowing about versions`() {
        val december = 1_766_620_800L // 25 December 2025
        fun out(vararg names: String) = names.mapIndexed { i, n -> Release(n, i + 1L, "", i + 1L, "", 1) }.reversed()
        assertEquals(listOf("2025.12", "2026.1", "1970.1", "2024.2"), listOf(Versions.month(december), Versions.month(december, 1), Versions.month(0), Versions.month(1_709_164_800L)))
        assertEquals(listOf(Naming.Count, Naming.Month, Naming.Steps, Naming.Steps, Naming.Words, Naming.Words), listOf("3", "2026.12", "1.0", "2026.13", "First light", "Spring 2").map(Versions::naming))
        // The first version.
        assertEquals(listOf("1", "2025.12", "1.0", null, null), Naming.entries.map { Versions.suggest(it, 1, emptyList(), december) })
        // Going on, and changing one's mind.
        assertEquals("4", Versions.suggest(Naming.Count, 4, out("1", "2", "3"), december))
        assertEquals("2", Versions.suggest(Naming.Count, 4, out("1.0", "1.4.2"), december))
        assertEquals("1", Versions.suggest(Naming.Count, 2, out("2025.11"), december))
        assertEquals("2025.12.3", Versions.suggest(Naming.Month, 4, out("2025.12", "2025.12.2"), december))
        assertEquals("1.5.0", Versions.suggest(Naming.Steps, 4, out("1.0.0", "1.4.2"), december))
        assertEquals("4.0", Versions.suggest(Naming.Steps, 4, out("1", "2", "3"), december))
        // A tool's own number only stands where nobody has chosen another way.
        assertEquals("4", Versions.propose("1.0.7", 4, out("1", "2", "3"), december))
        assertEquals("2025.12", Versions.propose("1.0.7", 4, out("2025.11"), december))
        assertEquals("1.0.7", Versions.propose("1.0.7", 4, out("1.0.6"), december))
        assertEquals("1.0.7", Versions.propose("1.0.7", 1, emptyList(), december))
        assertEquals("1.0.7", Versions.propose("1.0.7", 4, out("Spring"), december))
    }

    @Test
    fun `versions can carry a city or the newest Bitcoin block`() {
        val now = 1_798_200_000L
        fun out(vararg names: String) = names.mapIndexed { i, n -> Release(n, i + 1L, "", i + 1L, "", 1) }.reversed()
        assertEquals(
            listOf("1.3" to "Lima", "1.3" to "", "" to "First light", "981549" to "York", "1.0 (4)" to "", "" to "Spring 2"),
            listOf("1.3 Lima", " 1.3 ", "First light", "981549 York", "1.0 (4)", "Spring 2").map(Versions::split),
        )
        assertEquals(
            listOf(Naming.Steps, Naming.Count, Naming.Month, Naming.Block, Naming.Block, Naming.Steps),
            listOf("1.3 Lima", "3 Oslo", "2026.12 Oslo", "981549", "981549 Kyoto", "202612").map(Versions::naming),
        )
        // From A to Z and again, also after a version without one.
        assertEquals(listOf("Amsterdam", "Montreal", "Montreal", "Amsterdam"), listOf(out("1.0"), out("1.0 Lima"), out("1.0 lima", "1.1"), out("1.0 Zagreb")).map(Versions::city))
        assertTrue(Versions.CITIES.size == 26 && Versions.CITIES.withIndex().all { (i, c) -> c[0] == 'A' + i && c.all(Char::isLetter) })
        // A fix stays where it is, anything bigger moves on.
        assertEquals(listOf("1.2.1 Lima", "1.3.0 Montreal", "2.0.0 Montreal"), Versions.steps("1.2.0 Lima", out("1.2.0 Lima"))!!.all)
        assertEquals(listOf("1.2.1 Mango", "1.3.0", "2.0.0"), Versions.steps("1.2.0 Mango", out("1.2.0 Mango"))!!.all)
        assertEquals(listOf("1.2.1 Lima", "1.2.1", "1.2.1 Mango", "1.3 Oslo"), listOf(Versions.take("1.2.1 Lima", "Montreal"), Versions.take("1.2.1 Lima", ""), Versions.take("1.2.1 Lima", "Mango"), Versions.take("1.3", "Oslo")))
        // The tool knows nothing of cities, so slot adds the next one.
        assertEquals("1.4 Montreal", Versions.propose("1.4", 2, out("1.3 Lima"), now))
        assertEquals("1.3.1 Lima", Versions.propose("1.3", 2, out("1.3 Lima"), now))
        assertEquals("2 Montreal", Versions.propose("1.3", 2, out("1 Lima"), now))
        assertEquals("1.4", Versions.propose("1.4", 2, out("1.3 Mango"), now))
        assertEquals("1.0", Versions.propose("1.0", 2, out("1.0 beta 2"), now))
        assertEquals("1.0 beta 3", Versions.propose("1.0 beta 3", 2, out("1.0 beta 2"), now))
        assertEquals("1.0 (4)", Versions.propose("1.0 (4)", 2, out("1.0 (3)"), now))
        // Blocks.
        assertEquals("981600", Versions.propose("1.0.7", 2, out("981549"), now, 981_600))
        assertEquals("981600.2", Versions.propose("1.0.7", 3, out("981549", "981600"), now, 981_600))
        assertEquals("981600 Montreal", Versions.propose("1.0.7", 2, out("981549 Lima"), now, 981_600))
        assertEquals("1.0.7", Versions.propose("1.0.7", 2, out("981549"), now, null), "without an answer the tool's own number stands")
        assertEquals("1", Versions.suggest(Naming.Count, 2, out("981549"), now))
    }
}
