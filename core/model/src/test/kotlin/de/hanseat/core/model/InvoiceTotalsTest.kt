package de.hanseat.core.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceTotalsTest {

    private fun line(qty: String, price: String, rate: TaxRate) = InvoiceLineItem(
        invoiceId = 1,
        displayOrder = 0,
        description = "Line",
        quantity = BigDecimal(qty),
        unitLabel = "Stück",
        netUnitPrice = BigDecimal(price),
        taxRate = rate,
    )

    @Test
    fun `single line, single rate, no discount`() {
        val totals = computeInvoiceTotals(listOf(line("1", "100.00", TaxRate.STANDARD_19)), BigDecimal.ZERO)
        assertEquals(BigDecimal("100.00"), totals.totalNet)
        assertEquals(BigDecimal("19.00"), totals.totalTax)
        assertEquals(BigDecimal("119.00"), totals.gross)
    }

    @Test
    fun `lines at two rates stay separate until the final sum`() {
        val totals = computeInvoiceTotals(
            listOf(
                line("1", "100.00", TaxRate.STANDARD_19),
                line("1", "100.00", TaxRate.REDUCED_7),
            ),
            BigDecimal.ZERO,
        )
        assertEquals(2, totals.perRate.size)
        val nineteen = totals.perRate.first { it.taxRate == TaxRate.STANDARD_19 }
        val seven = totals.perRate.first { it.taxRate == TaxRate.REDUCED_7 }
        assertEquals(BigDecimal("19.00"), nineteen.tax)
        assertEquals(BigDecimal("7.00"), seven.tax)
        assertEquals(BigDecimal("226.00"), totals.gross)
    }

    @Test
    fun `half-cent lines with a whole-invoice discount match a hand calculation to the cent`() {
        // Appendix A.12 #45: lines at 19% and 7%, a 3% whole-invoice discount, prices that
        // produce half-cent line values before rounding.
        val totals = computeInvoiceTotals(
            listOf(
                line("3", "10.005", TaxRate.STANDARD_19), // 30.015 -> 30.02
                line("1", "50.125", TaxRate.REDUCED_7), // 50.125 -> 50.13
            ),
            BigDecimal("3"),
        )
        val nineteen = totals.perRate.first { it.taxRate == TaxRate.STANDARD_19 }
        val seven = totals.perRate.first { it.taxRate == TaxRate.REDUCED_7 }
        assertEquals(BigDecimal("29.12"), nineteen.netAfterDiscount)
        assertEquals(BigDecimal("5.53"), nineteen.tax)
        assertEquals(BigDecimal("48.63"), seven.netAfterDiscount)
        assertEquals(BigDecimal("3.40"), seven.tax)
        assertEquals(BigDecimal("77.75"), totals.totalNet)
        assertEquals(BigDecimal("8.93"), totals.totalTax)
        assertEquals(BigDecimal("86.68"), totals.gross)
    }

    @Test
    fun `kleinunternehmer and reverse-charge lines both carry zero tax but stay distinct rows`() {
        val totals = computeInvoiceTotals(
            listOf(
                line("1", "100.00", TaxRate.EXEMPT_0),
                line("1", "50.00", TaxRate.REVERSE_CHARGE_0),
            ),
            BigDecimal.ZERO,
        )
        assertEquals(2, totals.perRate.size)
        assertEquals(BigDecimal.ZERO.setScale(2), totals.totalTax)
        assertEquals(BigDecimal("150.00"), totals.gross)
    }
}
