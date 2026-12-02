package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportLogTest {

    @Test
    fun `a single line chains from the genesis value and round-trips through parse`() {
        val line = ExportLog.buildLine("2027-01-01T10:00:00Z", "pdf_export", "Rechnung 2027-001", "abc123", ExportLog.genesisChainValue())

        val entry = ExportLog.parse(line)!!
        assertEquals("2027-01-01T10:00:00Z", entry.timestamp)
        assertEquals("pdf_export", entry.action)
        assertEquals("Rechnung 2027-001", entry.detail)
        assertEquals("abc123", entry.fileHash)
        assertEquals(16, entry.chainValue.length)
    }

    @Test
    fun `a missing file hash is stored and parsed as the dash placeholder`() {
        val line = ExportLog.buildLine("2027-01-01T10:00:00Z", "practice_data_deleted", "3 Kunden", null, ExportLog.genesisChainValue())

        val entry = ExportLog.parse(line)!!
        assertNull(entry.fileHash)
        assertTrue(line.contains(ExportLog.MISSING_FILE_HASH))
    }

    @Test
    fun `the same inputs always produce the same chain value, deterministically`() {
        val lineA = ExportLog.buildLine("t", "a", "d", "h", "prev")
        val lineB = ExportLog.buildLine("t", "a", "d", "h", "prev")
        assertEquals(lineA, lineB)
    }

    @Test
    fun `a different previous chain value changes the chain value`() {
        val chainA = ExportLog.chainValueOf(ExportLog.buildLine("t", "a", "d", "h", "prev1"))
        val chainB = ExportLog.chainValueOf(ExportLog.buildLine("t", "a", "d", "h", "prev2"))
        assertNotEquals(chainA, chainB)
    }

    @Test
    fun `a freshly built chain of several lines verifies as valid`() {
        var previous = ExportLog.genesisChainValue()
        val lines = (1..5).map { i ->
            val line = ExportLog.buildLine("t$i", "action$i", "detail$i", null, previous)
            previous = ExportLog.chainValueOf(line)!!
            line
        }

        val result = ExportLog.verify(lines)
        assertTrue(result is ExportLog.VerificationResult.Valid)
        assertEquals(5, (result as ExportLog.VerificationResult.Valid).entryCount)
    }

    @Test
    fun `an edited line breaks the chain from that line onward`() {
        var previous = ExportLog.genesisChainValue()
        val lines = (1..3).map { i ->
            val line = ExportLog.buildLine("t$i", "action$i", "detail$i", null, previous)
            previous = ExportLog.chainValueOf(line)!!
            line
        }.toMutableList()

        lines[1] = lines[1].replace("detail2", "tampered")

        val result = ExportLog.verify(lines)
        assertTrue(result is ExportLog.VerificationResult.Broken)
        assertEquals(2, (result as ExportLog.VerificationResult.Broken).atLineNumber)
    }

    @Test
    fun `a deleted line is also detected as a break at the point the chain no longer matches`() {
        var previous = ExportLog.genesisChainValue()
        val lines = (1..3).map { i ->
            val line = ExportLog.buildLine("t$i", "action$i", "detail$i", null, previous)
            previous = ExportLog.chainValueOf(line)!!
            line
        }.toMutableList()

        lines.removeAt(1)

        val result = ExportLog.verify(lines)
        assertTrue(result is ExportLog.VerificationResult.Broken)
        assertEquals(2, (result as ExportLog.VerificationResult.Broken).atLineNumber)
    }

    @Test
    fun `an empty log verifies as valid with zero entries`() {
        val result = ExportLog.verify(emptyList())
        assertTrue(result is ExportLog.VerificationResult.Valid)
        assertEquals(0, (result as ExportLog.VerificationResult.Valid).entryCount)
    }

    @Test
    fun `a tab character in the detail text is sanitized so it cannot corrupt the line format`() {
        val line = ExportLog.buildLine("t", "action", "detail\twith\ttabs", null, ExportLog.genesisChainValue())
        val entry = ExportLog.parse(line)!!
        assertEquals("detail with tabs", entry.detail)
    }
}
