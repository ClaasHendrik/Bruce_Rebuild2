package de.hanseat.core.data

import de.hanseat.core.model.AccountantExportSummary
import de.hanseat.core.model.AccountantInvoiceRow
import de.hanseat.core.model.AccountantLineItemRow
import de.hanseat.core.model.AccountantPaymentRow
import de.hanseat.core.model.AccountantReceivedInvoiceRow
import de.hanseat.core.model.PerRateTotal
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.openAmount
import java.math.BigDecimal
import java.time.LocalDate

/** §2.7: what the app layer needs to put under `PDF/` for one included invoice. */
data class AccountantPdfTarget(
    val invoiceId: Long,
    val displayNumber: String,
    val isRetroactiveImport: Boolean,
    val retroactiveAttachmentPath: String?,
)

data class AccountantExportData(
    val invoiceRows: List<AccountantInvoiceRow>,
    val lineItemRows: List<AccountantLineItemRow>,
    val paymentRows: List<AccountantPaymentRow>,
    val receivedInvoiceRows: List<AccountantReceivedInvoiceRow>,
    val summary: AccountantExportSummary,
    val pdfTargets: List<AccountantPdfTarget>,
)

/**
 * §2.7: gathers everything the accountant export ZIP needs from the database for one period.
 * Actually rendering a PDF or copying an attachment/received-invoice file needs a `Context`, so
 * that stays at the app layer (`AccountantExportManager`) — this only produces [AccountantPdfTarget]
 * descriptions of what it needs rendered/copied, same split as every other file-handling feature here.
 */
class AccountantExportRepository(
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val paymentDao: PaymentDao,
    private val customerDao: CustomerDao,
    private val businessProfileDao: BusinessProfileDao,
    private val receivedInvoiceRepository: ReceivedInvoiceRepository,
) {
    suspend fun gather(from: LocalDate, to: LocalDate): AccountantExportData {
        val invoices = invoiceDao.forAccountantExport(from, to)

        val invoiceRows = mutableListOf<AccountantInvoiceRow>()
        val lineItemRows = mutableListOf<AccountantLineItemRow>()
        val pdfTargets = mutableListOf<AccountantPdfTarget>()
        val ratesTotal = mutableMapOf<de.hanseat.core.model.TaxRate, PerRateTotal>()
        var grossTotalSum = BigDecimal.ZERO

        for (entity in invoices) {
            val displayNumber = entity.number ?: entity.retroactiveOriginalNumber ?: "?"
            val liveCustomer = entity.customerId?.let { customerDao.getById(it) }
            val customerName = entity.frozenCustomer?.name ?: liveCustomer?.name ?: "Kein Kunde"
            val customerAddress = entity.frozenCustomer?.let { "${it.street} ${it.houseNumber}, ${it.postalCode} ${it.city}" }
                ?: liveCustomer?.let { "${it.street} ${it.houseNumber}, ${it.postalCode} ${it.city}" } ?: ""
            val customerTaxStatus = entity.frozenCustomer?.taxStatus ?: liveCustomer?.taxStatus

            val lines = lineItemDao.getForInvoice(entity.id).map { it.toDomain() }
            val totals = if (entity.isRetroactiveImport) {
                val gross = entity.retroactiveGrossTotal ?: BigDecimal.ZERO
                de.hanseat.core.model.InvoiceTotals(perRate = emptyList(), totalNet = gross, totalTax = BigDecimal.ZERO, gross = gross)
            } else {
                computeInvoiceTotals(lines, entity.discountPercent)
            }

            val payments = paymentDao.getForInvoice(entity.id)
            val paidToDate = payments.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }
            val lastPaymentDate = payments.maxByOrNull { it.date }?.date

            invoiceRows += AccountantInvoiceRow(
                number = displayNumber, invoiceDate = entity.invoiceDate, dateOfSupply = entity.dateOfSupply,
                status = entity.status, customerName = customerName, customerAddress = customerAddress,
                customerTaxStatus = customerTaxStatus, paymentTermsMode = entity.paymentTermsMode,
                perRate = totals.perRate, gross = totals.gross, paidToDate = paidToDate,
                openAmount = openAmount(totals.gross, paidToDate), lastPaymentDate = lastPaymentDate,
            )

            lines.forEachIndexed { index, line ->
                lineItemRows += AccountantLineItemRow(
                    invoiceNumber = displayNumber, position = index + 1, description = line.description,
                    quantity = line.quantity, unitLabel = line.unitLabel, netUnitPrice = line.netUnitPrice,
                    taxRate = line.taxRate, lineNet = de.hanseat.core.common.MoneyRounding.lineNet(line.quantity, line.netUnitPrice),
                )
            }

            // forAccountantExport() already excludes drafts, so every row here counts toward the summary.
            totals.perRate.forEach { pr ->
                val existing = ratesTotal[pr.taxRate]
                ratesTotal[pr.taxRate] = PerRateTotal(
                    pr.taxRate,
                    (existing?.netAfterDiscount ?: BigDecimal.ZERO).add(pr.netAfterDiscount),
                    (existing?.tax ?: BigDecimal.ZERO).add(pr.tax),
                )
            }
            grossTotalSum = grossTotalSum.add(totals.gross)

            pdfTargets += AccountantPdfTarget(entity.id, displayNumber, entity.isRetroactiveImport, entity.retroactiveAttachmentPath)
        }

        val paymentsInRange = paymentDao.inRange(from, to)
        val paymentRows = paymentsInRange.map { p ->
            val invoiceNumber = invoiceDao.getById(p.invoiceId)?.let { it.number ?: it.retroactiveOriginalNumber }
            AccountantPaymentRow(p.date, invoiceNumber, p.amount, p.note)
        }
        val paymentsTotalSum = paymentsInRange.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }

        val receivedInvoiceRows = receivedInvoiceRepository.inRange(from, to).map { ri ->
            AccountantReceivedInvoiceRow(
                ri.issueDate, ri.sellerName, ri.number, ri.isCreditNote, ri.total, ri.currency,
                ri.dueDate, ri.isPaid, ri.syntax.name, ri.sourceFileName,
            )
        }

        val business = businessProfileDao.get()
        val summary = AccountantExportSummary(
            businessName = business?.companyName.orEmpty(), taxNumber = business?.taxNumber, vatId = business?.vatId,
            periodFrom = from, periodTo = to, perRate = ratesTotal.values.sortedBy { it.taxRate.percent },
            grossTotal = grossTotalSum, paymentsTotal = paymentsTotalSum,
        )

        return AccountantExportData(invoiceRows, lineItemRows, paymentRows, receivedInvoiceRows, summary, pdfTargets)
    }
}
