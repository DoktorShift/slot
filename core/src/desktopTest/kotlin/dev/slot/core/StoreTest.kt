package dev.slot.core

import dev.slot.core.apk.AppFile
import dev.slot.core.apk.IconParts
import dev.slot.core.apk.Inspection
import com.vitorpamplona.quartz.nip01Core.signers.eventTemplate
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.relay.filters.Filter
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip19Bech32.toNpub
import com.vitorpamplona.quartz.nip19Bech32.toNsec
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.io.hexToBytes
import dev.slot.core.model.Door
import dev.slot.core.model.Release
import dev.slot.core.model.SlotApp
import dev.slot.core.model.Stop
import dev.slot.core.model.Trouble
import dev.slot.core.net.Comment
import dev.slot.core.net.StoreConfig
import dev.slot.core.net.Thanks
import dev.slot.core.publish.Intake
import dev.slot.core.publish.LoadNotice
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.Publisher
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.SealPlan
import dev.slot.core.publish.Slot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.net.URI
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Publishes to a local copy of Zapstore's own server. Runs only when one is listening
 * (see docs/testing.md); it never talks to the real store.
 */
class StoreTest {
    private val config = StoreConfig.Zapstore.isolated("ws://127.0.0.1:3334", "http://localhost:3335", "localhost")
    private val folders = mutableListOf<File>()
    private val scopes = mutableListOf<CoroutineScope>()
    private val keep = object : PictureTool {
        override suspend fun icon(parts: IconParts) = PictureTool.Result(parts.foreground, "image/png", 512, 512)
        override suspend fun square(picture: ByteArray) = PictureTool.Result(picture, "image/png", 512, 512)
        override suspend fun screenshot(picture: ByteArray) = PictureTool.Result(picture, "image/png", 540, 960)
    }

    private fun folder() = File.createTempFile("slot", "").apply { delete(); mkdirs() }.also(folders::add)

    private suspend fun slot(home: File = folder(), nowhere: StoreConfig? = null): Slot {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also(scopes::add)
        return Slot(DesktopPlatform(home, keychain = false), nowhere ?: config, keep, scope).also { it.load() }
    }

    @AfterTest
    fun clean() {
        scopes.forEach { it.cancel() }
        folders.forEach { it.deleteRecursively() }
    }

    private fun live() = runCatching { URI("http://127.0.0.1:3337/allow?id=" + "a".repeat(64)).toURL().readText() }.isSuccess
    private fun allow(key: String) = URI("http://127.0.0.1:3337/allow?id=$key").toURL().readText()
    private fun file(name: String) = DroppedFile(File(folder(), name).apply { writeBytes(resource(name)) })
    private suspend fun Slot.settled(id: String): SlotApp = withTimeout(60_000) { state.first { s -> s.app(id)?.job.let { it != null && (it.finished || it.trouble != null) } }.app(id)!! }

    private fun check(block: suspend () -> Unit) {
        if (!live()) return println("SKIPPED: no local store server")
        runBlocking { withTimeout(100_000) { block() } }
    }

    /** One long story, because each step depends on the one before. */
    @Test
    fun `from a builder's file to a published app and its update`() = check {
        val home = folder()
        val slot = slot(home)
        val intake = assertIs<Intake.Ready>(slot.inspect(file("tide.apk")))
        assertEquals(SealPlan.Ask, intake.plan)
        val builderSeal = intake.facts.signature!!.sha256

        var app = slot.accept(intake)
        val seal = slot.state.value.seal(app.sealId)!!
        assertEquals(seal.sha256, app.draft!!.certificate)
        assertTrue(seal.sha256 != builderSeal)
        assertTrue(!slot.state.value.recovery.current, "a new key asks for a new recovery file")

        val me = slot.addProfile(slot.signers.create(), "Nordwand Climbing")
        slot.assign(app.id, me.id)
        slot.editListing(app.id, app.listing.copy(summary = "Tides at a glance", description = "Shows the tide."))

        // A stranger is refused before anything is uploaded.
        slot.publish(app.id)
        app = slot.settled(app.id)
        assertEquals(Trouble.NotAdmitted, app.job!!.trouble)
        assertEquals(Stop.Admission, app.job!!.stop)
        assertEquals(Door.Closed, slot.state.value.profile(me.id)!!.admission.door)
        assertNull(slot.catalog.find(app.id))
        assertTrue(app.atDoor(slot.state.value.profile(me.id)))
        val request = slot.accessRequest(app, me)
        assertTrue(app.id in request.first && "npub1" in request.second && "new, made for publishing" in request.second)
        slot.markAsked(me.id)
        assertNotNull(slot.state.value.profile(me.id)!!.admission.askedAt)
        assertNull(slot.state.value.profile(me.id)!!.admission.openedAt)

        // slot was closed meanwhile. A new instance picks the job up.
        scopes.last().cancel()
        allow(me.id)
        val later = slot(home)
        later.work(app.id)
        withTimeout(60_000) { later.state.first { it.app(app.id)!!.job!!.let { j -> j.finished || j.trouble != null && j.trouble != Trouble.NotAdmitted } } }
        app = later.state.value.app(app.id)!!
        assertNull(app.job!!.trouble, "stopped at ${app.job!!.stop}: ${app.job!!.detail}")
        assertTrue(app.isPublished)
        assertNotNull(later.state.value.profile(me.id)!!.admission.openedAt, "the moment the door opened is kept")
        assertTrue(app.justIn(later.state.value.profile(me.id)))

        val listed = assertNotNull(later.catalog.find(app.id))
        assertEquals(me.id, listed.publisher)
        assertEquals("Tides at a glance", listed.listing.summary)
        assertEquals(seal.sha256, listed.certificate)
        assertEquals(me.id, listed.ownerProof(later.platform.now())!!.owner)
        assertTrue(app.proofUntil!! > later.platform.now() + 700L * 24 * 3600)

        // The same file again: the build number didn't change, so slot raises it.
        val update = assertIs<Intake.Ready>(later.inspect(file("tide.apk")))
        assertEquals(SealPlan.Reapply, update.plan)
        val before = app.releases.single().versionCode
        app = later.accept(update)
        assertEquals(before + 1, app.draft!!.versionCode)
        assertEquals(before, app.draft!!.raisedFrom)
        later.editNotes(app.id, "Second try")
        // A name without any number, and with a space, which ends up in the records' addresses.
        later.editVersion(app.id, "First light ")
        delay(1100)
        later.publish(app.id)
        app = later.settled(app.id)
        assertNull(app.job!!.trouble, "stopped at ${app.job!!.stop}: ${app.job!!.detail}")
        assertEquals(listOf(before + 1, before), app.releases.map { it.versionCode })
        assertEquals("Second try", later.catalog.find(app.id)!!.releases.first().notes)
        assertEquals("First light", later.catalog.find(app.id)!!.releases.first().versionName)

        // Listing only.
        delay(1100)
        later.dismissJob(app.id)
        later.editListing(app.id, app.listing.copy(summary = "Know the tide"))
        later.publishListing(app.id)
        app = later.settled(app.id)
        assertNull(app.job!!.trouble, "${app.job!!.detail}")
        assertEquals("Know the tide", later.catalog.find(app.id)!!.listing.summary)

        // A different computer: the store knows the app, slot there doesn't have the seal.
        val other = slot()
        assertEquals(SealPlan.Taken, assertIs<Intake.Ready>(other.inspect(file("tide.apk"))).plan)

        // The recovery file brings everything back.
        val backup = later.recoveryFile("correct horse")
        later.recoverySaved()
        assertTrue(later.state.value.recovery.current)
        other.restore(RecoveryFile.read(backup, "correct horse"))
        assertEquals("Nordwand Climbing", other.state.value.profile(me.id)!!.name)
        val again = assertIs<Intake.Ready>(other.inspect(file("tide.apk")))
        assertEquals(SealPlan.Reapply, again.plan)
        app = other.accept(again)
        delay(1100)
        other.publish(app.id)
        app = other.settled(app.id)
        assertNull(app.job!!.trouble, "restored copy stopped at ${app.job!!.stop}: ${app.job!!.detail}")
        assertEquals(before + 2, other.catalog.find(app.id)!!.releases.first().versionCode)

        // What people say, and the answer.
        val visitor = other.signers.create().secret!!
        val listing = other.relays.fetch(config.relay, Filter(kinds = listOf(32267), tags = mapOf("d" to listOf(app.id)))).single()
        // Written the way Zapstore's own app writes one: by address, never by event id.
        val address = "32267:${listing.pubKey}:${app.id}"
        val comment = NostrSignerInternal(KeyPair(visitor)).sign(eventTemplate<CommentEvent>(CommentEvent.KIND, "Lovely app. Dark mode?", other.platform.now()) {
            for (t in listOf(arrayOf("A", address), arrayOf("K", "32267"), arrayOf("P", listing.pubKey), arrayOf("a", address), arrayOf("k", "32267"), arrayOf("p", listing.pubKey), arrayOf("i", app.id), arrayOf("v", "1.0.0"))) add(t)
        })
        assertTrue(other.relays.announce(listOf(config.relay), comment), "the store refused the comment")
        val said = assertNotNull(other.feedback(app.id)).comments.single()
        assertEquals("Lovely app. Dark mode?", said.text)
        assertTrue(!said.answered && !said.fromMe)
        assertEquals("1.0.0", said.version)
        val answer = assertNotNull(other.reply(app.id, said, "It's on the way."))
        // An answer to the answer, a comment of one's own, and a record that carries a link to a person.
        assertNotNull(other.reply(app.id, answer, "And here it is."))
        delay(1100)
        assertNotNull(other.comment(app.id, "New: a dark mode. Thanks to nostr:${other.signers.create().publicKey.hexToBytes().toNpub()}"))
        val talk = assertNotNull(other.feedback(app.id))
        assertTrue(talk.comments.single { it.id == said.id }.answered)
        assertEquals(said.id, talk.comments.single { it.id == answer.id }.replyTo)
        assertEquals(2, talk.threads.size)
        val own = talk.threads.first().voice as Comment
        assertTrue(own.fromMe && own.replyTo == null && "](https://zapstore.dev/profile/npub1" in own.text, own.text)
        assertEquals(app.live!!.versionName, own.version)
        assertEquals(listOf("Lovely app. Dark mode?", "It's on the way.", "And here it is."), generateSequence(talk.threads.last()) { it.answers.singleOrNull() }.map { it.voice.text }.toList())

        // A release from another tool appears here, a text that only exists here stays.
        other.update { s -> s.withApp(s.app(app.id)!!.let { it.copy(releases = it.releases.drop(1), edited = true, listing = it.listing.copy(summary = "Not published yet")) }) }
        assertTrue(other.refresh(app.id, 0))
        assertEquals(listOf(before + 2, before + 1, before), other.state.value.app(app.id)!!.releases.map { it.versionCode })
        assertEquals("Not published yet", other.state.value.app(app.id)!!.listing.summary)
        other.update { s -> s.withApp(s.app(app.id)!!.copy(edited = false)) }
        other.refresh(app.id, 0)
        assertEquals("Know the tide", other.state.value.app(app.id)!!.listing.summary)

        // Taking it down.
        delay(1100)
        other.dismissJob(app.id)
        other.takeDown(app.id)
        app = other.settled(app.id)
        assertNull(app.job!!.trouble, "${app.job!!.detail}")
        assertNull(other.catalog.find(app.id))
        assertTrue(app.removed)
    }

    /** Without an answer slot must never conclude that the store doesn't know an app. */
    @Test
    fun `being offline is not the same as being new`() = runBlocking {
        val nowhere = StoreConfig.Zapstore.isolated("ws://127.0.0.1:9", "http://127.0.0.1:9", "localhost")
        val slot = slot(nowhere = nowhere)
        val intake = assertIs<Intake.Ready>(slot.inspect(file("tide.apk")))
        assertTrue(!intake.storeChecked)
        val app = slot.accept(intake)
        slot.assign(app.id, slot.addProfile(slot.signers.create(), "Somebody").id)
        slot.publish(app.id)
        assertEquals(Trouble.Offline, slot.settled(app.id).job!!.trouble)
        slot.update { s -> s.withApp(s.app(app.id)!!.copy(job = null, releases = listOf(Release("1", 1, "", 1, "", 1)))) }
        assertTrue(!slot.refresh(app.id, 0))
        assertTrue(!slot.state.value.app(app.id)!!.missing, "an unreachable store proves nothing")
    }

    @Test
    fun `a damaged state is set aside and the last good one returns`() = runBlocking {
        val home = folder()
        val first = slot(home)
        val me = first.addProfile(first.signers.create(), "Nordwand Climbing")
        scopes.last().cancel()
        assertEquals("Nordwand Climbing", slot(home).state.value.profile(me.id)!!.name)
        scopes.last().cancel()
        val state = home.walk().first { it.name == "slot.json" }
        state.writeText(state.readText().take(40))
        File(state.parentFile, "in-1-left.over").writeText("x")
        val back = slot(home)
        assertEquals(LoadNotice.Restored, back.notice.value)
        assertEquals("Nordwand Climbing", back.state.value.profile(me.id)!!.name)
        assertTrue(state.parentFile.list()!!.any { it.startsWith("slot-damaged-") })
        assertTrue(File(state.parentFile, "in-1-left.over").exists(), "nothing is removed while the state was in doubt")
        scopes.last().cancel()
        assertEquals(LoadNotice.None, slot(home).notice.value)
        assertTrue(!File(state.parentFile, "in-1-left.over").exists())
    }

    @Test
    fun `reads what people paste as an address for thanks`() {
        assertEquals("maria@btc.mybuho.de", Thanks.read(" lightning:Maria@btc.mybuho.de\n"))
        for (wrong in listOf("maria", "maria@", "maria@localhost", "https://go.mybuho.de", "lnbc1qqq", "a b@c.de", "x@y.de/z")) assertNull(Thanks.read(wrong), wrong)
        assertEquals(3724, Publisher.waitTime("rate-limited: retry in 1h2m3.5s"))
        assertNull(Publisher.waitTime("rate-limited: slow down chief"))
    }

    @Test
    fun `an app bundle becomes an installable app`() = check {
        val slot = slot()
        val intake = assertIs<Intake.Ready>(slot.inspect(file("app.aab")))
        assertEquals(SealPlan.Create, intake.plan)
        val app = slot.accept(intake)
        val stored = slot.platform.storage.open(app.draft!!.file.name)!!
        val facts = assertIs<Inspection.App>(AppFile.inspect(stored)).facts
        assertEquals(intake.facts.packageId, facts.packageId)
        assertEquals(app.draft!!.certificate, slot.platform.sealer!!.verify(app.draft!!.file))
    }

    /** Zapstore's official tool publishes the same sealed file with the same details. The records must match. */
    @Test
    fun `writes the same records as Zapstore's own tool`() = check {
        val zsp = System.getenv("ZSP")?.let(::File)?.takeIf { it.canExecute() } ?: return@check println("SKIPPED: set ZSP to compare")
        val slot = slot()
        val intake = assertIs<Intake.Ready>(slot.inspect(file("tide.apk")))
        val key = slot.signers.create()
        val me = slot.addProfile(key, "Oracle")
        allow(me.id)
        var app = slot.accept(intake)
        slot.assign(app.id, me.id)
        val shot = slot.screenshot(DroppedFile(File(folder(), "s.png").apply { writeBytes(intake.facts.icon!!.foreground) }))!!
        slot.editListing(app.id, app.listing.copy(name = "Tide", summary = "Tides at a glance", description = "Shows the tide.", pictures = listOf(shot), categories = listOf("weather", "sailing"), website = "https://example.org", license = "MIT"))
        slot.editNotes(app.id, "First.")
        slot.update { s -> s.withApp(s.app(app.id)!!.let { it.copy(draft = it.draft!!.copy(nips = listOf("01", "46"))) }) }
        val apk = File(folder(), "app.apk")
        (slot.platform.storage as dev.slot.core.jvm.FileStorage).file(app.draft!!.file.name).copyTo(apk)
        slot.publish(app.id)
        app = slot.settled(app.id)
        assertNull(app.job!!.trouble, "${app.job!!.stop} ${app.job!!.detail}")
        suspend fun records() = slot.relays.fetch(
            config.relay,
            com.vitorpamplona.quartz.nip01Core.relay.filters.Filter(kinds = listOf(32267), tags = mapOf("d" to listOf(app.id)), authors = listOf(me.id)),
            com.vitorpamplona.quartz.nip01Core.relay.filters.Filter(kinds = listOf(30063, 3063), tags = mapOf("i" to listOf(app.id)), authors = listOf(me.id)),
        )
        val ours = records().associateBy { it.kind }
        assertEquals(listOf("01", "46"), slot.state.value.app(app.id)!!.live!!.nips, "kept for the next version")
        val dir = apk.parentFile
        File(dir, "icon.png").writeBytes(intake.facts.icon!!.foreground)
        File(dir, "notes.md").writeText("First.")
        File(dir, "zapstore.yaml").writeText(
            "name: Tide\nsummary: Tides at a glance\ndescription: Shows the tide.\nrelease_source: ./app.apk\nicon: ./icon.png\nimages: [./icon.png]\ntags: [weather, sailing]\nwebsite: https://example.org\nlicense: MIT\nrelease_notes: ./notes.md\nsupported_nips: [\"46\", \"01\"]\n",
        )
        delay(1100)
        val p = ProcessBuilder(zsp.path, "publish", "--json", "--quiet", "--skip-preview", "--no-compress", "--skip-metadata", "--overwrite-release", "--overwrite-app-event", "zapstore.yaml").directory(dir).redirectErrorStream(true)
        p.environment().putAll(mapOf("RELAYS" to config.relay, "BLOSSOM_URL" to config.files, "SIGN_WITH" to key.secret!!.toNsec(), "HOME" to dir.path))
        val run = p.start()
        val text = run.inputStream.readBytes().decodeToString()
        assertEquals(0, run.waitFor(), text)
        val theirs = records().filter { it.id !in ours.values.map { o -> o.id } }.associateBy { it.kind }
        for (kind in listOf(32267, 3063, 30063)) {
            // The release names its asset by id, and the file name on disk is the person's own business.
            fun norm(e: com.vitorpamplona.quartz.nip01Core.core.Event) = e.tags.map { it.toList() }.filter { it[0] !in setOf("e", "filename") }.sortedBy { it.joinToString("|") }
            val a = assertNotNull(ours[kind])
            val b = assertNotNull(theirs[kind], "zsp wrote no $kind: $text")
            assertEquals(norm(b).joinToString("\n"), norm(a).joinToString("\n"), "kind $kind")
            assertEquals(b.content, a.content, "kind $kind")
        }
        delay(1100)
        slot.dismissJob(app.id)
        slot.takeDown(app.id)
        assertNull(slot.settled(app.id).job!!.trouble)
    }
}
