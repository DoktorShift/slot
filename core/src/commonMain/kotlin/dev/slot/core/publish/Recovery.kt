package dev.slot.core.publish

import com.vitorpamplona.quartz.nip49PrivKeyEnc.SCrypt
import com.vitorpamplona.quartz.utils.LibSodiumInstance
import com.vitorpamplona.crypto.random.RandomInstance
import com.vitorpamplona.quartz.utils.UnicodeNormalizer
import dev.slot.core.model.SlotState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

@Serializable
class RecoveryContent(
    val createdAt: Long,
    val state: SlotState,
    /** Vault entries by id, Base64. */
    val secrets: Map<String, String>,
    /** Icons and pictures by file name, Base64. */
    val files: Map<String, String> = emptyMap(),
)

class RecoveryProblem(val kind: Kind) : Exception(kind.name) {
    enum class Kind { NotARecoveryFile, NewerVersion, WrongPassword }
}

/**
 * One encrypted file that brings everything back on another computer.
 *
 * Layout: a readable first line naming the format, one line of parameters, then the encrypted
 * content. The key comes from the password through scrypt (64 MiB), the content is sealed with
 * XChaCha20-Poly1305 and bound to the parameters.
 */
object RecoveryFile {
    const val EXTENSION = "slotrecovery"
    const val MIN_PASSWORD = 10

    /** True for passwords that are long enough and still the first ones anybody would try. */
    fun tooSimple(password: String): Boolean {
        val p = password.lowercase()
        val letters = p.filter { it.isLetter() }
        return p.toSet().size < 5 || letters.isNotEmpty() && letters in COMMON || RUNS.any { p in it }
    }

    private val COMMON = setOf(
        "password", "passwort", "mypassword", "meinpasswort", "passwordpassword", "passwortpasswort", "secret", "geheim", "qwerty", "qwertz", "iloveyou", "ichliebedich", "letmein",
        "admin", "administrator", "welcome", "willkommen", "hallo", "hello", "slot", "zapstore", "recovery", "bitcoin", "nostr", "android", "test", "abc",
    )
    private val RUNS = listOf("0123456789012345678901234567890", "9876543210987654321098765432109876543210", "abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyz", "qwertyuiopasdfghjklzxcvbnm", "qwertzuiopasdfghjklyxcvbnm")
    private const val MAGIC = "slot recovery file"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private class Header(val version: Int = 1, val logN: Int, val salt: String, val nonce: String)

    fun write(content: RecoveryContent, password: String, logN: Int = 16): ByteArray {
        require(password.length >= MIN_PASSWORD) { "password is too short" }
        val salt = RandomInstance.bytes(16)
        val nonce = RandomInstance.bytes(24)
        val header = json.encodeToString(Header.serializer(), Header(1, logN, Base64.encode(salt), Base64.encode(nonce)))
        val plain = json.encodeToString(RecoveryContent.serializer(), content).encodeToByteArray()
        val key = key(password, salt, logN)
        val sealed = ByteArray(plain.size + 16)
        try {
            check(LibSodiumInstance.cryptoAeadXChaCha20Poly1305IetfEncrypt(sealed, plain, header.encodeToByteArray(), key, nonce, key)) { "encryption failed" }
        } finally {
            key.fill(0)
            plain.fill(0)
        }
        return "$MAGIC\n$header\n".encodeToByteArray() + sealed
    }

    fun read(file: ByteArray, password: String): RecoveryContent {
        val first = file.indexOf('\n'.code.toByte())
        if (first < 0 || first > 64 || file.decodeToString(0, first) != MAGIC) throw RecoveryProblem(RecoveryProblem.Kind.NotARecoveryFile)
        var second = first + 1
        while (second < file.size && second < first + 1024 && file[second] != '\n'.code.toByte()) second++
        val text = file.decodeToString(first + 1, second)
        val header = runCatching { json.decodeFromString(Header.serializer(), text) }.getOrNull() ?: throw RecoveryProblem(RecoveryProblem.Kind.NotARecoveryFile)
        if (header.version > 1) throw RecoveryProblem(RecoveryProblem.Kind.NewerVersion)
        // Bounds the memory a hostile file can ask for: 2^18 is 256 MiB.
        if (header.logN !in 10..18 || second + 17 > file.size) throw RecoveryProblem(RecoveryProblem.Kind.NotARecoveryFile)
        val sealed = file.copyOfRange(second + 1, file.size)
        val key = key(password, Base64.decode(header.salt), header.logN)
        val plain = ByteArray(sealed.size - 16)
        try {
            val ok = runCatching {
                LibSodiumInstance.cryptoAeadXChaCha20Poly1305IetfDecrypt(plain, key, sealed, text.encodeToByteArray(), Base64.decode(header.nonce), key)
            }.getOrDefault(false)
            if (!ok) throw RecoveryProblem(RecoveryProblem.Kind.WrongPassword)
            return json.decodeFromString(RecoveryContent.serializer(), plain.decodeToString())
        } finally {
            key.fill(0)
            plain.fill(0)
        }
    }

    /** Opens [file] with what somebody typed from a slip of paper, and says which password it was in the end. */
    fun open(file: ByteArray, typed: String): Pair<RecoveryContent, String> {
        val all = spellings(typed)
        for ((i, password) in all.withIndex()) try {
            return read(file, password) to password
        } catch (e: RecoveryProblem) {
            if (e.kind != RecoveryProblem.Kind.WrongPassword || i == all.lastIndex) throw e
        }
        throw RecoveryProblem(RecoveryProblem.Kind.WrongPassword)
    }

    /** As typed, and as slot would have suggested it: people leave out the dashes, put spaces instead or begin with a capital. */
    private fun spellings(typed: String): List<String> {
        val signs = typed.lowercase().filter { it.isLetterOrDigit() }
        return listOfNotNull(typed, typed.trim(), signs.takeIf { it.length == 20 }?.chunked(4)?.joinToString("-")).distinct()
    }

    private fun key(password: String, salt: ByteArray, logN: Int): ByteArray {
        val bytes = UnicodeNormalizer().normalizeNFKC(password).encodeToByteArray()
        return SCrypt.scrypt(bytes, salt, 1 shl logN, 8, 1, 32).also { bytes.fill(0) }
    }
}
