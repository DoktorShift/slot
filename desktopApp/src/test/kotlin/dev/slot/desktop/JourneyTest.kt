package dev.slot.desktop

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.vitorpamplona.quartz.nip22Comments.CommentEvent
import dev.slot.core.desktop.DesktopPlatform
import dev.slot.core.desktop.DroppedFile
import dev.slot.core.model.Profile
import dev.slot.core.model.Release
import dev.slot.core.model.SlotApp
import dev.slot.core.model.SlotState
import dev.slot.core.model.Theme
import dev.slot.core.net.Comment
import dev.slot.core.net.Feedback
import dev.slot.core.net.GitHubDownloads
import dev.slot.core.net.StoreConfig
import dev.slot.core.platform.PickedFile
import dev.slot.core.publish.Slot
import dev.slot.ui.AppScreen
import dev.slot.ui.Host
import dev.slot.ui.InsightsScreen
import dev.slot.ui.CommentsScreen
import dev.slot.ui.LocalCompact
import dev.slot.ui.LocalHost
import dev.slot.ui.LocalSlot
import dev.slot.ui.LocalUi
import dev.slot.ui.Route
import dev.slot.ui.SlotTheme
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
        fun waitFor(text: String, ready: () -> Boolean = { seen(text) }) {
            try { test.waitUntil(timeoutMillis = 30_000L) { ready() } } catch (e: Throwable) { look("stuck"); throw AssertionError("“$text” never appeared; see $name stuck", e) }
        }
        fun tap(text: String) {
            val node = test.onAllNodes((hasText(text, substring = true) or hasContentDescription(text, substring = true)) and hasClickAction())
            waitFor(text) { node.fetchSemanticsNodes().isNotEmpty() }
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
            me.waitFor(t("One file brings it all back", "Eine Datei bringt alles zurück")); me.look("recovery")
            me.tap(t("Copy", "Kopieren")); val word = host.clipboard
            assertTrue(Regex("([a-z0-9]{4}-){4}[a-z0-9]{4}").matches(word))
            me.type(t("Now type the last four", "Tippe jetzt die letzten vier"), word.takeLast(4))
            me.tap(t("Save recovery file", "Sicherungsdatei sichern"))
            me.waitFor(t("Where should the second one go?", "Wohin mit der zweiten?")); me.look("copy")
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

    /** No server or real keys. A repeatable conversation, then a failed refresh. */
    @Test fun insights() {
        val locale = Locale.getDefault()
        try {
            for ((width, language) in listOf(390 to Locale.ENGLISH, 980 to Locale.GERMAN, 1024 to Locale.ENGLISH, 340 to Locale.GERMAN)) {
                Locale.setDefault(language)
                val de = language == Locale.GERMAN
                val slot = slot(folder())
                val host = FakeHost(ArrayDeque(), folder())
                val now = slot.platform.now()
                val profile = Profile("a".repeat(64), "Nordwand Studio")
                val releases = listOf(2, 9, 12, 24).mapIndexed { index, days ->
                    Release("1.${3 - index}", 4L - index, publishedAt = now - days * 86400L, sha256 = "b".repeat(64), size = 123456)
                }
                val app = SlotApp("org.example.tide", "Tide", profile.id, releases = releases)
                val state = SlotState(profiles = listOf(profile), apps = listOf(app))
                val names = listOf("Mira Lind", "Theo Park", "Luca", "Alma", "Nadia", "Max", "Ines", "Émile", "Jonas")
                val lines = if (de) listOf(
                    "Könnte ich zwei Häfen speichern? Ich wechsle oft zwischen Kiel und Laboe.",
                    "Ein kleines Sternchen neben jedem Hafen wäre schön.",
                    "Die neuen Farben sind auf dem Wasser viel besser zu lesen. Danke!",
                    "Funktioniert die Vorhersage auch ohne Empfang?",
                    "Heute habe ich zum ersten Mal die Erinnerung ausprobiert. Genau richtig.",
                    "Gibt es die Gezeiten auch als Widget?",
                    "Der Kontrast ist jetzt viel besser!",
                    "Könnt ihr bald auch Helgoland hinzufügen?",
                ) else listOf(
                    "Could I save two harbours? I switch between Dover and Ramsgate most weekends.",
                    "A little star next to each harbour would be lovely.",
                    "The new colours are so much easier to read out on the water. Thank you!",
                    "Can I still see the forecast if I lose signal?",
                    "Tried the tide reminder for the first time this morning. Perfect timing.",
                    "Any plans for a home screen widget?",
                    "The higher contrast makes such a difference!",
                    "Could you add a sunrise time next to the chart?",
                )
                fun post(i: Int, at: Long, text: String, reply: Int? = null, mine: Boolean = false): Comment {
                    val version = releases.firstOrNull { it.publishedAt <= at }?.versionName ?: "1.0"
                    val tags = if (reply == null) arrayOf(arrayOf("v", version)) else arrayOf(arrayOf("e", reply.toString().padStart(64, '0')), arrayOf("k", "1111"))
                    val author = if (mine) profile.id else (i % 9).toString().repeat(64)
                    val event = CommentEvent(i.toString().padStart(64, '0'), author, at, tags, text, "0".repeat(128))
                    return Comment(event, if (mine) profile.name else names[i % names.size], null, mine)
                }
                val comments = List(15) { i ->
                    val days = listOf(1, 8, 15, 22)[when { i < 8 -> 0; i < 11 -> 1; i < 14 -> 2; else -> 3 }]
                    post(i, now - days * 86400L - (if (i == 1) -2 else i) * 3600, lines[i % lines.size], if (i == 1) 0 else null)
                } + post(20, now - 3600, if (de) "Gute Idee! Wäre eine Liste deiner Häfen auf dem Startbildschirm hilfreich?" else
                    "A favourites list sounds useful. Would you want both tide times on the home screen?", 0, true)
                val answers = ArrayDeque(listOf(Feedback(comments, emptyList(), emptyList()), null, Feedback(emptyList(), emptyList(), emptyList())))
                val github = GitHubDownloads {
                    """[{"tag_name":"v1.3","assets":[{"name":"tide-1.3.apk","download_count":24},{"name":"tide-1.3.dmg","download_count":17}]}]""".encodeToByteArray()
                }
                var navigator: dev.slot.ui.Navigator? = null
                SkikoComposeUiTest(width * 2, 1720, density = Density(2f)).runTest {
                    setContent {
                        val scope = rememberCoroutineScope()
                        val ui = remember {
                            Ui(slot, host, scope, SnackbarHostState(), github) { answers.removeFirstOrNull() }.apply { nav.go(Route.App(app.id)); navigator = nav }
                        }
                        SlotTheme(if (de) Theme.Dark else Theme.Light, true) {
                            CompositionLocalProvider(LocalUi provides ui, LocalSlot provides slot, LocalHost provides host, LocalCompact provides (width < 600)) {
                                Surface {
                                    when (val route = ui.nav.current) {
                                        is Route.Insights -> InsightsScreen(app, profile)
                                        is Route.Comments -> CommentsScreen(app, profile, route)
                                        else -> AppScreen(app, state)
                                    }
                                }
                            }
                        }
                    }
                    val me = Person(this, "insights-$width")
                    me.waitFor(if (de) "8 Kommentare" else "8 comments")
                    me.look("app")
                    me.tap(if (de) "Einblicke" else "Insights")
                    me.waitFor(if (de) "Letzte 28 Tage" else "Last 28 days")
                    me.look("activity")
                    me.tap(if (de) "Woche 2" else "Week 2")
                    assertTrue(me.seen(if (de) "1 in den 7 Tagen davor" else "1 in the previous 7 days"))
                    me.tap(if (de) "Versionen" else "Versions")
                    me.look("versions")
                    me.tap(if (de) "Kommentare lesen" else "Read comments")
                    me.waitFor("Mira Lind")
                    me.look("inbox")
                    if (width < 760) me.tap("Mira Lind")
                    me.waitFor("Theo Park")
                    me.look("thread")
                    me.tap(if (de) "Antwort an Mira" else "Reply to Mira")
                    me.waitFor(if (de) "Antwort senden" else "Send answer")
                    me.type(if (de) "Deine Antwort, für alle sichtbar" else "Your answer, visible to everyone", if (de) "Welche Häfen nutzt du?" else "Which harbour do you use most?")
                    me.look("reply")
                    if (width < 600) {
                        me.tap(if (de) "Schließen" else "Close")
                        me.waitFor(if (de) "Entwurf" else "Draft")
                        runOnIdle { navigator!!.back() }
                    } else {
                        me.tap(if (de) "Abbrechen" else "Cancel")
                    }
                    me.tap(if (de) "Ohne Antwort" else "No reply yet")
                    me.waitFor("Theo Park")
                    me.look("pending")
                    val search = onNode(hasSetTextAction())
                    search.performTextReplacement("no such post")
                    me.waitFor(if (de) "Keine passenden Gespräche" else "No conversations match")
                    search.performTextReplacement("Luca")
                    me.waitFor("Luca")
                    runOnIdle { navigator!!.back() }
                    me.waitFor(if (de) "Letzte 28 Tage" else "Last 28 days")
                    me.tap("1.3")
                    me.waitFor("Mira Lind")
                    assertTrue(!me.seen("1.2"))
                    runOnIdle { navigator!!.back() }
                    me.tap(if (de) "Für Entwickler" else "For developers")
                    me.waitFor(if (de) "APK-SHA" else "APK SHA")
                    me.type(if (de) "Link zum öffentlichen Repository" else "Public repository link", "https://github.com/example/tide")
                    me.tap(if (de) "Auf GitHub nachsehen" else "Check GitHub")
                    me.waitFor("tide-1.3.dmg")
                    onNode(hasText("tide-1.3.dmg")).performScrollTo()
                    me.look("details")
                    me.tap(if (de) "Aktualisieren" else "Refresh")
                    me.waitFor(if (de) "zuletzt gefundenen" else "last comments found")
                    assertTrue(me.seen(if (de) "9 Profilen" else "9 profiles"))
                    me.tap(if (de) "Aktualisieren" else "Refresh")
                    me.waitFor(if (de) "Hier gibt es noch keine" else "No comments from other")
                    assertTrue(!me.seen(if (de) "Kommentare nach Version" else "Comments by version"))
                }
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test fun `on a computer`() = journey("desktop", 1180, 820, Theme.Light, Locale.ENGLISH, full = true)
}
