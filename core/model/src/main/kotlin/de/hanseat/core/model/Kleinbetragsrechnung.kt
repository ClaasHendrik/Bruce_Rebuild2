package de.hanseat.core.model

import java.math.BigDecimal

/**
 * T9 / § 33 UStDV: a simplified invoice up to 250€ gross needs no recipient name/address and no
 * net/tax breakdown by line — just the gross amount and the tax rate(s) it includes. This app
 * still numbers and stores one normally; only the finalization checklist's requirements differ
 * (see [de.hanseat.core.data.InvoiceRepository.finalize]).
 */
object Kleinbetragsrechnung {
    val GROSS_LIMIT: BigDecimal = BigDecimal("250")

    fun isWithinLimit(gross: BigDecimal): Boolean = gross <= GROSS_LIMIT
}
