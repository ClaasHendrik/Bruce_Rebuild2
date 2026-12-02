package de.hanseat.core.data

import de.hanseat.core.model.KleinunternehmerLimits
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.isPracticeDataCustomerName
import java.math.BigDecimal
import java.time.LocalDate

data class KleinunternehmerStatusReport(
    val priorYear: Int,
    val priorYearNetTurnover: BigDecimal,
    val isPriorYearEligible: Boolean,
    val currentYear: Int,
    val currentYearNetTurnover: BigDecimal,
    val remainingUntilCurrentYearCap: BigDecimal,
    val hasCrossedCurrentYearCap: Boolean,
)

/**
 * §2.16: tracks net turnover against §19 UStG's two thresholds — never counts a practice-data
 * customer's invoices (§2.3.7), and for a retroactive entry (§2.3.6, which has no line items of
 * its own) uses [de.hanseat.core.model.Invoice.retroactiveGrossTotal] directly as its net figure,
 * since a Kleinunternehmer's own invoices never carry VAT in the first place — gross and net
 * coincide for exactly the invoices this counter exists to watch.
 */
class KleinunternehmerStatusRepository(
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val customerDao: CustomerDao,
) {
    suspend fun report(today: LocalDate = LocalDate.now()): KleinunternehmerStatusReport {
        val priorYear = today.year - 1
        val priorYearTurnover = netTurnoverForYear(priorYear)
        val currentYearTotals = netTotalsForYearInIssuanceOrder(today.year)
        val currentYearTurnover = currentYearTotals.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }
        val currentYearStatus = KleinunternehmerLimits.currentYearStatus(currentYearTurnover)

        return KleinunternehmerStatusReport(
            priorYear = priorYear,
            priorYearNetTurnover = priorYearTurnover,
            isPriorYearEligible = KleinunternehmerLimits.isPriorYearEligible(priorYearTurnover),
            currentYear = today.year,
            currentYearNetTurnover = currentYearTurnover,
            remainingUntilCurrentYearCap = currentYearStatus.remainingUntilCap,
            hasCrossedCurrentYearCap = currentYearStatus.hasCrossedCap,
        )
    }

    private suspend fun netTurnoverForYear(year: Int): BigDecimal =
        netTotalsForYearInIssuanceOrder(year).fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }

    private suspend fun netTotalsForYearInIssuanceOrder(year: Int): List<BigDecimal> {
        val invoices = invoiceDao.finalizedInRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
        val realInvoices = invoices.filter { invoice ->
            val customer = invoice.customerId?.let { customerDao.getById(it) }
            customer == null || !isPracticeDataCustomerName(customer.name)
        }
        return realInvoices.map { invoice ->
            if (invoice.isRetroactiveImport) {
                invoice.retroactiveGrossTotal ?: BigDecimal.ZERO
            } else {
                val lines = lineItemDao.getForInvoice(invoice.id).map { it.toDomain() }
                computeInvoiceTotals(lines, invoice.discountPercent).totalNet
            }
        }
    }
}
