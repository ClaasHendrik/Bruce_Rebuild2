package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesNumberingTest {

    @Test
    fun `first invoice of the year on the main device`() {
        val next = SeriesNumbering.nextNumber(null, 2027, 'A', emptyList())
        assertEquals("2027-001", next)
    }

    @Test
    fun `next number derives from the actual maximum, not a blind increment`() {
        val existing = listOf("2027-001", "2027-002", "2027-014")
        assertEquals("2027-015", SeriesNumbering.nextNumber(null, 2027, 'A', existing))
    }

    @Test
    fun `a second device's lettered series never collides with the main series`() {
        val existing = listOf("2027-001", "2027-002", "2027-003")
        // Device B has issued nothing yet, but must not be confused by device A's numbers.
        assertEquals("2027-B-001", SeriesNumbering.nextNumber(null, 2027, 'B', existing))
    }

    @Test
    fun `each device's series advances independently even when both lists are visible`() {
        val allNumbers = listOf("2027-001", "2027-002", "2027-B-001")
        assertEquals("2027-003", SeriesNumbering.nextNumber(null, 2027, 'A', allNumbers))
        assertEquals("2027-B-002", SeriesNumbering.nextNumber(null, 2027, 'B', allNumbers))
    }

    @Test
    fun `the sequence restarts at 1 for a new calendar year`() {
        val lastYear = listOf("2026-001", "2026-002", "2026-347")
        assertEquals("2027-001", SeriesNumbering.nextNumber(null, 2027, 'A', lastYear))
    }

    @Test
    fun `offer numbers use the AN tag but the same per-device logic`() {
        val existing = listOf("AN-2027-001", "AN-2027-002")
        assertEquals("AN-2027-003", SeriesNumbering.nextNumber("AN", 2027, 'A', existing))
    }

    @Test
    fun `a deleted draft never shows up as a gap because it never had a number`() {
        // Simulated by simply not including it in candidateNumbers at all.
        val existing = listOf("2027-001", "2027-002")
        assertEquals("2027-003", SeriesNumbering.nextNumber(null, 2027, 'A', existing))
    }
}
