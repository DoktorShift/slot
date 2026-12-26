package dev.slot.core

import dev.slot.core.apk.IconParts
import dev.slot.core.apk.Page
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Intake
import dev.slot.core.publish.PictureTool
import dev.slot.core.publish.SealPlan
import dev.slot.core.publish.Slot
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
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

/** The package an AI hands over arrives as a finished setup, and its mistakes don't cost the person anything. */
class KitTest {
    private val home = File.createTempFile("slot", "").apply { delete(); mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tool = object : PictureTool {
        private fun of(b: ByteArray, w: Int, h: Int) = PictureTool.Result(b, "image/png", w, h).takeIf { b.isNotEmpty() }
        override suspend fun icon(parts: IconParts) = of(parts.foreground, 512, 512)
        override suspend fun square(picture: ByteArray) = of(picture, 512, 512)
        override suspend fun screenshot(picture: ByteArray) = of(picture, 540, 960)
    }
    private val slot by lazy { Slot(DesktopPlatform(home, keychain = false), StoreConfig.Zapstore.isolated("ws://127.0.0.1:9", "http://127.0.0.1:9", "localhost"), tool, scope).also { runBlocking { it.load() } } }

    @AfterTest
    fun clean() { scope.cancel(); home.deleteRecursively() }

    private fun pack(name: String, vararg files: Pair<String, ByteArray>, stored: Boolean = false) = DroppedFile(File(home, name).apply { writeBytes(zip(*files, stored = stored)) })
    private fun zip(vararg files: Pair<String, ByteArray>, stored: Boolean = false) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z ->
            for ((name, bytes) in files) {
                z.putNextEntry(ZipEntry(name).apply { if (stored) { method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = size; crc = CRC32().apply { update(bytes) }.value } })
                z.write(bytes)
                z.closeEntry()
            }
        }
    }.toByteArray()

    private val app = resource("tide.apk")
    private fun yaml(summary: String = "Tides for your harbour: simple and offline", more: String = "") = """
        # Zapstore
        name: "Tide & Co"   # the name
        summary: $summary
        description: |
          Shows when the water comes and goes.

          - Works **without internet**
          - No account
        tags: [tides, Sea, "sailing"]
        website: https://…
        repository: https://github.com/example/app
        license: MIT
        icon: ./icon.png
        images:
          - ./images/02.png
          - ./images/01.png
          - ./images/missing.png
          - https://elsewhere.net/spy.png
          - ../outside.png
        release_notes: ./notes.md
        release_source: ./app.apk
        $more
    """.trimIndent().encodeToByteArray()

    private fun png(n: Int) = byteArrayOf(1, 2, 3, n.toByte())

    @Test
    fun `a package brings the whole page along`() = runBlocking {
        withTimeout(60_000) {
            for (stored in listOf(false, true)) {
                val file = pack("tide-$stored.zip", "app.apk" to app, "zapstore.yaml" to yaml(), "icon.png" to png(9), "images/01.png" to png(1), "images/02.png" to png(2), "outside.png" to png(7), "notes.md" to "- First version\n".encodeToByteArray(), stored = stored)
                val seen = assertIs<Intake.Ready>(slot.inspect(file))
                assertTrue(seen.plan == SealPlan.Create || seen.plan == SealPlan.Ask)
                assertEquals(2, seen.kit!!.pictures)
                // Left before it began and found again, still with everything in it.
                slot.hold(seen)
                val again = assertIs<Intake.Ready>(slot.inspect(slot.reopen(slot.state.value.checked.single())!!))
                val out = slot.accept(again)
                assertEquals("Tide & Co", out.name)
                assertEquals("Tides for your harbour: simple and offline", out.listing.summary)
                assertEquals("Shows when the water comes and goes.\n\n- Works **without internet**\n- No account", out.listing.description)
                assertEquals(listOf("tides", "sea", "sailing"), out.listing.categories)
                assertEquals("", out.listing.website, "a blank nobody filled in")
                assertEquals("", out.listing.sourceCode, "an example address")
                assertEquals("MIT", out.listing.license)
                assertEquals("- First version", out.draft!!.notes)
                assertEquals(listOf(2, 1), out.listing.pictures.map { File(home, "files").resolve(it.file!!.name).let { f -> if (f.exists()) f else home.walk().first { w -> w.name == it.file!!.name } }.readBytes().last().toInt() })
                assertEquals(png(9).toList(), home.walk().first { it.name == out.listing.icon!!.file!!.name }.readBytes().toList())
                assertNull(home.walk().firstOrNull { it.name.startsWith("in-") }, "nothing is left lying around")
                slot.discardDraft(out.id)
            }
        }
    }

    @Test
    fun `a second package replaces what the first one said but never what the person wrote`() = runBlocking {
        withTimeout(60_000) {
            fun kit(name: String, summary: String, notes: String) = pack(name, "slot/app.apk" to app, "slot/zapstore.yaml" to yaml(summary, "supported_nips: [\"46\", \"01\"]"), "slot/icon.png" to png(9), "slot/images/01.png" to png(1), "slot/notes.md" to notes.encodeToByteArray(), "__MACOSX/slot/._app.apk" to png(0))
            val first = slot.accept(assertIs<Intake.Ready>(slot.inspect(kit("one.zip", "First", "- One"))))
            slot.editListing(first.id, first.listing.copy(description = "My own words"))
            val second = slot.accept(assertIs<Intake.Ready>(slot.inspect(kit("two.zip", "Second", "- Two"))))
            assertEquals("Second", second.listing.summary)
            assertEquals("My own words", second.listing.description)
            assertEquals("- Two", second.draft!!.notes)
            // A bare app file changes no word.
            val third = slot.accept(assertIs<Intake.Ready>(slot.inspect(DroppedFile(File(home, "tide.apk").apply { writeBytes(app) }))))
            assertEquals(second.listing, third.listing)
            assertEquals(listOf("01", "46"), third.draft!!.nips, "the next version speaks the same standards")
        }
    }

    @Test
    fun `packages come in every shape`() = runBlocking {
        withTimeout(60_000) {
            suspend fun ready(name: String, vararg files: Pair<String, ByteArray>) = assertIs<Intake.Ready>(slot.inspect(pack(name, *files)), name)
            // A build service wraps the ZIP once more.
            assertEquals(1, ready("artifact.zip", "tide.zip" to zip("app.apk" to app, "zapstore.yaml" to yaml(), "images/01.png" to png(1))).kit!!.pictures)
            // Only the app, as most services hand it out.
            assertEquals(false, ready("bare.zip", "app-release.apk" to app).kit!!.hasPage)
            // The description was forgotten, the pictures weren't.
            ready("bare2.zip", "out/app.apk" to app, "out/icon.png" to png(3), "out/screenshots/b.jpg" to png(4), "out/screenshots/a.jpg" to png(5)).kit!!.let { assertTrue(it.hasIcon); assertEquals(5, it.picture(0)!!.last().toInt()) }
            ready("universal.zip", "app-arm64.apk" to png(1), "app-universal-release.apk" to app)
            // These stay what they were.
            assertIs<Intake.Unusable>(slot.inspect(pack("pieces.zip", "base.apk" to app, "split.apk" to app)))
            assertIs<Intake.Unusable>(slot.inspect(pack("source.zip", "package.json" to png(1), "src/index.html" to png(1))))
            assertNull(assertIs<Intake.Ready>(slot.inspect(DroppedFile(File(home, "plain.apk").apply { writeBytes(app) }))).kit)
        }
    }

    /** For trying out the message on a real project: SLOT_KIT=/path/to/package.zip. Says what slot makes of it. */
    @Test
    fun `a package from outside becomes a setup`() = runBlocking {
        val file = System.getenv("SLOT_KIT")?.let(::File) ?: return@runBlocking println("SKIPPED: set SLOT_KIT to try a package")
        withTimeout(120_000) {
            val seen = assertIs<Intake.Ready>(slot.inspect(DroppedFile(file)))
            val app = slot.accept(seen)
            println("KIT ${seen.facts.packageId} ${seen.facts.versionName} (${seen.facts.versionCode}), Android ${seen.facts.minSdk} to ${seen.facts.targetSdk}, ${seen.facts.abis}, plan ${seen.plan}, test key ${seen.facts.hasTestSeal}, debuggable ${seen.facts.debuggable}")
            println("KIT permissions ${seen.facts.permissions}")
            println("KIT resealed ${app.draft!!.sealed}, ${app.listing.pictures.size} pictures, icon ${app.listing.icon != null}, standards ${app.draft!!.nips}, notes ${app.draft!!.notes}")
            println("KIT " + app.listing.copy(icon = null, pictures = emptyList()))
        }
    }

    @Test
    fun `the store description is read the way people and AIs write it`() {
        val official = Page.read(
            """
            repository: https://github.com/zapstore/zsp
            release_source: ./app-release.apk

            name: Example
            summary: A short plain-text summary
            description: |
              Longer **Markdown** description.
            license: MIT
            website: https://zapstore.dev
            tags: [productivity]

            icon: ./assets/icon.png
            images:
              - ./assets/screenshot.png
            release_notes: ./CHANGELOG.md

            supported_nips: ["01", "46"]
            min_allowed_version: 1.0.0
            metadata_sources: [fastlane, github]
            """.trimIndent(),
        )
        assertEquals(listOf("./assets/screenshot.png"), official["images"])
        assertEquals(listOf("01", "46"), official["supported_nips"])
        assertEquals(listOf("01", "46"), Page.nips(official))
        assertEquals(listOf("01", "07", "46", "B7"), Page.nips(Page.read("supported_nips:\n  - NIP-46\n  - 1\n  - \"b7\"\n  - 07 # browser\n  - 01\n  - all of them\n")))
        val l = Page.listing(official)
        assertEquals(listOf("Example", "A short plain-text summary", "Longer **Markdown** description.", "https://zapstore.dev", "https://github.com/zapstore/zsp"), listOf(l.name, l.summary, l.description, l.website, l.sourceCode))

        fun one(text: String) = Page.read(text)["summary"]?.first()
        assertEquals("It's 5 o'clock: \"tea\"", one("summary: 'It''s 5 o''clock: \"tea\"'"))
        assertEquals("Say \"hi\" – ü # not a comment", one("summary: \"Say \\\"hi\\\" \\u2013 ü # not a comment\"  # comment"))
        assertEquals("one two three", one("summary: one\n  two\n  three\nname: x"))
        assertEquals("C# for all", one("summary: C# for all # really"))
        assertEquals("A paragraph that wraps.\n\n- a\n- b", one("summary: >-\n  A paragraph\n  that wraps.\n\n  - a\n  - b\n"))
        assertEquals(listOf("a b", "c, d"), Page.read("tags:\n- a b\n- 'c, d'\nname: x")["tags"])
        assertEquals(listOf("a", "b"), Page.read("tags: [\n  a,\n  b,\n]")["tags"])
        assertEquals(emptyMap(), Page.read("just some words\n\n{}"))
        assertEquals("", Page.listing(Page.read("summary: (one sentence)\nwebsite: https://example.com\nrepository: null")).let { it.summary + it.website + it.sourceCode })

        assertEquals("- New", Page.newest("# Changelog\n\n## [Unreleased]\n\n## [1.2.0] - 2026-12-25\n- New\n\n## 1.1\n- Old"))
        assertEquals("## Better\n- New", Page.newest("## Better\n- New"))
        assertNotNull(Page.newest(""))
    }
}
