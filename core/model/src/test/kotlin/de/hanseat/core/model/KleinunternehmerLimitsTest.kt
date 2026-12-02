package de.hanseat.core.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KleinunternehmerLimitsTest {

    @Test
    fun `prior year turnover exactly at 25000 is still eligible`() {
        assertTrue(KleinunternehmerLimits.isPriorYearEligible(BigDecimal("25000")))
    }

    @Test
    fun `prior year turnover one cent over 25000 is not eligible`() {
        assertFalse(KleinunternehmerLimits.isPriorYearEligible(BigDecimal("25000.01")))
    }

    @Test
    fun `current year status reports remaining headroom below the cap`() {
        val status = KleinunternehmerLimits.currentYearStatus(BigDecimal("60000"))
        assertEquals(BigDecimal("40000"), status.remainingUntilCap)
        assertFalse(status.hasCrossedCap)
    }

    @Test
    fun `current year status at exactly 100000 has not crossed the cap`() {
        val status = KleinunternehmerLimits.currentYearStatus(BigDecimal("100000"))
        assertFalse(status.hasCrossedCap)
        assertEquals(BigDecimal.ZERO, status.remainingUntilCap)
    }

    @Test
    fun `current year status past 100000 has crossed the cap with no negative remaining`() {
        val status = KleinunternehmerLimits.currentYearStatus(BigDecimal("100500"))
        assertTrue(status.hasCrossedCap)
        assertEquals(BigDecimal.ZERO, status.remainingUntilCap)
    }

    @Test
    fun `no invoice crosses the cap when the running total never exceeds it`() {
        val totals = listOf(BigDecimal("30000"), BigDecimal("30000"), BigDecimal("30000"))
        assertNull(KleinunternehmerLimits.indexOfInvoiceCrossingCap(totals))
    }

    @Test
    fun `the specific invoice that first pushes the running total past 100000 is identified`() {
        val totals = listOf(BigDecimal("40000"), BigDecimal("40000"), BigDecimal("25000"))
        // cumulative after each: 40000, 80000, 105000 -> the third invoice (index 2) crosses it
        assertEquals(2, KleinunternehmerLimits.indexOfInvoiceCrossingCap(totals))
    }

    @Test
    fun `everything before the crossing invoice stays under the cap`() {
        val totals = listOf(BigDecimal("99999"), BigDecimal("2"))
        assertEquals(1, KleinunternehmerLimits.indexOfInvoiceCrossingCap(totals))
    }
}
