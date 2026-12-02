package de.hanseat.core.model

import de.hanseat.core.common.MoneyRounding
import java.math.BigDecimal

/** One tax rate's share of an invoice, after the whole-invoice discount and rounding (§4.12). */
data class PerRateTotal(
    val taxRate: TaxRate,
    val netAfterDiscount: BigDecimal,
    val tax: BigDecimal,
)

data class InvoiceTotals(
    val perRate: List<PerRateTotal>,
    val totalNet: BigDecimal,
    val totalTax: BigDecimal,
    val gross: BigDecimal,
)

/**
 * §4.12: sum already-rounded line nets per tax rate, apply the whole-invoice discount to each
 * per-rate subtotal (rounded again), then compute tax on that rounded, discounted subtotal
 * (rounded again). Never one single global rounding at the end.
 */
fun computeInvoiceTotals(lineItems: List<InvoiceLineItem>, discountPercent: BigDecimal): InvoiceTotals {
    val netsByRate = lineItems
        .groupBy { it.taxRate }
        .mapValues { (_, lines) -> lines.fold(BigDecimal.ZERO) { acc, line -> acc.add(MoneyRounding.lineNet(line.quantity, line.netUnitPrice)) } }

    val perRate = netsByRate.map { (rate, sumNet) ->
        val discountedNet = MoneyRounding.applyDiscount(sumNet, discountPercent)
        val tax = MoneyRounding.taxOn(discountedNet, rate.percent)
        PerRateTotal(rate, discountedNet, tax)
    }.sortedBy { it.taxRate.percent }

    val totalNet = perRate.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.netAfterDiscount) }
    val totalTax = perRate.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.tax) }
    return InvoiceTotals(perRate, totalNet, totalTax, totalNet.add(totalTax))
}
