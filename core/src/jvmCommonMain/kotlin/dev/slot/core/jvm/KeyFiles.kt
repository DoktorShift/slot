package dev.slot.core.jvm

import dev.slot.core.apk.Der
import dev.slot.core.platform.SealFailed
import dev.slot.core.platform.SealFailed.Reason
import dev.slot.core.platform.SealSecret
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.security.KeyFactory
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.UnrecoverableKeyException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec

/**
 * Reads the key files Android tools produce. PKCS#12 goes through the platform. The older Java
 * format is read here, because Android has no reader for it.
 */
internal object KeyFiles {
    private const val JKS = 0xfeedfeed.toInt()

    private class Entry(val alias: String, val open: () -> SealSecret)

    fun aliases(file: ByteArray, password: String) = entries(file, password).map { it.alias }

    fun read(file: ByteArray, password: String, alias: String?): SealSecret {
        val all = entries(file, password)
        if (all.isEmpty()) throw SealFailed(Reason.NotAKeyFile)
        if (alias == null && all.size > 1) throw SealFailed(Reason.SeveralKeys)
        return (if (alias == null) all.first() else all.firstOrNull { it.alias == alias } ?: throw SealFailed(Reason.NotAKeyFile)).open()
    }

    fun write(secret: SealSecret, password: String): ByteArray {
        val store = KeyStore.getInstance("PKCS12").apply { load(null, null) }
        store.setKeyEntry("app", privateKey(secret), password.toCharArray(), arrayOf(certificate(secret.certificate)))
        return ByteArrayOutputStream().also { store.store(it, password.toCharArray()) }.toByteArray()
    }

    fun privateKey(s: SealSecret): PrivateKey = KeyFactory.getInstance(s.algorithm).generatePrivate(PKCS8EncodedKeySpec(s.privateKeyPkcs8))

    fun certificate(der: ByteArray): X509Certificate =
        CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(der)) as X509Certificate

    private fun entries(file: ByteArray, password: String): List<Entry> {
        if (file.size < 16) throw SealFailed(Reason.NotAKeyFile)
        val magic = DataInputStream(ByteArrayInputStream(file)).readInt()
        return if (magic == JKS) jks(file, password) else pkcs12(file, password)
    }

    private fun pkcs12(file: ByteArray, password: String): List<Entry> {
        if (file[0] != 0x30.toByte()) throw SealFailed(Reason.NotAKeyFile)
        val store = KeyStore.getInstance("PKCS12")
        try {
            store.load(ByteArrayInputStream(file), password.toCharArray())
        } catch (e: IOException) {
            throw SealFailed(if (e.cause is UnrecoverableKeyException || e.message.orEmpty().contains("password", true) || e.message.orEmpty().contains("mac", true)) Reason.WrongPassword else Reason.NotAKeyFile, e)
        }
        return store.aliases().toList().filter { store.isKeyEntry(it) }.map { alias ->
            Entry(alias) {
                val key = try {
                    store.getKey(alias, password.toCharArray()) as? PrivateKey
                } catch (e: UnrecoverableKeyException) {
                    throw SealFailed(Reason.WrongPassword, e)
                } ?: throw SealFailed(Reason.UnsupportedKey)
                secret(key.encoded, key.algorithm, store.getCertificate(alias).encoded)
            }
        }
    }

    private fun secret(pkcs8: ByteArray, algorithm: String, certificate: ByteArray): SealSecret {
        val name = if (algorithm.startsWith("EC")) "EC" else algorithm
        if (name != "RSA" && name != "EC") throw SealFailed(Reason.UnsupportedKey)
        return SealSecret(pkcs8, certificate, name)
    }

    /** Sun's JKS layout: entries, then a keyed SHA-1 over everything before it. */
    private fun jks(file: ByteArray, password: String): List<Entry> {
        val body = file.size - 20
        val check = MessageDigest.getInstance("SHA-1").run {
            update(utf16(password)); update("Mighty Aphrodite".encodeToByteArray()); update(file, 0, body); digest()
        }
        if (!MessageDigest.isEqual(check, file.copyOfRange(body, file.size))) throw SealFailed(Reason.WrongPassword)
        val d = DataInputStream(ByteArrayInputStream(file, 0, body))
        try {
            d.readInt()
            val version = d.readInt()
            val out = mutableListOf<Entry>()
            repeat(d.readInt()) {
                val tag = d.readInt()
                val alias = d.readUTF()
                d.readLong()
                if (tag == 1) {
                    val key = ByteArray(d.readInt()).also(d::readFully)
                    val chain = List(d.readInt()) { certificate(d, version) }
                    out += Entry(alias) {
                        val pkcs8 = decrypt(key, password)
                        val cert = chain.firstOrNull() ?: throw SealFailed(Reason.NotAKeyFile)
                        secret(pkcs8, certificate(cert).publicKey.algorithm, cert)
                    }
                } else {
                    certificate(d, version)
                }
            }
            return out
        } catch (e: IOException) {
            throw SealFailed(Reason.NotAKeyFile, e)
        }
    }

    private fun certificate(d: DataInputStream, version: Int): ByteArray {
        if (version == 2) d.readUTF()
        return ByteArray(d.readInt()).also(d::readFully)
    }

    /** The key is masked with a chain of SHA-1 digests over the password. */
    private fun decrypt(encryptedInfo: ByteArray, password: String): ByteArray {
        val info = Der(encryptedInfo).sequence()
        info.skip()
        val data = info.content()
        val pass = utf16(password)
        val salt = data.copyOfRange(0, 20)
        val masked = data.copyOfRange(20, data.size - 20)
        val plain = ByteArray(masked.size)
        var digest = salt
        val sha = MessageDigest.getInstance("SHA-1")
        for (i in masked.indices) {
            if (i % 20 == 0) digest = sha.run { update(pass); update(digest); digest() }
            plain[i] = (masked[i].toInt() xor digest[i % 20].toInt()).toByte()
        }
        val expected = sha.run { update(pass); update(plain); digest() }
        if (!MessageDigest.isEqual(expected, data.copyOfRange(data.size - 20, data.size))) throw SealFailed(Reason.WrongPassword)
        return plain
    }

    private fun utf16(s: String) = ByteArray(s.length * 2) { (s[it / 2].code shr (if (it % 2 == 0) 8 else 0)).toByte() }
}
