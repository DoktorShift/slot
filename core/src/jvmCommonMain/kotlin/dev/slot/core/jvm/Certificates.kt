package dev.slot.core.jvm

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.Signature
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Writes the self-signed certificate that identifies an app. Plain DER, so no extra library is needed on Android. */
internal object Certificates {
    private const val YEARS = 50L

    fun selfSigned(pair: KeyPair, commonName: String, now: Instant): ByteArray {
        val algorithm = seq(oid(1, 2, 840, 113549, 1, 1, 11), byteArrayOf(5, 0))
        val name = seq(set(seq(oid(2, 5, 4, 3), tlv(0x0c, commonName.take(64).ifBlank { "App" }.encodeToByteArray()))))
        val start = now.minusSeconds(24 * 3600)
        val body = seq(
            tlv(0xa0, integer(BigInteger.TWO)),
            integer(BigInteger(64, java.security.SecureRandom()).add(BigInteger.ONE)),
            algorithm,
            name,
            seq(time(start), time(start.atZone(ZoneOffset.UTC).plusYears(YEARS).toInstant())),
            name,
            pair.public.encoded,
        )
        val signature = Signature.getInstance("SHA256withRSA").run { initSign(pair.private); update(body); sign() }
        return seq(body, algorithm, tlv(0x03, byteArrayOf(0) + signature))
    }

    private fun time(t: Instant): ByteArray {
        val z = t.atZone(ZoneOffset.UTC)
        return if (z.year < 2050) tlv(0x17, DateTimeFormatter.ofPattern("yyMMddHHmmss'Z'").format(z).encodeToByteArray())
        else tlv(0x18, DateTimeFormatter.ofPattern("yyyyMMddHHmmss'Z'").format(z).encodeToByteArray())
    }

    private fun integer(v: BigInteger) = tlv(0x02, v.toByteArray())
    private fun seq(vararg parts: ByteArray) = tlv(0x30, join(parts))
    private fun set(vararg parts: ByteArray) = tlv(0x31, join(parts))
    private fun join(parts: Array<out ByteArray>) = ByteArrayOutputStream().apply { parts.forEach(::write) }.toByteArray()

    private fun oid(vararg n: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(n[0] * 40 + n[1])
        for (x in n.drop(2)) {
            var shift = 28
            while (shift > 0 && x shr shift == 0) shift -= 7
            while (shift >= 0) { out.write(((x shr shift) and 0x7f) or if (shift > 0) 0x80 else 0); shift -= 7 }
        }
        return tlv(0x06, out.toByteArray())
    }

    private fun tlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        when {
            content.size < 0x80 -> out.write(content.size)
            content.size < 0x100 -> { out.write(0x81); out.write(content.size) }
            content.size < 0x10000 -> { out.write(0x82); out.write(content.size shr 8); out.write(content.size) }
            else -> { out.write(0x83); out.write(content.size shr 16); out.write(content.size shr 8); out.write(content.size) }
        }
        out.write(content)
        return out.toByteArray()
    }
}
