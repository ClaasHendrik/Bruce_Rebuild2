package de.hanseat.core.model

import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KleinbetragsrechnungTest {

    @Test
    fun `exactly 250 euros is still within the limit`() {
        assertTrue(Kleinbetragsrechnung.isWithinLimit(BigDecimal("250")))
        assertTrue(Kleinbetragsrechnung.isWithinLimit(BigDecimal("250.00")))
    }

    @Test
    fun `one cent over 250 euros is not within the limit`() {
        assertFalse(Kleinbetragsrechnung.isWithinLimit(BigDecimal("250.01")))
    }
}
