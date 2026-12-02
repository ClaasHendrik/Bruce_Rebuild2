package de.hanseat.core.model

/**
 * Domain-level failures a repository throws instead of leaking a platform exception
 * (e.g. SQLite's) up into the UI layer.
 */
sealed class DomainException(message: String) : Exception(message)

/** §2.1 / §3: refused because the customer still has at least one invoice referencing it. */
class CustomerHasInvoicesException(val invoiceCount: Int) :
    DomainException("Customer still has $invoiceCount invoice(s) and cannot be deleted")

/** §4.8: hard-block — a postal code present but not matching the selected country's known format. */
class InvalidPostalCodeException(val postalCode: String, val country: String) :
    DomainException("Postal code \"$postalCode\" does not match the expected format for $country")

/** §4.8: hard-block — a VAT ID not matching its country's known format. */
class InvalidVatIdException(val vatId: String) :
    DomainException("VAT ID \"$vatId\" does not match the expected format for its country")

/** §4.8: hard-block — duplicate customer number. */
class DuplicateCustomerNumberException(val customerNumber: String) :
    DomainException("Customer number \"$customerNumber\" is already in use")

/** §4.8 / §2.6: hard-block — an IBAN that fails its ISO 7064 mod-97-10 checksum. */
class InvalidIbanException(val iban: String) : DomainException("IBAN \"$iban\" is not a valid IBAN")

/**
 * §2.3.1 / §4.2: a finalized invoice is immutable. This must be enforced at the moment of any
 * write against the freshly-read, authoritative record — not just by the UI not offering the
 * option — since a stale in-memory copy or a race from another screen could otherwise bypass it.
 */
class InvoiceNotDraftException(val invoiceId: Long) :
    DomainException("Invoice $invoiceId is no longer a draft and cannot be changed or deleted")

/** §2.3.3: refused with the specific missing field(s) named, not a generic error. */
class InvoiceFinalizationException(val missingFields: List<String>) :
    DomainException("Cannot finalize: missing ${missingFields.joinToString("; ")}")

/** §2.3.5: only a finalized invoice can be cancelled (Storno). */
class InvoiceNotFinalizedException(val invoiceId: Long) :
    DomainException("Invoice $invoiceId is not finalized and cannot be cancelled")

/** §2.10: a finished/accepted/rejected offer's content is frozen, mirroring an invoice's immutability. */
class OfferNotDraftException(val offerId: Long) :
    DomainException("Offer $offerId is no longer a draft and cannot be changed or deleted")

/** §2.10: only a finished offer can be accepted or rejected, and that decision is terminal. */
class OfferNotDecidableException(val offerId: Long) :
    DomainException("Offer $offerId must be finished, and not already accepted or rejected, for this action")

/** §2.10: only an accepted offer may be converted into an invoice. */
class OfferNotAcceptedException(val offerId: Long) :
    DomainException("Offer $offerId has not been accepted and cannot be converted to an invoice")

/** §2.12: a reminder can only be created for an invoice that is actually overdue right now. */
class InvoiceNotOverdueException(val invoiceId: Long) :
    DomainException("Invoice $invoiceId is not overdue and cannot be dunned")

/** §2.12: at most three dunning stages per invoice (Zahlungserinnerung, 1./2. Mahnung). */
class ReminderLimitReachedException(val invoiceId: Long) :
    DomainException("Invoice $invoiceId already has all three dunning stages")

/** §2.14: a received file isn't a recognizable UBL or CII e-invoice, or is missing a required field. */
class EInvoiceParseException(reason: String) : DomainException("Could not read this e-invoice: $reason")

/** §2.2: refused because at least one product still uses this unit. */
class UnitInUseException(val productCount: Int) :
    DomainException("Unit still used by $productCount product(s) and cannot be deleted")

/** §2.2: refused because at least one product still references this option (by its internal id, never its label). */
class AttributeOptionInUseException(val productCount: Int) :
    DomainException("Option still used by $productCount product(s) and cannot be deleted")

/** §2.2: refused because at least one of this category's options is still referenced by a product, or it's part of a price table. */
class AttributeCategoryInUseException(val reason: String) :
    DomainException("Category cannot be deleted: $reason")

/** §2.2 (v3): a price table's axes must be 1-3 categories, and each category belongs to at most one price table. */
class InvalidPriceTableException(reason: String) : DomainException("Invalid price table: $reason")

/** §2.3.6: a retroactive entry must at least record what its original gross total was. */
class InvalidRetroactiveInvoiceException(reason: String) : DomainException("Invalid retroactive entry: $reason")

/** §2.3.7: permanently refused once the first real (non-practice) invoice has been finalized. */
class PracticeDataDeletionLockedException :
    DomainException("Practice data can no longer be bulk-deleted since a real invoice has been finalized on this device")
