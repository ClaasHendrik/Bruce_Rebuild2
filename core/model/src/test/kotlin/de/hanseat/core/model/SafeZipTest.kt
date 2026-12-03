package de.hanseat.core.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SafeZipTest {

    @Test
    fun `entries round-trip through create and extract`() {
        val entries = mapOf(
            "manifest.json" to "{\"a\":1}".toByteArray(),
            "database.db" to byteArrayOf(1, 2, 3, 4, 5),
        )
        val zipBytes = SafeZip.createZip(entries)

        val extracted = SafeZip.extractEntries(zipBytes, maxTotalBytes = 1_000_000)
        assertEquals(2, extracted.size)
        assertArrayEquals(entries["manifest.json"], extracted["manifest.json"])
        assertArrayEquals(entries["database.db"], extracted["database.db"])
    }

    @Test
    fun `content within the size cap extracts normally`() {
        val entries = mapOf("file.bin" to ByteArray(1000))
        val zipBytes = SafeZip.createZip(entries)

        val extracted = SafeZip.extractEntries(zipBytes, maxTotalBytes = 1000)
        assertEquals(1000, extracted["file.bin"]!!.size)
    }

    @Test
    fun `content exceeding the size cap is refused as a zip bomb`() {
        val entries = mapOf("file.bin" to ByteArray(10_000))
        val zipBytes = SafeZip.createZip(entries)

        assertThrows(SafeZip.ZipBombException::class.java) {
            SafeZip.extractEntries(zipBytes, maxTotalBytes = 100)
        }
    }

    @Test
    fun `the cap is enforced across multiple entries combined, not per entry`() {
        val entries = mapOf(
            "a.bin" to ByteArray(600),
            "b.bin" to ByteArray(600),
        )
        val zipBytes = SafeZip.createZip(entries)

        // Each entry alone is under 1000, but together they exceed it.
        assertThrows(SafeZip.ZipBombException::class.java) {
            SafeZip.extractEntries(zipBytes, maxTotalBytes = 1000)
        }
    }

    @Test
    fun `an empty entry set round-trips to an empty map`() {
        val zipBytes = SafeZip.createZip(emptyMap())
        assertEquals(0, SafeZip.extractEntries(zipBytes, maxTotalBytes = 1000).size)
    }
}
