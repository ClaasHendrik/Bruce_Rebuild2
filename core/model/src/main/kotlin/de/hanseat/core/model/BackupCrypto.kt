package de.hanseat.core.model

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * §2.5: AES-256-GCM with a PBKDF2-stretched password, pure `javax.crypto`/`java.security` (no
 * Android dependency, so it's unit-testable here without Robolectric). [DEFAULT_ITERATIONS] is a
 * named constant to recheck against current guidance at build time, exactly as the spec asks —
 * 600,000 PBKDF2-HMAC-SHA256 iterations matched OWASP's own published guidance as of 2026.
 */
object BackupCrypto {
    const val MIN_PASSWORD_LENGTH = 10
    const val DEFAULT_ITERATIONS = 600_000

    /** A restore-time denial-of-service guard: no legitimate backup needs more than this. */
    const val MAX_PLAUSIBLE_ITERATIONS = 5_000_000

    private const val SALT_LENGTH_BYTES = 16
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val KEY_LENGTH_BITS = 256

    data class EncryptedPayload(val salt: ByteArray, val iv: ByteArray, val iterations: Int, val ciphertext: ByteArray)

    class ImplausibleIterationCountException(val iterations: Int) :
        RuntimeException("iteration count $iterations exceeds the plausible maximum of $MAX_PLAUSIBLE_ITERATIONS")

    class InvalidPasswordLengthException(val minLength: Int) : RuntimeException("password must be at least $minLength characters")

    class DecryptionFailedException(cause: Throwable) : RuntimeException("wrong password or corrupted backup", cause)

    fun isPasswordLongEnough(password: String): Boolean = password.length >= MIN_PASSWORD_LENGTH

    fun encrypt(plaintext: ByteArray, password: String, iterations: Int = DEFAULT_ITERATIONS): EncryptedPayload {
        if (!isPasswordLongEnough(password)) throw InvalidPasswordLengthException(MIN_PASSWORD_LENGTH)
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedPayload(salt, iv, iterations, ciphertext)
    }

    fun decrypt(payload: EncryptedPayload, password: String): ByteArray {
        if (payload.iterations > MAX_PLAUSIBLE_ITERATIONS) throw ImplausibleIterationCountException(payload.iterations)
        val key = deriveKey(password, payload.salt, payload.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        try {
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, payload.iv))
            return cipher.doFinal(payload.ciphertext)
        } catch (e: Exception) {
            throw DecryptionFailedException(e)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
