package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * §2.11 / §3: Lieferschein. Created from an order (which is saved first); shows quantities and
 * units but deliberately no prices. Numbered `LS-<order id>` — unique and stable, but not
 * gap-free per year (§3's own numbering note).
 */
data class DeliveryNote(
    val id: Long = 0,
    val orderId: Long,
    val number: String,
    val createdAt: LocalDate = LocalDate.now(),
    val recipientSignatureImagePath: String? = null,
)

/** No price fields — a delivery note never shows prices (§2.11). */
data class DeliveryNoteLineItem(
    val id: Long = 0,
    val deliveryNoteId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val notes: String = "",
)
