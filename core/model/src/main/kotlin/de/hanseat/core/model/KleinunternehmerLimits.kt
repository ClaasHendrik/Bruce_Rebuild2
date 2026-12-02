package de.hanseat.core.model

import java.math.BigDecimal

/**
 * §2.16 / §19 UStG (as reformed 1 January 2025): two independent net-turnover checks, both
 * measured in whole euros of net revenue — a Kleinunternehmer charges no VAT at all, so for
 * their own invoices gross and net happen to coincide, but this still always compares the true
 * net figure, which stays correct even for an invoice issued before the business noticed it had
 * crossed the cap. The 2025 reform dropped proration for a partial first year and dropped the
 * old "forecast" mechanic for the current year: exceeding 100,000€ now ends Kleinunternehmer
 * status immediately, at the specific invoice that pushes cumulative turnover past it — not
 * retroactively, and not just from the following year.
 */
object KleinunternehmerLimits {
    val PRIOR_YEAR_LIMIT: BigDecimal = BigDecimal("25000")
    val CURRENT_YEAR_LIMIT: BigDecimal = BigDecimal("100000")

    /** "nicht überschritten" — exactly at the limit is still fine. */
    fun isPriorYearEligible(priorYearNetTurnover: BigDecimal): Boolean = priorYearNetTurnover <= PRIOR_YEAR_LIMIT

    data class CurrentYearStatus(
        val cumulativeNetTurnover: BigDecimal,
        val remainingUntilCap: BigDecimal,
        val hasCrossedCap: Boolean,
    )

    fun currentYearStatus(cumulativeNetTurnoverSoFar: BigDecimal): CurrentYearStatus {
        val remaining = (CURRENT_YEAR_LIMIT - cumulativeNetTurnoverSoFar).coerceAtLeast(BigDecimal.ZERO)
        return CurrentYearStatus(
            cumulativeNetTurnover = cumulativeNetTurnoverSoFar,
            remainingUntilCap = remaining,
            hasCrossedCap = cumulativeNetTurnoverSoFar > CURRENT_YEAR_LIMIT,
        )
    }

    /**
     * Given invoices in issuance order, returns the 0-based index of the first one whose
     * cumulative running total pushes net turnover past [CURRENT_YEAR_LIMIT], or null if none
     * does — the "specific transaction" the 2025 reform anchors the cutover to.
     */
    fun indexOfInvoiceCrossingCap(netTotalsInIssuanceOrder: List<BigDecimal>): Int? {
        var cumulative = BigDecimal.ZERO
        netTotalsInIssuanceOrder.forEachIndexed { index, net ->
            cumulative = cumulative.add(net)
            if (cumulative > CURRENT_YEAR_LIMIT) return index
        }
        return null
    }
}
