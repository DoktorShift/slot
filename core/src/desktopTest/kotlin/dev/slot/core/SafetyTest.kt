package dev.slot.core

import com.sun.net.httpserver.HttpServer
import dev.slot.core.apk.IconParts
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.jvm.jvmHttpClient
import dev.slot.core.model.Access
import dev.slot.core.model.Recovery
import dev.slot.core.model.Safety
import dev.slot.core.model.Spot
import dev.slot.core.net.Connected
import dev.slot.core.net.Doubt
import dev.slot.core.net.StoreConfig
import dev.slot.core.net.destination
import dev.slot.core.net.fetch
import dev.slot.core.publish.Intake
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.RecoveryProblem
import dev.slot.core.publish.Slot
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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

/** What strangers may try, and what people forget. */
class SafetyTest {
    private val store = StoreConfig.Zapstore
    private fun to(link: String, words: String = link) = store.destination(link, words)

    @Test
    fun `a link says whose place it leads to`() {
        val plain = assertNotNull(to("https://docs.example.org/a?b=c#d"))
        assertEquals("example.org", plain.site)
        assertEquals("docs.example.org/a?b=c#d", plain.address)
        assertTrue(plain.written && plain.doubts.isEmpty())
        assertEquals("example.co.uk", to("https://www.example.co.uk/")!!.site)
        // Everybody can have a page there, so the name in front is what counts.
        assertEquals("someone.github.io", to("https://someone.github.io/app")!!.site)
        // Shown without what nobody reads, as slot shortens it itself.
        assertTrue(to("https://www.example.org/", "example.org")!!.written)
        // The safe connection, whatever was written.
        assertEquals("https://example.org/x", to("http://example.org/x")!!.url)
        assertTrue(to("https://zapstore.dev/apps/dev.slot.android", "slot")!!.let { it.store && it.doubts.isEmpty() })
        // Somebody's honest link to the store's own code.
        assertEquals(emptySet(), to("https://github.com/zapstore/zapstore")!!.doubts)
        assertEquals(emptySet(), to("https://example.org/notes", "notes.md, version 1.2.beta")!!.doubts)
    }

    @Test
    fun `disguised links are recognised`() {
        fun doubts(link: String, words: String = link) = assertNotNull(to(link, words), link).doubts
        assertTrue(Doubt.NotTheStore in doubts("https://evil.example/login", "Zapstore support"))
        assertEquals(setOf(Doubt.Disguised, Doubt.NotTheStore), doubts("https://evil.example/login", "https://zapstore.dev/login"))
        assertTrue(Doubt.Disguised in doubts("https://evil.example/", "github.com"))
        assertTrue(Doubt.NotTheStore in doubts("https://zapst0re.dev"))
        assertTrue(Doubt.NotTheStore in doubts("https://zap-store-support.com/x", "help"))
        assertTrue(Doubt.Letters in doubts("https://z\u0430pstore.dev", "here"))
        assertTrue(Doubt.Letters in doubts("https://xn--zpstore-4nf.dev", "here"))
        assertTrue(Doubt.Number in doubts("https://203.0.113.7/a", "here"))
        assertTrue(Doubt.Download in doubts("https://example.org/fixed/slot-update.apk?x=1", "the fixed version"))

        // A long lead in front of the real site.
        assertEquals("evil.example", to("https://zapstore.dev.login.evil.example/")!!.site)
        // What stands before the @ is a name to sign in with, and it never travels along.
        val at = to("https://zapstore.dev@evil.example/a", "here")!!
        assertEquals("evil.example", at.site)
        assertEquals("https://evil.example/a", at.url)
        assertTrue(Doubt.Disguised in at.doubts && !at.store)
        // Browsers read a backslash as a slash. A reader that doesn't would see the store here.
        val back = to("https://evil.example\\@zapstore.dev/", "here")!!
        assertEquals("evil.example", back.site)
        assertFalse(back.store)
        // A port isn't part of the name, and another port isn't the same place.
        assertEquals("example.org", to("https://example.org:8443/a")!!.site)
        assertTrue(":8443" in to("https://example.org:8443/a")!!.address)

        for (nothing in listOf("javascript:alert(1)", "file:///etc/passwd", "https://", "https:///evil.example", "https://localhost/a", "https://zapstore%2Edev/", "https://a..b/", "nostr:npub1", "https://exam ple.org"))
            assertNull(to(nothing, "here"), nothing)
    }

    @Test
    fun `a stranger's server can't send more than slot asked for`() = runBlocking {
        val sent = AtomicLong()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/small") { x -> x.sendResponseHeaders(200, 1000); x.responseBody.use { it.write(ByteArray(1000)) } }
        server.createContext("/told") { x -> x.sendResponseHeaders(200, 900_000_000L); runCatching { x.responseBody.write(ByteArray(10)) }; x.close() }
        // Says nothing about its size and never ends by itself.
        server.createContext("/endless") { x ->
            x.sendResponseHeaders(200, 0)
            runCatching { x.responseBody.use { out -> val part = ByteArray(64 * 1024); while (sent.get() < 400_000_000L) { out.write(part); sent.addAndGet(part.size.toLong()) } } }
        }
        server.createContext("/gone") { x -> x.sendResponseHeaders(404, 4); x.responseBody.use { it.write(ByteArray(4)) } }
        server.createContext("/slow") { x -> x.sendResponseHeaders(200, 0); runCatching { Thread.sleep(6_000) }; x.close() }
        server.executor = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
        server.start()
        val http = jvmHttpClient()
        try {
            withTimeout(30_000) {
                val at = "http://localhost:${server.address.port}"
                assertEquals(1000, http.fetch("$at/small", 1000)!!.size)
                assertNull(http.fetch("$at/small", 999))
                assertNull(http.fetch("$at/told", 1_000_000))
                assertNull(http.fetch("$at/endless", 1_000_000))
                assertTrue(sent.get() < 60_000_000, "read on after the limit: ${sent.get()}")
                assertNull(http.fetch("$at/gone", 1000))
                assertNull(http.fetch("$at/slow", 1000, patienceMs = 700))
            }
        } finally {
            http.close(); server.stop(0)
        }
    }

    // The recovery file

    private val home = File.createTempFile("slot", "").apply { delete(); mkdirs() }
    private val scopes = mutableListOf<CoroutineScope>()
    private val none = object : PictureTool {
        override suspend fun icon(parts: IconParts) = PictureTool.Result(parts.foreground, "image/png", 512, 512)
        override suspend fun square(picture: ByteArray) = PictureTool.Result(picture, "image/png", 512, 512)
        override suspend fun screenshot(picture: ByteArray) = PictureTool.Result(picture, "image/png", 540, 960)
    }
    private suspend fun slot(name: String): Slot = Slot(
        DesktopPlatform(File(home, name), keychain = false), StoreConfig.Zapstore.isolated("ws://127.0.0.1:9", "http://127.0.0.1:9", "localhost"), none,
        CoroutineScope(SupervisorJob() + Dispatchers.Default).also(scopes::add),
    ).also { it.load() }
    private suspend fun Slot.tide() = accept(assertIs<Intake.Ready>(inspect(DroppedFile(File(home, "tide.apk").apply { writeBytes(resource("tide.apk")) }))))

    @AfterTest
    fun clean() { scopes.forEach { it.cancel() }; home.deleteRecursively() }

    @Test
    fun `only keys that nobody could bring back ask for a new file`() = runBlocking {
        withTimeout(60_000) {
            val slot = slot("a")
            fun safety() = slot.state.value.recovery.safety
            assertEquals(Safety.Nothing, safety())
            // A profile in a signer app, connected and then connected again: its key was never here.
            val away = slot.signers.create()
            val access = Access.Remote("ab".repeat(32), listOf("ws://127.0.0.1:9"))
            slot.addProfile(Connected(away.publicKey, access, away.secret), "Away")
            slot.addProfile(Connected(away.publicKey, access, away.secret))
            assertEquals(Safety.Nothing, safety())

            slot.tide()
            assertEquals(Safety.Unsaved, safety())
            slot.recoverySaved("correct horse battery", Spot.Loose)
            assertEquals(Safety.OnlyHere, safety())
            slot.recoveryCopied()
            assertEquals(Safety.Safe, safety())
            slot.addProfile(Connected(away.publicKey, access, away.secret))
            assertEquals(Safety.Safe, safety(), "connecting again loses nothing")

            // A new key: neither the file nor the copy holds it.
            slot.addProfile(slot.signers.create(), "Here")
            assertEquals(Safety.Outdated, safety())
            slot.recoverySaved(spot = Spot.Device)
            assertEquals(Safety.OnlyHere, safety(), "the copy is older than the key")
            slot.recoverySaved(spot = Spot.Cloud)
            assertEquals(Safety.Safe, safety())
            // Copies with another password no longer count.
            slot.recoverySaved(spot = Spot.Device); slot.recoveryCopied()
            slot.recoverySaved("another long password", Spot.Device)
            assertEquals(Safety.OnlyHere, safety())
        }
    }

    @Test
    fun `the file keeps itself current and never loses a key`() = runBlocking {
        withTimeout(90_000) {
            val slot = slot("a")
            val app = slot.tide()
            val old = slot.addProfile(slot.signers.create(), "Old")
            val file = File(home, "My apps.slotrecovery")
            val word = "correct horse battery"
            file.writeBytes(slot.recoveryFile(word))
            slot.recoverySaved(word, Spot.Cloud, file.path)
            assertTrue(slot.removeProfile(old.id))
            assertEquals(Safety.Safe, slot.state.value.recovery.safety, "a file that holds too much is no reason to worry")

            val read: suspend (String) -> ByteArray? = { File(it).takeIf { f -> f.exists() }?.readBytes() }
            val write: suspend (String, ByteArray) -> Boolean = { p, b -> File(p).writeBytes(b); true }
            val new = slot.addProfile(slot.signers.create(), "New")
            assertEquals(Safety.Outdated, slot.state.value.recovery.safety)
            assertTrue(slot.renewRecovery(read, write))
            assertEquals(Safety.Safe, slot.state.value.recovery.safety)
            val now = RecoveryFile.read(file.readBytes(), word)
            for (key in listOf("seal/${app.sealId}", "profile/${old.id}", "profile/${new.id}")) assertTrue(key in now.secrets, key)
            assertNull(now.state.recovery.place, "where the file lies is nobody else's business")

            // A new device gets everything, including what was removed here.
            val other = slot("b")
            val (content, used) = RecoveryFile.open(file.readBytes(), " $word ")
            assertEquals(word, used)
            other.restore(content, used)
            assertEquals(setOf("Old", "New"), other.state.value.profiles.map { it.name }.toSet())
            assertEquals(Safety.Safe, other.state.value.recovery.safety)
            assertNotNull(other.state.value.recovery.triedAt)

            // The stick isn't plugged in, or something else lies there: nothing is touched, and the person is asked again.
            slot.addProfile(slot.signers.create(), "Third")
            val elsewhere = File(home, "gone").also { file.renameTo(it) }
            assertFalse(slot.renewRecovery(read, write))
            assertFalse(file.exists())
            file.writeText("holiday pictures")
            assertFalse(slot.renewRecovery(read, write))
            assertEquals("holiday pictures", file.readText())
            assertEquals(Safety.Outdated, slot.state.value.recovery.safety)

            // Trying the old file finds the missing key and doesn't count as a success.
            val trial = slot.tryRecovery(elsewhere.readBytes(), word)
            assertEquals(listOf("Third"), trial.missing)
            assertEquals(listOf(app.name), trial.apps)
            assertNull(slot.state.value.recovery.triedAt)
            slot.tryRecovery(slot.recoveryFile(word), word)
            assertNotNull(slot.state.value.recovery.triedAt)
            assertEquals(RecoveryProblem.Kind.WrongPassword, assertFailsWith<RecoveryProblem> { slot.tryRecovery(elsewhere.readBytes(), "wrong horse battery") }.kind)
        }
    }

    @Test
    fun `passwords are read as people type them and weak ones are refused`() {
        val content = dev.slot.core.publish.RecoveryContent(5, dev.slot.core.model.SlotState(), mapOf("a" to "c2VjcmV0"))
        val file = RecoveryFile.write(content, "abcd-efgh-jkmn-pqrs-tuvw", logN = 12)
        for (typed in listOf("abcd-efgh-jkmn-pqrs-tuvw", "abcdefghjkmnpqrstuvw", "Abcd efgh jkmn pqrs tuvw", " abcd-efgh-jkmn-pqrs-tuvw\n")) assertEquals("abcd-efgh-jkmn-pqrs-tuvw", RecoveryFile.open(file, typed).second, typed)
        assertFailsWith<RecoveryProblem> { RecoveryFile.open(file, "abcd-efgh-jkmn-pqrs-tuvx") }
        for (weak in listOf("aaaaaaaaaaaa", "1234567890", "password123", "Passwort2026!", "qwertzuiop", "abcdefghijkl", "zapstore2026", "1212121212")) assertTrue(RecoveryFile.tooSimple(weak), weak)
        for (good in listOf("correct horse battery", "abcd-efgh-jkmn-pqrs-tuvw", "Tasse Wolke Fahrrad", "k8#mPq2!xZr7")) assertFalse(RecoveryFile.tooSimple(good), good)
    }

    @Test
    fun `reminders come when they help and not more often`() {
        val day = Recovery.DAY
        val r = Recovery(savedAt = 0, secretsVersion = 1, savedVersion = 1, spot = Spot.Cloud)
        assertFalse(r.tryDue(29 * day)); assertTrue(r.tryDue(31 * day))
        assertFalse(r.copy(triedAt = 31 * day).tryDue(200 * day)); assertTrue(r.copy(triedAt = 31 * day).tryDue(212 * day))
        assertFalse(r.copy(quietUntil = 45 * day).tryDue(40 * day))
        assertFalse(r.copy(secretsVersion = 2).tryDue(400 * day), "saving comes before trying")
    }
}
