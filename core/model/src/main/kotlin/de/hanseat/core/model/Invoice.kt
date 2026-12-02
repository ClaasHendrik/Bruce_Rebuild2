package de.hanseat.core.model

import de.hanseat.core.common.LocalDateSerializer
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** §2.3.2 (v3): equal-instalment plan for `DUE_IN_DAYS`-mode invoices. */
@Serializable
enum class InstallmentFrequency { WEEKLY, EVERY_14_DAYS, MONTHLY }

@Serializable
data class InstallmentPlan(
    val frequency: InstallmentFrequency,
    val count: Int,
    @Serializable(with = LocalDateSerializer::class) val startDate: LocalDate,
)

/** §2.3.3 / §4.2: the customer data frozen onto an invoice at the moment it is finalized. */
data class FrozenCustomerSnapshot(
    val name: String,
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String,
    val customerNumber: String?,
    val vatId: String?,
    val buyerReference: String?,
    val taxStatus: CustomerTaxStatus,
)

fun Customer.toFrozenSnapshot(): FrozenCustomerSnapshot = FrozenCustomerSnapshot(
    name = name,
    street = street,
    houseNumber = houseNumber,
    postalCode = postalCode,
    city = city,
    country = country,
    customerNumber = customerNumber,
    vatId = vatId,
    buyerReference = buyerReference,
    taxStatus = taxStatus,
)

/**
 * §2.3 / §3: an invoice. While [status] is DRAFT most fields may still change freely; once
 * FINALIZED the core legal content (number, dates, frozen snapshots, and its line items) must
 * never change again (§4.2) — enforced at the data layer, not merely by the UI.
 */
data class Invoice(
    val id: Long = 0,
    val customerId: Long?,
    val templateId: Long? = null,
    val status: InvoiceStatus = InvoiceStatus.DRAFT,
    /** Assigned per §4.1 at finalization; null for drafts. */
    val number: String? = null,
    val invoiceDate: LocalDate = LocalDate.now(),
    /** Leistungsdatum (§2.3.2); defaults to [invoiceDate], may be set earlier. */
    val dateOfSupply: LocalDate = invoiceDate,
    val discountPercent: BigDecimal = BigDecimal.ZERO,
    val deliveryAddress: Address? = null,
    val paymentTermsMode: PaymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
    val dueInDays: Int? = 14,
    val installmentPlan: InstallmentPlan? = null,
    val internalNotes: String = "",
    /** T9 / §33 UStDV: simplified ≤250€ invoice, no recipient name/address/tax-number required. */
    val isKleinbetragsrechnung: Boolean = false,
    val frozenCustomer: FrozenCustomerSnapshot? = null,
    val frozenBusiness: FrozenBusinessSnapshot? = null,
    /** Set only on a Stornorechnung: the invoice id it cancels (§2.3.5). */
    val cancelsInvoiceId: Long? = null,
    /** §2.3.6: true for a pre-app invoice entered retroactively. */
    val isRetroactiveImport: Boolean = false,
    val retroactiveOriginalNumber: String? = null,
    val retroactiveGrossTotal: BigDecimal? = null,
    val retroactiveAttachmentPath: String? = null,
    /** §2.11: set when this draft was auto-created from a confirmed order; never updated after. */
    val sourceOrderId: Long? = null,
    /** §2.10: set when this draft was created by converting an accepted offer. */
    val sourceOfferId: Long? = null,
)

/** §3: belongs to exactly one [Invoice]; a catalog-price change must never retroactively alter this. */
data class InvoiceLineItem(
    val id: Long = 0,
    val invoiceId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    /** Snapshot of the unit's label at the time this line was written. */
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    /** Informational only (§2.3.2); never re-read for price on an existing line. */
    val sourceProductId: Long? = null,
    val attributeValueSnapshot: Map<Long, AttributeValue> = emptyMap(),
)

data class InvoiceWithLineItems(
    val invoice: Invoice,
    val lineItems: List<InvoiceLineItem>,
)
