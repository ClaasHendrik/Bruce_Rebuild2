package de.hanseat.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupContainerTest {

    @Test
    fun `writing then reading a container round-trips every field`() {
        val payload = BackupCrypto.EncryptedPayload(
            salt = byteArrayOf(1, 2, 3), iv = byteArrayOf(4, 5, 6), iterations = 600_000,
            ciphertext = byteArrayOf(7, 8, 9, 10),
        )
        val bytes = BackupContainer.write(payload)
        val read = BackupContainer.read(bytes)

        assertArrayEquals(payload.salt, read.salt)
        assertArrayEquals(payload.iv, read.iv)
        assertEquals(payload.iterations, read.iterations)
        assertArrayEquals(payload.ciphertext, read.ciphertext)
    }

    @Test
    fun `a file without the magic header is refused as unrecognized`() {
        assertThrows(BackupContainer.UnrecognizedContainerException::class.java) {
            BackupContainer.read("just some random text".toByteArray())
        }
    }

    @Test
    fun `an empty file is refused as unrecognized, not a crash`() {
        assertThrows(BackupContainer.UnrecognizedContainerException::class.java) {
            BackupContainer.read(ByteArray(0))
        }
    }

    @Test
    fun `a container from a newer app version is refused with its version number`() {
        val payload = BackupCrypto.EncryptedPayload(ByteArray(16), ByteArray(12), 600_000, ByteArray(16))
        val bytes = BackupContainer.write(payload)
        // Simulate a future format by bumping the version field right after the magic bytes.
        val tampered = bytes.copyOf()
        val versionOffset = "HANSRABK".length
        tampered[versionOffset + 3] = (BackupContainer.CURRENT_CONTAINER_VERSION + 1).toByte()

        val exception = assertThrows(BackupContainer.NewerContainerVersionException::class.java) {
            BackupContainer.read(tampered)
        }
        assertEquals(BackupContainer.CURRENT_CONTAINER_VERSION + 1, exception.foundVersion)
    }
}
