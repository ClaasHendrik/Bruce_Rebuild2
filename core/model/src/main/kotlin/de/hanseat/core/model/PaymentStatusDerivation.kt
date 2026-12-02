package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * §2.3.2 / §4.11: an invoice's due date, derived from its payment-terms mode. The three
 * non-day modes are always due on the invoice date itself; only DUE_IN_DAYS has a grace period.
 */
fun invoiceDueDate(invoice: Invoice): LocalDate = when (invoice.paymentTermsMode) {
    PaymentTermsMode.DUE_IN_DAYS -> invoice.invoiceDate.plusDays((invoice.dueInDays ?: 0).toLong())
    PaymentTermsMode.IMMEDIATE, PaymentTermsMode.ON_RECEIPT, PaymentTermsMode.CASH_ON_DELIVERY -> invoice.invoiceDate
}

/**
 * §2.3.4: always derived from the sum of logged payments against the gross total — never
 * stored, so it can't drift out of sync. An installment plan is paid down the same way: this
 * doesn't special-case it, it just reflects how much of the total has actually been paid.
 */
fun derivePaymentStatus(grossTotal: BigDecimal, paidSoFar: BigDecimal, dueDate: LocalDate, today: LocalDate): PaymentStatus {
    val openAmount = grossTotal.subtract(paidSoFar)
    return when {
        openAmount.signum() <= 0 -> PaymentStatus.FULLY_PAID
        today.isAfter(dueDate) -> PaymentStatus.OVERDUE
        paidSoFar.signum() > 0 -> PaymentStatus.PARTIALLY_PAID
        else -> PaymentStatus.OPEN
    }
}

fun openAmount(grossTotal: BigDecimal, paidSoFar: BigDecimal): BigDecimal {
    val open = grossTotal.subtract(paidSoFar)
    return if (open.signum() < 0) BigDecimal.ZERO else open
}
