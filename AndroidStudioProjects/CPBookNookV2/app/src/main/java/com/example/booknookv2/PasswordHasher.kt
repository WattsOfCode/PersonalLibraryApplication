package com.example.booknookv2

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2 password hashing. Stored format:
 *
 *     pbkdf2_sha256$<iterations>$<salt hex>$<hash hex>
 *
 * PBKDF2WithHmacSHA256 is available on Android 8.0 (API 26) and newer. On API 24-25 the hasher
 * falls back to PBKDF2WithHmacSHA1 and records "pbkdf2_sha1" in the stored value, so verify()
 * always uses the algorithm the hash was made with.
 *
 * Hashing is slow on purpose: call it off the main thread.
 */
object PasswordHasher {
    const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val PREFIX = "pbkdf2_"

    private val random = SecureRandom()

    fun hash(password: String, iterations: Int = ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val (name, jca) = bestAlgorithm()
        val hash = derive(jca, password, salt, iterations, KEY_BITS)
        return listOf(PREFIX + name, iterations.toString(), salt.toHex(), hash.toHex()).joinToString("$")
    }

    fun verify(password: String, stored: String): Boolean {
        if (isLegacy(stored)) return password.hashCode().toString() == stored
        val parts = stored.split('$')
        if (parts.size != 4) return false
        val jca = when (parts[0]) {
            PREFIX + "sha256" -> "PBKDF2WithHmacSHA256"
            PREFIX + "sha1" -> "PBKDF2WithHmacSHA1"
            else -> return false
        }
        val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
        val salt = parts[2].fromHex() ?: return false
        val expected = parts[3].fromHex()?.takeIf { it.isNotEmpty() } ?: return false
        val actual = try {
            derive(jca, password, salt, iterations, expected.size * 8)
        } catch (e: NoSuchAlgorithmException) {
            return false
        }
        return MessageDigest.isEqual(actual, expected)
    }

    /** Hashes from before this change were String.hashCode() values with no "pbkdf2_" prefix. */
    fun isLegacy(stored: String): Boolean = !stored.startsWith(PREFIX)

    /** True when a stored hash should be replaced after a successful login. */
    fun needsRehash(stored: String): Boolean {
        if (isLegacy(stored)) return true
        val parts = stored.split('$')
        val iterations = parts.getOrNull(1)?.toIntOrNull() ?: return true
        return iterations < ITERATIONS || parts[0] != PREFIX + bestAlgorithm().first
    }

    private fun bestAlgorithm(): Pair<String, String> = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        "sha256" to "PBKDF2WithHmacSHA256"
    } catch (e: NoSuchAlgorithmException) {
        "sha1" to "PBKDF2WithHmacSHA1"
    }

    private fun derive(jca: String, password: String, salt: ByteArray, iterations: Int, bits: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, bits)
        try {
            return SecretKeyFactory.getInstance(jca).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } catch (e: NumberFormatException) {
            null
        }
    }
}
