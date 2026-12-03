package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NumberSeriesWatermarkTest {

    @Test
    fun `with no watermark, the existing number wins`() {
        assertEquals(5, effectiveBaseNumber(highestExistingNumber = 5, watermark = null))
    }

    @Test
    fun `a watermark higher than the existing number wins, preventing a backward jump`() {
        assertEquals(20, effectiveBaseNumber(highestExistingNumber = 3, watermark = 20))
    }

    @Test
    fun `an existing number higher than the watermark wins`() {
        assertEquals(30, effectiveBaseNumber(highestExistingNumber = 30, watermark = 10))
    }

    @Test
    fun `equal values are fine either way`() {
        assertEquals(7, effectiveBaseNumber(highestExistingNumber = 7, watermark = 7))
    }
}
