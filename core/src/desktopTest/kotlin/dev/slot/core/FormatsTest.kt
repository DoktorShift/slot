package dev.slot.core

import dev.slot.core.apk.AppFile
import dev.slot.core.apk.FileKind
import dev.slot.core.apk.FileProblem
import dev.slot.core.apk.Inspection
import dev.slot.core.io.MemorySource
import dev.slot.core.io.PureSha256
import dev.slot.core.io.pureInflate
import dev.slot.core.io.sha256
import dev.slot.core.io.toHex
import dev.slot.core.jvm.KeyFiles
import dev.slot.core.model.Profile
import dev.slot.core.model.SlotState
import dev.slot.core.platform.SealFailed
import dev.slot.core.publish.RecoveryContent
import dev.slot.core.publish.RecoveryFile
import dev.slot.core.publish.RecoveryProblem
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

fun resource(name: String): ByteArray = FormatsTest::class.java.getResourceAsStream("/$name")!!.readBytes()

class FormatsTest {
    @Test
    fun `plain Kotlin SHA-256 matches the platform`() {
        val r = Random(1)
        for (n in listOf(0, 1, 55, 56, 63, 64, 65, 119, 120, 1000, 100_001)) {
            val data = r.nextBytes(n)
            val pure = PureSha256().apply { data.toList().chunked(37).forEach { update(it.toByteArray()) } }.digest()
            assertEquals(sha256(data).toHex(), pure.toHex(), "$n bytes")
        }
    }

    @Test
    fun `plain Kotlin inflate matches the platform`() {
        val r = Random(2)
        val samples = listOf(ByteArray(0), ByteArray(5000), r.nextBytes(70_000), "slot ".repeat(4000).encodeToByteArray(), ByteArray(200_000) { (it * it % 23).toByte() })
        for (data in samples) for (level in listOf(0, 1, 6, 9)) {
            val d = Deflater(level, true).apply { setInput(data); finish() }
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (!d.finished()) out.write(buf, 0, d.deflate(buf))
            assertContentEquals(data, pureInflate(out.toByteArray(), data.size))
        }
    }

    @Test
    fun `reads a real APK`() = runTest {
        val seen = assertIs<Inspection.App>(AppFile.inspect(MemorySource(resource("tide.apk")))).facts
        println("apk: ${seen.packageId} '${seen.name}' ${seen.versionName}/${seen.versionCode} sdk ${seen.minSdk}-${seen.targetSdk} abis=${seen.abis} cert=${seen.signature?.sha256?.take(12)} icon=${seen.icon?.foreground?.size} perms=${seen.permissions} problems=${seen.problems}")
        assertEquals(FileKind.Apk, seen.kind)
        assertTrue(seen.usable)
        assertTrue(seen.signature != null)
    }

    @Test
    fun `reads an app bundle`() = runTest {
        val seen = assertIs<Inspection.App>(AppFile.inspect(MemorySource(resource("app.aab")))).facts
        println("aab: ${seen.packageId} '${seen.name}' ${seen.versionName}/${seen.versionCode} sdk ${seen.minSdk}-${seen.targetSdk}")
        assertEquals(FileKind.Bundle, seen.kind)
        assertEquals(null, seen.signature)
    }

    private fun zip(vararg names: String) = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> names.forEach { z.putNextEntry(ZipEntry(it)); z.write(1); z.closeEntry() } } }.toByteArray()

    @Test
    fun `explains files that are not Android apps`() = runTest {
        suspend fun problem(b: ByteArray) = assertIs<Inspection.Unusable>(AppFile.inspect(MemorySource(b))).problem
        assertEquals(FileProblem.NotAnApp, problem("hello".encodeToByteArray()))
        assertEquals(FileProblem.NotAnApp, problem(ByteArray(100_000)))
        assertEquals(FileProblem.IphoneApp, problem(zip("Payload/My.app/Info.plist")))
        assertEquals(FileProblem.SourceCode, problem(zip("proj/package.json", "proj/src/App.tsx")))
        assertEquals(FileProblem.AppSet, problem(zip("splits/base-master.apk", "toc.pb")))
        assertEquals(FileProblem.Damaged, problem(zip("AndroidManifest.xml")))
        assertEquals(FileProblem.Damaged, problem(resource("tide.apk").copyOf(60_000)))
    }

    @Test
    fun `random damage never crashes the reader`() = runTest {
        val r = Random(3)
        for (name in listOf("tide.apk", "app.aab")) {
            val good = resource(name)
            repeat(400) {
                val bad = good.copyOf()
                repeat(1 + r.nextInt(12)) { bad[r.nextInt(bad.size)] = r.nextInt().toByte() }
                AppFile.inspect(MemorySource(bad))
            }
        }
    }

    @Test
    fun `recovery file opens only with its password`() {
        val content = RecoveryContent(5, SlotState(profiles = listOf(Profile("ab", "Näme"))), mapOf("profile/ab" to "c2VjcmV0"))
        val file = RecoveryFile.write(content, "correct horse", logN = 12)
        assertTrue("c2VjcmV0" !in file.decodeToString() && "Näme" !in file.decodeToString())
        val back = RecoveryFile.read(file, "correct horse")
        assertEquals("Näme", back.state.profiles.single().name)
        assertEquals("c2VjcmV0", back.secrets["profile/ab"])
        assertEquals(RecoveryProblem.Kind.WrongPassword, assertFailsWith<RecoveryProblem> { RecoveryFile.read(file, "wrong horse!") }.kind)
        file[file.size - 3] = (file[file.size - 3] + 1).toByte()
        assertEquals(RecoveryProblem.Kind.WrongPassword, assertFailsWith<RecoveryProblem> { RecoveryFile.read(file, "correct horse") }.kind)
        assertEquals(RecoveryProblem.Kind.NotARecoveryFile, assertFailsWith<RecoveryProblem> { RecoveryFile.read(resource("tide.apk"), "correct horse") }.kind)
    }

    @Test
    fun `opens the key files Android tools make`() {
        val dir = File.createTempFile("keys", "").apply { delete(); mkdirs() }
        val tool = File(System.getProperty("java.home"), "bin/keytool").path
        fun make(name: String, type: String, alg: List<String>, alias: String = "upload") = File(dir, name).also {
            val cmd = listOf(tool, "-genkeypair", "-keystore", it.path, "-storetype", type, "-storepass", "secret-1", "-keypass", "secret-1", "-alias", alias, "-dname", "CN=Test", "-validity", "9999") + alg
            check(ProcessBuilder(cmd).redirectErrorStream(true).start().run { inputStream.readBytes(); waitFor() } == 0)
        }
        try {
            val rsa = listOf("-keyalg", "RSA", "-keysize", "2048")
            for ((name, type, alg) in listOf(Triple("a.jks", "JKS", rsa), Triple("b.p12", "PKCS12", rsa), Triple("c.p12", "PKCS12", listOf("-keyalg", "EC", "-groupname", "secp256r1")))) {
                val f = make(name, type, alg).readBytes()
                val s = KeyFiles.read(f, "secret-1", null)
                assertEquals(if (name == "c.p12") "EC" else "RSA", s.algorithm, name)
                assertEquals(SealFailed.Reason.WrongPassword, assertFailsWith<SealFailed> { KeyFiles.read(f, "nope", null) }.reason, name)
                val again = KeyFiles.read(KeyFiles.write(s, "another-1"), "another-1", null)
                assertContentEquals(s.certificate, again.certificate, name)
                assertContentEquals(s.privateKeyPkcs8, again.privateKeyPkcs8, name)
            }
            make("a.jks", "JKS", rsa, "second")
            val two = File(dir, "a.jks").readBytes()
            assertEquals(listOf("second", "upload"), KeyFiles.aliases(two, "secret-1").sorted())
            assertEquals(SealFailed.Reason.SeveralKeys, assertFailsWith<SealFailed> { KeyFiles.read(two, "secret-1", null) }.reason)
            KeyFiles.read(two, "secret-1", "second")
        } finally {
            dir.deleteRecursively()
        }
    }
}
