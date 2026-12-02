package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentStatusDerivationTest {
    private val gross = BigDecimal("100.00")
    private val dueDate = LocalDate.of(2027, 2, 1)

    @Test
    fun `no payment and not yet due is open`() {
        val status = derivePaymentStatus(gross, BigDecimal.ZERO, dueDate, LocalDate.of(2027, 1, 20))
        assertEquals(PaymentStatus.OPEN, status)
    }

    @Test
    fun `no payment and past due is overdue`() {
        val status = derivePaymentStatus(gross, BigDecimal.ZERO, dueDate, LocalDate.of(2027, 2, 2))
        assertEquals(PaymentStatus.OVERDUE, status)
    }

    @Test
    fun `partial payment before due date is partially paid`() {
        val status = derivePaymentStatus(gross, BigDecimal("40.00"), dueDate, LocalDate.of(2027, 1, 20))
        assertEquals(PaymentStatus.PARTIALLY_PAID, status)
    }

    @Test
    fun `partial payment past due date is overdue, not partially paid`() {
        val status = derivePaymentStatus(gross, BigDecimal("40.00"), dueDate, LocalDate.of(2027, 2, 5))
        assertEquals(PaymentStatus.OVERDUE, status)
    }

    @Test
    fun `full payment is fully paid even past the due date`() {
        val status = derivePaymentStatus(gross, BigDecimal("100.00"), dueDate, LocalDate.of(2027, 3, 1))
        assertEquals(PaymentStatus.FULLY_PAID, status)
    }

    @Test
    fun `overpayment still counts as fully paid`() {
        val status = derivePaymentStatus(gross, BigDecimal("120.00"), dueDate, LocalDate.of(2027, 1, 10))
        assertEquals(PaymentStatus.FULLY_PAID, status)
    }

    @Test
    fun `due date for immediate payment terms is the invoice date itself`() {
        val invoice = Invoice(
            customerId = 1,
            invoiceDate = LocalDate.of(2027, 1, 10),
            paymentTermsMode = PaymentTermsMode.IMMEDIATE,
            dueInDays = null,
        )
        assertEquals(LocalDate.of(2027, 1, 10), invoiceDueDate(invoice))
    }

    @Test
    fun `due date for due-in-days terms adds the configured number of days`() {
        val invoice = Invoice(
            customerId = 1,
            invoiceDate = LocalDate.of(2027, 1, 10),
            paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
            dueInDays = 14,
        )
        assertEquals(LocalDate.of(2027, 1, 24), invoiceDueDate(invoice))
    }

    @Test
    fun `open amount never goes negative on an overpayment`() {
        assertEquals(BigDecimal.ZERO, openAmount(gross, BigDecimal("150.00")))
    }
}
