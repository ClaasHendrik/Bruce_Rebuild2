package de.hanseat.core.model

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/**
 * §2.5: the on-disk framing for an encrypted backup (`.rabk`) — magic bytes, a format version,
 * then [BackupCrypto.EncryptedPayload]'s fields length-prefixed. Separate from [BackupCrypto]
 * itself so the crypto and the byte layout can each be tested on their own.
 */
object BackupContainer {
    private val MAGIC = "HANSRABK".toByteArray(Charsets.US_ASCII)
    const val CURRENT_CONTAINER_VERSION = 1

    class UnrecognizedContainerException : RuntimeException("not a recognized Hanseat backup container")

    class NewerContainerVersionException(val foundVersion: Int) :
        RuntimeException("this backup was made by a newer app version (container v$foundVersion) — update the app first")

    fun write(payload: BackupCrypto.EncryptedPayload): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { data ->
            data.write(MAGIC)
            data.writeInt(CURRENT_CONTAINER_VERSION)
            data.writeInt(payload.iterations)
            data.writeInt(payload.salt.size)
            data.write(payload.salt)
            data.writeInt(payload.iv.size)
            data.write(payload.iv)
            data.writeInt(payload.ciphertext.size)
            data.write(payload.ciphertext)
        }
        return out.toByteArray()
    }

    fun read(bytes: ByteArray): BackupCrypto.EncryptedPayload {
        val data = DataInputStream(ByteArrayInputStream(bytes))
        val magic = ByteArray(MAGIC.size)
        try {
            data.readFully(magic)
        } catch (e: Exception) {
            throw UnrecognizedContainerException()
        }
        if (!magic.contentEquals(MAGIC)) throw UnrecognizedContainerException()

        val version = data.readInt()
        if (version > CURRENT_CONTAINER_VERSION) throw NewerContainerVersionException(version)

        val iterations = data.readInt()
        val salt = ByteArray(data.readInt()).also { data.readFully(it) }
        val iv = ByteArray(data.readInt()).also { data.readFully(it) }
        val ciphertext = ByteArray(data.readInt()).also { data.readFully(it) }
        return BackupCrypto.EncryptedPayload(salt, iv, iterations, ciphertext)
    }
}
