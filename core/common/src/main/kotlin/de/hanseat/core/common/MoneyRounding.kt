package de.hanseat.core.common

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * §4.12: exact decimal arithmetic only, never a binary float. Each line's net amount is
 * rounded to 2 decimals (half-up) as its own step — callers must sum/discount/tax those already-
 * rounded line nets per tax rate afterward, never do one single global rounding at the end.
 */
object MoneyRounding {
    private val HUNDRED = BigDecimal(100)

    fun roundToCents(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    /** A line's net amount: quantity × the (already 4-decimal, see below) net unit price, rounded to cents. */
    fun lineNet(quantity: BigDecimal, netUnitPrice: BigDecimal): BigDecimal =
        roundToCents(quantity.multiply(netUnitPrice))

    /**
     * §2.2 / §2.3.2: behind a gross entry, the net unit price is stored with 4 decimals — not 2 —
     * so that e.g. 3 × 10,00€ gross at 19% recovers exactly 30,00€ gross once [lineNet] rounds
     * the line total, rather than drifting by a cent from rounding the unit price too early.
     */
    fun netUnitPriceFromGross(grossUnitPrice: BigDecimal, taxRatePercent: BigDecimal): BigDecimal =
        grossUnitPrice.divide(BigDecimal.ONE.add(taxRatePercent.divide(HUNDRED)), 4, RoundingMode.HALF_UP)

    fun grossUnitPriceFromNet(netUnitPrice: BigDecimal, taxRatePercent: BigDecimal): BigDecimal =
        roundToCents(netUnitPrice.multiply(BigDecimal.ONE.add(taxRatePercent.divide(HUNDRED))))

    /** Applies a whole-invoice percentage discount to an already-rounded per-rate net subtotal. */
    fun applyDiscount(amount: BigDecimal, discountPercent: BigDecimal): BigDecimal =
        roundToCents(amount.multiply(BigDecimal.ONE.subtract(discountPercent.divide(HUNDRED))))

    fun taxOn(discountedNet: BigDecimal, taxRatePercent: BigDecimal): BigDecimal =
        roundToCents(discountedNet.multiply(taxRatePercent.divide(HUNDRED)))
}
