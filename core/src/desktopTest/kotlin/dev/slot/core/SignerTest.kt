package dev.slot.core

import dev.slot.core.apk.IconParts
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.model.Access
import dev.slot.core.model.Door
import dev.slot.core.model.JobKind
import dev.slot.core.model.Listing
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.core.net.SignerProblem
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Intake
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.Search
import dev.slot.core.publish.Slot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.net.URI
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** slot and a signer app on a phone, over relays that behave as badly as real ones. Nothing here leaves this computer. */
class SignerTest {
    private val a = "wss://a.test"
    private val b = "wss://b.test"
    private val base = StoreConfig.Zapstore.isolated("ws://127.0.0.1:3334", "http://localhost:3335", "localhost").copy(signerRelays = listOf(a, b))
    private val folders = mutableListOf<File>()
    private val scopes = mutableListOf<CoroutineScope>()
    private fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.Default).also(scopes::add)
    private val net = TestRelays(scope())
    private val phone = Phone(net, scope())
    private fun folder() = File.createTempFile("slot", "").apply { delete(); mkdirs() }.also(folders::add)
    private val keep = object : PictureTool {
        override suspend fun icon(parts: IconParts) = PictureTool.Result(parts.foreground, "image/png", 512, 512)
        override suspend fun square(picture: ByteArray) = PictureTool.Result(picture, "image/png", 512, 512)
        override suspend fun screenshot(picture: ByteArray) = PictureTool.Result(picture, "image/png", 540, 960)
    }

    private suspend fun slot(home: File = folder(), config: StoreConfig = base) = Slot(DesktopPlatform(home, keychain = false), config, keep, scope(), net).also { it.load() }

    @AfterTest
    fun clean() { scopes.forEach { it.cancel() }; folders.forEach { it.deleteRecursively() } }

    private fun story(block: suspend () -> Unit) = runBlocking { withTimeout(100_000) { block() } }
    private fun live() = runCatching { allow("a".repeat(64)) }.isSuccess
    private fun allow(key: String) = URI("http://127.0.0.1:3337/allow?id=$key").toURL().readText()
    private suspend fun Slot.until(id: String, what: (SlotApp?) -> Boolean): SlotApp? = withTimeout(40_000) { state.first { what(it.app(id)) }.app(id) }
    private suspend fun Slot.trouble(id: String, t: Trouble) = until(id) { it?.job?.trouble == t }!!

    /** An app that is up already, so that a change to its texts is a publication with exactly one record. */
    private suspend fun Slot.adopted(profile: String, id: String = "com.example.known") = id.also {
        update { s -> s.withApp(SlotApp(it, "Known", profile, listing = Listing("Known"), createdAt = 1, abis = listOf("arm64-v8a"))) }
    }

    @Test
    fun `a code only names relays that work`() = story {
        net.place(a).mood = TestRelays.Mood.Banning
        val slot = slot(config = base.copy(signerRelays = listOf("wss://dead.test", a, b)))
        net.place("wss://dead.test").mood = TestRelays.Mood.Dead
        val invitation = assertNotNull(slot.signers.invite())
        assertTrue("b.test" in invitation.code && "a.test" !in invitation.code && "dead.test" !in invitation.code, invitation.code)
        assertTrue(net.place(a).received.size <= 2, "a relay that refuses isn't pestered: ${net.place(a).received.size}")
        val connected = coroutineScope { val c = async { invitation.await() }; delay(300); phone.scan(invitation.code); c.await() }
        assertEquals(phone.publicKey, connected.publicKey)
        assertEquals(phone.signerKey, assertIs<Access.Remote>(connected.access).signerKey)

        net.place(b).mood = TestRelays.Mood.Dead
        slot.relays.client.disconnect()
        assertNull(slot.signers.invite(), "without a working relay there is no code to show")
    }

    @Test
    fun `an approval after the wait still counts`() = story {
        val slot = slot(config = base.copy(signerPatienceMs = 1_500))
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a, b)), "Maria")
        phone.mood.value = Phone.Person.Away
        // Asked for as the ownership proof is: through the public door, without the store.
        val app = slot.adopted(me.id)
        slot.update { s -> s.withApp(s.app(app)!!.copy(job = dev.slot.core.model.Job("j", JobKind.Listing, Stop.Approve, 1))) }
        slot.work(app)
        slot.trouble(app, Trouble.SignerSilent)
        assertEquals(listOf("connect", "32267"), phone.asked.toList())
        phone.back()
        val done = slot.until(app) { it?.job?.approved == true }!!
        assertEquals(1, done.job!!.events.size)
        assertEquals(1, phone.asked.count { it == "32267" }, "nobody is asked twice")
    }

    @Test
    fun `no, someone else, and changed texts all stop before anything goes out`() = story {
        val slot = slot()
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a)), "Maria")
        val app = slot.adopted(me.id)
        for ((mood, trouble) in listOf(Phone.Person.Declines to Trouble.SignerDeclined, Phone.Person.SignsAsSomeoneElse to Trouble.WrongSigner, Phone.Person.ChangesText to Trouble.SignerAltered)) {
            phone.mood.value = mood
            slot.update { s -> s.withApp(s.app(app)!!.copy(job = dev.slot.core.model.Job("j", JobKind.Listing, Stop.Approve, 1))) }
            slot.work(app)
            val stopped = slot.trouble(app, trouble)
            assertTrue(stopped.job!!.events.isEmpty())
            slot.cancelJob(app)
            slot.until(app) { it?.job == null }
        }
    }

    @Test
    fun `waiting can be ended, asked again and moved to another connection`() = story {
        val slot = slot()
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a)), "Maria")
        val app = slot.adopted(me.id)
        phone.mood.value = Phone.Person.Away
        suspend fun begin() { slot.update { s -> s.withApp(s.app(app)!!.copy(job = dev.slot.core.model.Job("j", JobKind.Listing, Stop.Approve, 1))) }; slot.work(app) }
        suspend fun asked(n: Int) = withTimeout(5_000) { while (phone.asked.count { it == "32267" } < n) delay(20) }
        begin(); asked(1)
        withTimeout(1_000) { slot.cancelJob(app) }
        assertNull(slot.state.value.app(app)!!.job)
        assertTrue(slot.signers.waiting.value.isEmpty())

        begin(); asked(2)
        withTimeout(1_000) { slot.askAgain(app) }
        asked(3)
        // A new connection to the same profile, while the old one still waits.
        val other = Phone(net, scope(), phone.person)
        slot.addProfile(slot.signers.connect(other.bunker(b)))
        val done = slot.until(app) { it?.job?.approved == true }!!
        assertEquals(1, other.asked.count { it == "32267" })
        assertEquals(1, done.job!!.events.size)
        withTimeout(5_000) { phone.withdrawn.first { it == 1 } }
        assertEquals(1, slot.state.value.profiles.size)
    }

    @Test
    fun `a relay that refuses is named as the reason and left alone`() = story {
        val slot = slot()
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a)), "Maria")
        val app = slot.adopted(me.id)
        net.place(a).mood = TestRelays.Mood.Banning
        val before = net.place(a).received.size
        slot.update { s -> s.withApp(s.app(app)!!.copy(job = dev.slot.core.model.Job("j", JobKind.Listing, Stop.Approve, 1))) }
        slot.work(app)
        val stopped = slot.trouble(app, Trouble.SignerUnreachable)
        assertTrue("banned" in stopped.job!!.detail.orEmpty())
        assertTrue(stopped.job!!.nextTryAt >= slot.platform.now() + 60)
        assertEquals(1, net.place(a).received.size - before)
        assertEquals(SignerProblem.Kind.Unreachable, assertFailsWith<SignerProblem> { slot.signers.connect(Phone(net, scope()).bunker(a)) }.kind)
    }

    /** The whole way with a signer app: in one sitting, interrupted, and never asked twice. */
    @Test
    fun `publishes with a phone and asks for each record once`() = story {
        if (!live()) return@story println("SKIPPED: no local store server")
        val home = folder()
        var slot = slot(home)
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a, b)))
        val intake = assertIs<Intake.Ready>(slot.inspect(DroppedFile(File(folder(), "tide.apk").apply { writeBytes(resource("tide.apk")) })))
        val app = slot.accept(intake).id
        slot.assign(app, me.id)

        slot.publish(app)
        slot.trouble(app, Trouble.NotAdmitted)
        assertEquals(listOf("connect", "24242"), phone.asked.toList())
        // Looking again costs the person nothing.
        slot.work(app)
        delay(1_500)
        slot.trouble(app, Trouble.NotAdmitted)
        assertEquals(1, phone.asked.count { it == "24242" })

        allow(me.id)
        phone.until = setOf(32267, 3063)
        slot.work(app)
        slot.until(app) { it?.job?.events?.size == 2 }
        val waiting = slot.signers.waiting.value.values.single()
        assertEquals(listOf(24242, 32267, 3063, 30063, 30509), waiting.kinds)
        assertEquals(setOf(0, 1, 2), withTimeout(2_000) { slot.signers.waiting.first { w -> w.values.singleOrNull()?.done?.size == 3 }.values.single().done })
        assertTrue(slot.state.value.app(app)!!.job!!.uploads.none { it.done }, "people approve first, the long part comes after")

        // slot is closed with two approvals missing.
        scopes.last().cancel()
        phone.until = null
        phone.asked.clear()
        slot = slot(home)
        slot.work(app)
        val live = slot.until(app) { it?.job.let { j -> j != null && (j.finished || j.trouble != null) } }!!
        assertNull(live.job!!.trouble, "stopped at ${live.job!!.stop}: ${live.job!!.detail}")
        assertEquals(setOf("30063", "30509"), phone.asked.toSet())
        assertEquals(2, phone.asked.size)
        assertEquals(me.id, assertNotNull(slot.catalog.find(app)).publisher)
        assertEquals(Door.Open, slot.state.value.profile(me.id)!!.admission.door)

        // The same person on another computer: their app is simply there.
        val other = slot(folder())
        other.addProfile(other.signers.connect(Phone(net, scope(), phone.person).bunker(a)))
        assertEquals(1, other.adoptApps(me.id))
        val found = other.state.value.app(app)!!
        assertTrue(found.isPublished && found.certificate == live.certificate && found.profileId == me.id)
        assertEquals(Search.Done, other.searches.value[me.id])
        assertEquals(0, other.adoptApps(me.id))

        // For an update the person approves once, everything together.
        phone.asked.clear()
        slot.dismissJob(app)
        delay(1_100)
        slot.accept(assertIs<Intake.Ready>(slot.inspect(DroppedFile(File(folder(), "tide.apk").apply { writeBytes(resource("tide.apk")) }))))
        slot.publish(app)
        val update = slot.until(app) { it?.job.let { j -> j != null && (j.finished || j.trouble != null) } }!!
        assertNull(update.job!!.trouble, "stopped at ${update.job!!.stop}: ${update.job!!.detail}")
        assertEquals(listOf("24242", "30063", "3063", "32267"), phone.asked.sorted())

        // StoreTest publishes the same example app as someone else, so it has to be free again.
        slot.takeDown(app)
        slot.until(app) { it?.removed == true }
    }

    @Test
    fun `an unreachable store is looked at again, not taken for empty`() = story {
        val slot = slot(config = base.copy(relay = "wss://dead.test"))
        net.place("wss://dead.test").mood = TestRelays.Mood.Dead
        val me = slot.addProfile(slot.signers.connect(phone.bunker(a)), "Maria")
        assertNull(slot.adoptApps(me.id))
        assertEquals(Search.Unreachable, slot.searches.value[me.id])
    }
}
