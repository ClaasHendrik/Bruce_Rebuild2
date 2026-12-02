package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * §2.14 / §3: list data for a received e-invoice. The original file (kept unchanged on disk, see
 * [sourceFileName]) is the source of truth for everything else; the detail view re-parses it
 * each time rather than trusting a cached copy here.
 */
data class ReceivedInvoice(
    val id: Long = 0,
    val sellerName: String,
    val number: String,
    val issueDate: LocalDate,
    val dueDate: LocalDate? = null,
    val total: BigDecimal,
    val currency: String = "EUR",
    val syntax: EInvoiceSyntax,
    /** File name under this app's private storage; the original bytes are the source of truth. */
    val sourceFileName: String,
    val isCreditNote: Boolean = false,
    /** UI-only reminder flag; no booking happens in this app (§2.14). */
    val isPaid: Boolean = false,
)
