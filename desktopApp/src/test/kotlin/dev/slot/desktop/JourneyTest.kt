package dev.slot.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.model.Theme
import dev.slot.core.net.StoreConfig
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Slot
import dev.slot.ui.Host
import dev.slot.ui.Pick
import dev.slot.ui.Pictures
import dev.slot.ui.SlotWindow
import dev.slot.ui.Ui
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import java.net.URI
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.sin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Uses the real interface like a person does, and keeps a picture of every step in build/journey. */
@OptIn(ExperimentalTestApi::class)
class JourneyTest {
    private val folders = mutableListOf<File>()
    private val scopes = mutableListOf<CoroutineScope>()
    private val shots = File(System.getProperty("user.dir"), "build/journey").apply { mkdirs() }

    private class FakeHost(val files: ArrayDeque<File>, val saved: File) : Host {
        override val version = "1.0.0"
        override val hasShareSheet = false
        val opened = mutableListOf<String>()
        var clipboard = ""
        override suspend fun pick(what: Pick, several: Boolean): List<PickedFile> = if (several) files.toList().also { files.clear() }.map { DroppedFile(it) } else listOfNotNull(files.removeFirstOrNull()?.let { DroppedFile(it) })
        override suspend fun save(name: String, bytes: ByteArray): Boolean { File(saved, name).writeBytes(bytes); return true }
        override fun open(url: String): Boolean { opened += url; return true }
        override fun share(text: String) = Unit
        override fun copy(text: String, secret: Boolean) { clipboard = text }
        override suspend fun paste(): String? = clipboard.ifEmpty { null }
        override fun notify(title: String) = Unit
        override fun locale() = Locale.getDefault().toLanguageTag()
    }

    private fun folder() = File.createTempFile("slot", "").apply { delete(); mkdirs() }.also(folders::add)
    private val local = StoreConfig.Zapstore.isolated("ws://127.0.0.1:3334", "http://localhost:3335", "localhost")
    private fun slot(home: File): Slot = Slot(DesktopPlatform(home, keychain = false), local, Pictures, CoroutineScope(SupervisorJob() + Dispatchers.Default).also(scopes::add))
    private fun allow(id: String) = URI("http://127.0.0.1:3337/allow?id=$id").toURL().readText()
    private fun live() = runCatching { allow("a".repeat(64)) }.isSuccess

    @AfterTest
    fun clean() { scopes.forEach { it.cancel() }; folders.forEach { it.deleteRecursively() } }

    private inner class Person(val test: SkikoComposeUiTest, val name: String) {
        private var n = 0
        fun seen(text: String) = test.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        fun waitFor(text: String) {
            try { test.waitUntil(timeoutMillis = 30_000L) { seen(text) } } catch (e: Throwable) { look("stuck"); throw AssertionError("“$text” never appeared; see $name stuck", e) }
        }
        fun tap(text: String) {
            waitFor(text)
            val node = test.onAllNodes((hasText(text, substring = true) or hasContentDescription(text, substring = true)) and hasClickAction())
            try { node[0].performScrollTo() } catch (_: AssertionError) { }
            node[0].performClick()
            test.waitForIdle()
        }
        fun type(label: String, text: String) {
            val f = test.onNode(hasSetTextAction() and hasContentDescription(label))
            f.performScrollTo(); f.performTextReplacement(text); test.waitForIdle()
        }
        /** Lets springs and page transitions finish, then takes a picture. */
        fun look(what: String) {
            test.mainClock.advanceTimeBy(1600); test.waitForIdle(); Thread.sleep(120); test.waitForIdle()
            val image = test.onAllNodes(isRoot())[0].captureToImage().toAwtImage()
            ImageIO.write(image, "png", File(shots, "%s-%02d-%s.png".format(name, ++n, what)))
        }
    }

    private fun shot(i: Int, folder: File): File {
        val im = BufferedImage(1080, 2160, BufferedImage.TYPE_INT_RGB)
        val g = im.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.paint = GradientPaint(0f, 0f, listOf(Color(0x0D3B4C), Color(0xF2E8D5), Color(0x12232E))[i], 0f, 2160f, listOf(Color(0x3E8E9E), Color(0xE3C9A0), Color(0x2F6F7E))[i])
        g.fillRect(0, 0, 1080, 2160)
        g.color = if (i == 1) Color(0x24404A) else Color.WHITE
        g.font = Font("Helvetica", Font.BOLD, 150); g.drawString(listOf("14:32", "Today", "3.1 m")[i], 90, 420)
        g.font = Font("Helvetica", Font.PLAIN, 58); g.drawString(listOf("High tide", "Harbour north", "and rising")[i], 96, 520)
        val p = Path2D.Double().apply { moveTo(0.0, 1300.0); for (x in 0..1080 step 8) lineTo(x.toDouble(), 1300 + 160 * sin(x / 170.0 + i)); lineTo(1080.0, 2160.0); lineTo(0.0, 2160.0); closePath() }
        g.color = Color(255, 255, 255, 50); g.fill(p); g.stroke = BasicStroke(6f); g.dispose()
        return File(folder, "shot$i.png").also { ImageIO.write(im, "png", it) }
    }

    private fun journey(name: String, width: Int, height: Int, theme: Theme, language: Locale, full: Boolean) {
        if (!live()) return println("SKIPPED: no local store server (see docs/testing.md)")
        Locale.setDefault(language)
        val home = folder(); val saved = folder(); val files = ArrayDeque<File>()
        val host = FakeHost(files, saved)
        val slot = slot(home)
        runBlocking { slot.load(); slot.setSettings(slot.state.value.settings.copy(theme = theme, reduceMotion = true)) }
        val apk = File(folder(), "tide.apk").apply { writeBytes(File("../core/src/desktopTest/resources/tide.apk").readBytes()) }
        val de = language.language == "de"
        fun t(en: String, german: String) = if (de) german else en
        var ui: Ui? = null
        SkikoComposeUiTest(width * 2, height * 2, density = Density(2f)).runTest {
            setContent { SlotWindow(slot, host) { ui = it } }
            val me = Person(this, name)
            me.waitFor(t("Put your app out there", "Bring deine App nach draußen")); me.look("arrive")
            files += apk
            me.tap(t("Choose a file", "Datei wählen"))
            me.waitFor(t("Has anyone installed", "Hat schon jemand")); me.look("recognised")
            me.tap(t("No, or only me", "Nein, oder nur ich")); me.tap(t("Make it mine", "Zu meiner machen"))
            me.waitFor(t("Who is it from?", "Von wem ist sie?")); me.type(t("Name", "Name"), "Nordwand Studio"); me.look("profile")
            me.tap(t("Continue", "Weiter"))
            me.waitFor(t("One file to keep safe", "Eine Datei zum Aufbewahren")); me.look("recovery")
            val word = onAllNodesWithText("-", substring = true).fetchSemanticsNodes().flatMap { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text] }.map { it.text }.first { Regex("([a-z0-9]{4}-){4}[a-z0-9]{4}").matches(it) }
            me.type(t("Written down? Type the last four characters", "Aufgeschrieben? Tippe die letzten vier Zeichen"), word.takeLast(4))
            me.tap(t("Save recovery file", "Sicherungsdatei sichern"))
            me.waitFor(t("One more copy, somewhere else", "Noch eine Kopie an einem anderen Ort")); me.look("copy")
            me.tap(t("Remind me later", "Später erinnern"))
            me.waitFor(t("How should people see it?", "Stell deine App vor"))
            assertTrue(saved.listFiles()!!.single().name.endsWith(".slotrecovery"))
            me.type(t("In one sentence", "In einem Satz"), t("Tides for your harbour at a glance", "Die Gezeiten deines Hafens auf einen Blick"))
            for (i in 0..2) files += shot(i, home)
            me.tap(t("Add a picture", "Bild hinzufügen")); waitUntil(timeoutMillis = 20_000L) { slot.state.value.apps.single().listing.pictures.size == 3 }
            me.look("describe")
            val id = slot.state.value.apps.single().id
            me.tap(t("Publish ${slot.state.value.apps.single().name}", "veröffentlichen"))
            me.waitFor(t("Zapstore would like to meet you first", "Zapstore möchte dich erst kennenlernen")); me.look("ask")
            me.tap(t("Open the request", "Anfrage öffnen"))
            assertTrue(host.opened.single().startsWith("https://github.com/zapstore/zapstore/issues/new?title="))
            me.tap(t("I’ve sent it", "Ich habe sie abgeschickt")); me.waitFor(t("Zapstore has your request", "Zapstore hat deine Anfrage")); me.look("waiting")
            allow(slot.state.value.profiles.single().id)
            me.tap(t("Look now", "Jetzt nachsehen"))
            me.waitFor(t("is out in the world", "ist in der Welt")); me.look("live")
            if (!full) return@runTest runBlocking { slot.takeDown(id); }.also { waitUntil(timeoutMillis = 20_000L) { slot.state.value.app(id)?.removed == true } }
            me.tap(t("Show a code", "Code zum Scannen")); me.look("code"); me.tap(t("Close", "Schließen"))
            me.tap(t("Done", "Fertig")); me.waitFor(t("Ownership", "Eigentum")); me.look("app")
            files += apk
            me.tap(t("Publish an update", "Update veröffentlichen")); me.waitFor(t("Everything fits", "Alles passt")); me.look("update-file")
            me.tap(t("Continue", "Weiter")); me.waitFor(t("What’s new?", "Was ist neu?")); me.type(t("What’s new?", "Was ist neu?"), "Clearer night colours."); me.look("update")
            runCatching { me.tap("Publish 1") }.onFailure { me.look("update-stuck"); throw it }
            me.waitFor("is live"); me.look("update-live")
            me.tap("Done"); me.waitFor("Ownership")
            me.tap("Google"); me.look("google"); me.tap("Close")
            me.tap("Edit page"); me.waitFor("Publish changes"); me.type("In one sentence", "Tides, clear and simple"); me.look("edit")
            me.tap("Publish changes"); me.waitFor("Your changes are live"); me.look("edit-live")
            assertEquals("Tides, clear and simple", runBlocking { slot.catalog.find(id) }!!.listing.summary)
            me.tap("Done"); me.waitFor("Ownership")
            runOnIdle { ui!!.nav.root(dev.slot.ui.Route.Home) }; me.waitFor("Add an app"); me.look("home")
            runOnIdle { ui!!.nav.root(dev.slot.ui.Route.Profiles) }; me.waitFor("Each app stays"); me.look("profiles")
            me.tap("Nordwand Studio"); me.waitFor("Public ID"); me.look("profile-page")
            me.tap("Thank-yous"); me.waitFor("Let people thank you"); me.look("thanks"); runOnIdle { ui!!.nav.back() }
            runOnIdle { ui!!.nav.go(dev.slot.ui.Route.Connect()) }; me.waitFor("Connect your profile"); me.look("connect")
            runOnIdle { ui!!.nav.root(dev.slot.ui.Route.Settings) }; me.waitFor("Appearance"); me.look("settings")
            files += File(home, "readme.pdf").apply { writeText("%PDF") }
            runOnIdle { ui!!.addFile() }; me.waitFor("That isn’t an Android app"); me.look("wrong-file")
            runOnIdle { ui!!.nav.root(dev.slot.ui.Route.App(id)) }; me.tap("More"); me.tap("Take off Zapstore"); me.look("take-down")
            onAllNodes(hasText("Take off Zapstore") and hasClickAction()).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
            waitUntil(timeoutMillis = 30_000L) { slot.state.value.app(id)?.removed == true }
            me.look("removed")
        }
    }

    @Test fun `on a computer`() = journey("desktop", 1180, 820, Theme.Light, Locale.ENGLISH, full = true)
}
