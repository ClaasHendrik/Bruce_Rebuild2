package de.hanseat.core.model

import kotlinx.serialization.Serializable

/** §2.3.2: four tax rates selectable per invoice line. Serializes by name only (not [percent]). */
@Serializable
enum class TaxRate(val percent: java.math.BigDecimal) {
    STANDARD_19(java.math.BigDecimal("19")),
    REDUCED_7(java.math.BigDecimal("7")),
    EXEMPT_0(java.math.BigDecimal.ZERO), // steuerfrei, § 4 UStG
    REVERSE_CHARGE_0(java.math.BigDecimal.ZERO), // § 13b UStG
}

/** §2.3.1: an invoice's lifecycle state. */
enum class InvoiceStatus {
    DRAFT,
    FINALIZED,
    CANCELLED,
}

/** §2.3.4 / §4.1-4.3: derived display status, never stored. */
enum class PaymentStatus {
    OPEN,
    PARTIALLY_PAID,
    FULLY_PAID,
    OVERDUE,
}

/** §2.3.2 (v3): four payment-terms modes. */
enum class PaymentTermsMode {
    DUE_IN_DAYS,
    IMMEDIATE,
    ON_RECEIPT,
    CASH_ON_DELIVERY,
}

/** §4.6: drives tax treatment offered/defaulted for a customer. */
enum class CustomerTaxStatus {
    DOMESTIC_PRIVATE_INDIVIDUAL,
    DOMESTIC_BUSINESS,
    EU_PRIVATE_INDIVIDUAL,
    EU_BUSINESS_REVERSE_CHARGE,
    NON_EU,
}

/** §2.2: declared value type of a user-defined attribute category. */
enum class AttributeValueType {
    SINGLE_CHOICE,
    FREE_TEXT,
    FREE_NUMBER,
}

/** §2.10: an offer's lifecycle state (expired/accepted/rejected are terminal). */
enum class OfferStatus {
    DRAFT,
    FINISHED,
    ACCEPTED,
    REJECTED,
}

/** §2.12: at most three dunning stages per invoice. */
enum class ReminderStage {
    PAYMENT_REMINDER, // Zahlungserinnerung
    FIRST_REMINDER, // 1. Mahnung
    SECOND_REMINDER, // 2. Mahnung
}

/** §2.14: which e-invoice XML syntax a received file used. */
enum class EInvoiceSyntax {
    CII,
    UBL,
}

/** §2.4: how a template renders an invoice onto the page. */
enum class TemplateLayoutMode {
    OVERLAY,
    FULL_LAYOUT,
}
