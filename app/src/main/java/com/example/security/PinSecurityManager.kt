package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

object PinSecurityManager {
    private const val SALT_LENGTH_BYTES = 16
    private const val HASH_ITERATIONS = 10_000

    data class HashedPin(
        val hash: String,
        val salt: String,
    )

    fun createHash(pin: String): HashedPin {
        val saltBytes = ByteArray(SALT_LENGTH_BYTES)
        SecureRandom().nextBytes(saltBytes)
        val saltEncoded = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hashEncoded = computeHash(pin, saltBytes)
        return HashedPin(hash = hashEncoded, salt = saltEncoded)
    }

    fun verifyPin(pin: String, storedHash: String, storedSalt: String): Boolean {
        if (storedHash.isEmpty() || storedSalt.isEmpty()) return false
        return try {
            val saltBytes = Base64.decode(storedSalt, Base64.NO_WRAP)
            val candidateBytes = Base64.decode(computeHash(pin, saltBytes), Base64.NO_WRAP)
            val expectedBytes = Base64.decode(storedHash, Base64.NO_WRAP)
            MessageDigest.isEqual(candidateBytes, expectedBytes)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun computeHash(pin: String, saltBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltBytes)
        var current = digest.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(HASH_ITERATIONS) {
            digest.reset()
            digest.update(saltBytes)
            current = digest.digest(current)
        }
        return Base64.encodeToString(current, Base64.NO_WRAP)
    }
}
