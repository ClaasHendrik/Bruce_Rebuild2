package de.hanseat.core.model

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * §2.5: builds the plain (unencrypted) ZIP that either ships as-is or gets wrapped by
 * [BackupContainer]/[BackupCrypto] for the encrypted case, and extracts one back while guarding
 * against a "zip bomb" — a crafted file that's tiny on disk but claims to decompress to gigabytes.
 * The guard reads in fixed-size chunks and counts *actual* bytes produced rather than trusting
 * [ZipEntry.getSize], since a hostile entry can lie about its own declared size.
 */
object SafeZip {
    private const val READ_CHUNK_BYTES = 64 * 1024

    class ZipBombException(val maxTotalBytes: Long) : RuntimeException("decompressed content exceeds $maxTotalBytes bytes")

    fun createZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun extractEntries(zipBytes: ByteArray, maxTotalBytes: Long): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        var totalBytesSoFar = 0L
        val buffer = ByteArray(READ_CHUNK_BYTES)

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val entryOut = ByteArrayOutputStream()
                while (true) {
                    val read = zip.read(buffer)
                    if (read < 0) break
                    totalBytesSoFar += read
                    if (totalBytesSoFar > maxTotalBytes) throw ZipBombException(maxTotalBytes)
                    entryOut.write(buffer, 0, read)
                }
                result[entry.name] = entryOut.toByteArray()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }
}
