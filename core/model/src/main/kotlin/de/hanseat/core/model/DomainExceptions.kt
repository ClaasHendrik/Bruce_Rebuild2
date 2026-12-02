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
