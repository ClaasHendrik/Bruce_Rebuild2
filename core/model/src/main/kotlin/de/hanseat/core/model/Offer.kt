package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * §2.10 / §3: draft -> finished (numbered) -> accepted/rejected, or expired once [validUntil]
 * passes (derived from the date, never stored). An accepted/rejected decision can never be undone.
 */
data class Offer(
    val id: Long = 0,
    val customerId: Long,
    val deliveryAddress: Address? = null,
    val status: OfferStatus = OfferStatus.DRAFT,
    /** Assigned per the AN-YYYY-NNN series when finished, not when created; null for drafts. */
    val number: String? = null,
    val offerDate: LocalDate = LocalDate.now(),
    /** Set when finished: offerDate + the business's default validity days, kept on later edits. */
    val validUntil: LocalDate? = null,
    val introText: String = "",
    val closingText: String = "",
    val internalNotes: String = "",
    /** Set once converted to an invoice; converting again returns the same invoice. */
    val convertedToInvoiceId: Long? = null,
)

data class OfferLineItem(
    val id: Long = 0,
    val offerId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val sourceProductId: Long? = null,
    val attributeValueSnapshot: Map<Long, AttributeValue> = emptyMap(),
)

data class OfferWithLineItems(
    val offer: Offer,
    val lineItems: List<OfferLineItem>,
)
