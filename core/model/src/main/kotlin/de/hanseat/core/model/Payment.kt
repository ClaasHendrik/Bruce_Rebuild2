package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/** §2.3.4 / §3: belongs to exactly one [Invoice]. Never edited after entry, only added or removed. */
data class Payment(
    val id: Long = 0,
    val invoiceId: Long,
    val amount: BigDecimal,
    val date: LocalDate,
    val note: String? = null,
)
