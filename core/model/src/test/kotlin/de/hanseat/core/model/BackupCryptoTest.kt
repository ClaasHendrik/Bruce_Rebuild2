package de.hanseat.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun `encrypting then decrypting with the right password returns the original bytes`() {
        val plaintext = "hello backup".toByteArray()
        val payload = BackupCrypto.encrypt(plaintext, "correct-password", iterations = 1000)

        val decrypted = BackupCrypto.decrypt(payload, "correct-password")
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun `decrypting with the wrong password fails rather than returning garbage`() {
        val payload = BackupCrypto.encrypt("secret data".toByteArray(), "correct-password", iterations = 1000)

        assertThrows(BackupCrypto.DecryptionFailedException::class.java) {
            BackupCrypto.decrypt(payload, "wrong-password")
        }
    }

    @Test
    fun `a tampered ciphertext fails to decrypt instead of silently corrupting`() {
        val payload = BackupCrypto.encrypt("secret data".toByteArray(), "correct-password", iterations = 1000)
        val tampered = payload.copy(ciphertext = payload.ciphertext.also { it[0] = it[0].inc() })

        assertThrows(BackupCrypto.DecryptionFailedException::class.java) {
            BackupCrypto.decrypt(tampered, "correct-password")
        }
    }

    @Test
    fun `a password shorter than the minimum is refused`() {
        assertThrows(BackupCrypto.InvalidPasswordLengthException::class.java) {
            BackupCrypto.encrypt("x".toByteArray(), "short", iterations = 1000)
        }
    }

    @Test
    fun `a password at exactly the minimum length is accepted`() {
        val password = "a".repeat(BackupCrypto.MIN_PASSWORD_LENGTH)
        assertTrue(BackupCrypto.isPasswordLongEnough(password))
        BackupCrypto.encrypt("x".toByteArray(), password, iterations = 1000)
    }

    @Test
    fun `an implausibly high iteration count is refused before any key derivation`() {
        val payload = BackupCrypto.EncryptedPayload(
            salt = ByteArray(16), iv = ByteArray(12), iterations = BackupCrypto.MAX_PLAUSIBLE_ITERATIONS + 1,
            ciphertext = ByteArray(16),
        )
        assertThrows(BackupCrypto.ImplausibleIterationCountException::class.java) {
            BackupCrypto.decrypt(payload, "whatever-password")
        }
    }

    @Test
    fun `two encryptions of the same plaintext use different salts and ivs`() {
        val a = BackupCrypto.encrypt("same plaintext".toByteArray(), "correct-password", iterations = 1000)
        val b = BackupCrypto.encrypt("same plaintext".toByteArray(), "correct-password", iterations = 1000)
        assertNotEquals(a.salt.toList(), b.salt.toList())
        assertNotEquals(a.iv.toList(), b.iv.toList())
    }
}
