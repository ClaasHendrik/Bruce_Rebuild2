package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerHistoryTest {

    private fun line(net: BigDecimal, rate: TaxRate = TaxRate.STANDARD_19) = InvoiceLineItem(
        invoiceId = 1, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
        unitLabel = "pauschal", netUnitPrice = net, taxRate = rate,
    )

    private fun finalizedInvoice(id: Long, date: LocalDate, dueInDays: Int = 14) = Invoice(
        id = id, customerId = 1, status = InvoiceStatus.FINALIZED, number = "2027-00$id",
        invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = dueInDays,
    )

    @Test
    fun `a fully paid invoice contributes nothing to open or overdue totals`() {
        val entry = CustomerInvoiceWithPayments(
            invoice = finalizedInvoice(1, LocalDate.of(2027, 1, 1)),
            lineItems = listOf(line(BigDecimal("100.00"))),
            payments = listOf(Payment(invoiceId = 1, amount = BigDecimal("119.00"), date = LocalDate.of(2027, 1, 5))),
        )
        val history = customerHistory(listOf(entry), today = LocalDate.of(2027, 6, 1))

        assertEquals(BigDecimal.ZERO.setScale(2), history.totals.totalOpen.setScale(2))
        assertEquals(BigDecimal.ZERO.setScale(2), history.totals.totalOverdue.setScale(2))
        assertFalse(history.invoiceRows.single().isOverdue)
    }

    @Test
    fun `an overdue invoice counts toward both open and overdue totals`() {
        val entry = CustomerInvoiceWithPayments(
            invoice = finalizedInvoice(1, LocalDate.of(2027, 1, 1), dueInDays = 7),
            lineItems = listOf(line(BigDecimal("100.00"))),
            payments = emptyList(),
        )
        val history = customerHistory(listOf(entry), today = LocalDate.of(2027, 6, 1))

        assertEquals(BigDecimal("119.00"), history.totals.totalOpen)
        assertEquals(BigDecimal("119.00"), history.totals.totalOverdue)
        assertTrue(history.invoiceRows.single().isOverdue)
    }

    @Test
    fun `an invoice not yet due is open but not overdue`() {
        val entry = CustomerInvoiceWithPayments(
            invoice = finalizedInvoice(1, LocalDate.of(2027, 5, 25), dueInDays = 14),
            lineItems = listOf(line(BigDecimal("100.00"))),
            payments = emptyList(),
        )
        val history = customerHistory(listOf(entry), today = LocalDate.of(2027, 6, 1))

        assertEquals(BigDecimal("119.00"), history.totals.totalOpen)
        assertEquals(BigDecimal.ZERO.setScale(2), history.totals.totalOverdue.setScale(2))
        assertFalse(history.invoiceRows.single().isOverdue)
    }

    @Test
    fun `a draft is listed but never counts toward open or overdue totals`() {
        val draft = Invoice(id = 1, customerId = 1, status = InvoiceStatus.DRAFT, invoiceDate = LocalDate.of(2027, 1, 1))
        val entry = CustomerInvoiceWithPayments(draft, listOf(line(BigDecimal("500.00"))), emptyList())

        val history = customerHistory(listOf(entry), today = LocalDate.of(2027, 6, 1))

        assertEquals(1, history.invoiceRows.size)
        assertEquals(BigDecimal.ZERO.setScale(2), history.totals.totalOpen.setScale(2))
        assertEquals(BigDecimal.ZERO, history.invoiceRows.single().openAmount)
    }

    @Test
    fun `a retroactive entry uses its stored gross total, not line items`() {
        val retroactive = Invoice(
            id = 1, customerId = 1, status = InvoiceStatus.FINALIZED, invoiceDate = LocalDate.of(2027, 1, 1),
            isRetroactiveImport = true, retroactiveOriginalNumber = "ALT-5", retroactiveGrossTotal = BigDecimal("238.00"),
            paymentTermsMode = PaymentTermsMode.IMMEDIATE,
        )
        val entry = CustomerInvoiceWithPayments(retroactive, emptyList(), emptyList())

        val history = customerHistory(listOf(entry), today = LocalDate.of(2027, 6, 1))

        val row = history.invoiceRows.single()
        assertEquals("ALT-5", row.displayNumber)
        assertEquals(BigDecimal("238.00"), row.gross)
        assertEquals(BigDecimal("238.00"), history.totals.totalOpen)
    }

    @Test
    fun `several invoices in different payment states sum correctly, newest first`() {
        val overdue = CustomerInvoiceWithPayments(
            finalizedInvoice(1, LocalDate.of(2027, 1, 1), dueInDays = 7), listOf(line(BigDecimal("100.00"))), emptyList(),
        )
        val partiallyPaid = CustomerInvoiceWithPayments(
            finalizedInvoice(2, LocalDate.of(2027, 3, 1), dueInDays = 7),
            listOf(line(BigDecimal("100.00"))),
            listOf(Payment(invoiceId = 2, amount = BigDecimal("50.00"), date = LocalDate.of(2027, 3, 5))),
        )
        val fullyPaid = CustomerInvoiceWithPayments(
            finalizedInvoice(3, LocalDate.of(2027, 2, 1), dueInDays = 7),
            listOf(line(BigDecimal("50.00"))),
            listOf(Payment(invoiceId = 3, amount = BigDecimal("59.50"), date = LocalDate.of(2027, 2, 5))),
        )

        val history = customerHistory(listOf(overdue, partiallyPaid, fullyPaid), today = LocalDate.of(2027, 6, 1))

        // Overdue (119.00) + partially-paid-and-overdue (69.00) both open and overdue; fully paid contributes nothing.
        assertEquals(BigDecimal("188.00"), history.totals.totalOpen)
        assertEquals(BigDecimal("188.00"), history.totals.totalOverdue)
        assertEquals(listOf(2L, 3L, 1L), history.invoiceRows.map { it.invoiceId })
    }
}
