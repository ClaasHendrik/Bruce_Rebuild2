package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * §2.12 / §3: belongs to one [Invoice]. [openAmountAsPrinted] and [fee] are frozen at creation —
 * a later partial payment must never retroactively change what an already-printed letter shows
 * (Appendix A.15 #69). Deleted together with its invoice (which only happens to drafts or
 * practice data).
 */
data class Reminder(
    val id: Long = 0,
    val invoiceId: Long,
    val stage: ReminderStage,
    val createdAt: LocalDate = LocalDate.now(),
    val newDeadline: LocalDate,
    val fee: BigDecimal = BigDecimal.ZERO,
    val openAmountAsPrinted: BigDecimal,
)
