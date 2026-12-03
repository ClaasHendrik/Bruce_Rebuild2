package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/** One invoice's row in a customer's history view. */
data class CustomerHistoryInvoiceRow(
    val invoiceId: Long,
    val displayNumber: String?,
    val invoiceDate: LocalDate,
    val status: InvoiceStatus,
    val gross: BigDecimal,
    val paidToDate: BigDecimal,
    val openAmount: BigDecimal,
    val isOverdue: Boolean,
)

data class CustomerHistoryTotals(
    val totalOpen: BigDecimal,
    val totalOverdue: BigDecimal,
)

data class CustomerHistory(
    val invoiceRows: List<CustomerHistoryInvoiceRow>,
    val totals: CustomerHistoryTotals,
)

/** Everything [customerHistory] needs about one invoice — already-loaded line items and payments, not re-queried. */
data class CustomerInvoiceWithPayments(
    val invoice: Invoice,
    val lineItems: List<InvoiceLineItem>,
    val payments: List<Payment>,
)

/**
 * §2.1: "a per-customer history view: every invoice (and payment) associated with that customer,
 * with running totals of open/overdue amounts for that customer specifically." A draft has no
 * due date yet, so it's listed (for visibility) but never counts toward either total — only a
 * finalized or cancelled invoice can be open or overdue.
 */
fun customerHistory(entries: List<CustomerInvoiceWithPayments>, today: LocalDate = LocalDate.now()): CustomerHistory {
    var totalOpen = BigDecimal.ZERO
    var totalOverdue = BigDecimal.ZERO

    val rows = entries.map { entry ->
        val invoice = entry.invoice
        val gross = if (invoice.isRetroactiveImport) {
            invoice.retroactiveGrossTotal ?: BigDecimal.ZERO
        } else {
            computeInvoiceTotals(entry.lineItems, invoice.discountPercent).gross
        }
        val paidToDate = entry.payments.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }

        val isDraft = invoice.status == InvoiceStatus.DRAFT
        val open = if (isDraft) BigDecimal.ZERO else openAmount(gross, paidToDate)
        val isOverdue = !isDraft && derivePaymentStatus(gross, paidToDate, invoiceDueDate(invoice), today) == PaymentStatus.OVERDUE

        if (!isDraft) {
            totalOpen = totalOpen.add(open)
            if (isOverdue) totalOverdue = totalOverdue.add(open)
        }

        CustomerHistoryInvoiceRow(
            invoiceId = invoice.id,
            displayNumber = invoice.number ?: invoice.retroactiveOriginalNumber,
            invoiceDate = invoice.invoiceDate,
            status = invoice.status,
            gross = gross,
            paidToDate = paidToDate,
            openAmount = open,
            isOverdue = isOverdue,
        )
    }.sortedByDescending { it.invoiceDate }

    return CustomerHistory(rows, CustomerHistoryTotals(totalOpen, totalOverdue))
}
