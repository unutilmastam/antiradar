package uz.itcode.ogoh.core.network

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Request signature (docs/04-backend-api.md §2.2), identical to the server's RequestSignature:
 * HMAC-SHA256(secret, METHOD \n target \n timestamp \n sha256hex(body)), hex, lower case.
 * The key is the raw 32-byte secret. Pure JVM: unit-tested with the server's vectors.
 */
object RequestSigner {
    fun canonical(method: String, target: String, timestamp: Long, body: ByteArray): String =
        method.uppercase() + "\n" + target + "\n" + timestamp + "\n" + sha256Hex(body)

    fun sign(secret: ByteArray, method: String, target: String, timestamp: Long, body: ByteArray): String {
        val mac = Mac.getInstance(HMAC)
        mac.init(SecretKeySpec(secret, HMAC))
        return mac.doFinal(canonical(method, target, timestamp, body).toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private const val HMAC = "HmacSHA256"
}
