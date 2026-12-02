package de.hanseat.core.common

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyRoundingTest {
    @Test
    fun `gross entry of 3 times 10 euro at 19 percent recovers exactly 30 euro gross`() {
        // Appendix A.12 #47: given gross entry is on and the rate is 19%, 3 x 10,00 EUR gross
        // must produce a line gross of exactly 30,00 EUR, not 29,99 EUR.
        val netUnitPrice = MoneyRounding.netUnitPriceFromGross(BigDecimal("10.00"), BigDecimal("19"))
        assertEquals(BigDecimal("8.4034"), netUnitPrice)

        val lineNet = MoneyRounding.lineNet(BigDecimal("3"), netUnitPrice)
        assertEquals(BigDecimal("25.21"), lineNet)

        val tax = MoneyRounding.taxOn(lineNet, BigDecimal("19"))
        val gross = lineNet.add(tax)
        assertEquals(BigDecimal("30.00"), gross)
    }

    @Test
    fun `net to gross round trip at 7 percent`() {
        val gross = MoneyRounding.grossUnitPriceFromNet(BigDecimal("100.00"), BigDecimal("7"))
        assertEquals(BigDecimal("107.00"), gross)
    }

    @Test
    fun `discount is applied and rounded to cents`() {
        val discounted = MoneyRounding.applyDiscount(BigDecimal("25.21"), BigDecimal("3"))
        // 25.21 * 0.97 = 24.4537 -> rounds to 24.45
        assertEquals(BigDecimal("24.45"), discounted)
    }

    @Test
    fun `rounding is half-up not banker's rounding`() {
        assertEquals(BigDecimal("0.06"), MoneyRounding.roundToCents(BigDecimal("0.055")))
    }
}
