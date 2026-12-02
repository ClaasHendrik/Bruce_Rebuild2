package de.hanseat.core.model

/** §2.1: a customer record. House number is deliberately separate from street. */
data class Customer(
    val id: Long = 0,
    val name: String,
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String = "DE",
    val email: String? = null,
    val phone: String? = null,
    val vatId: String? = null,
    val taxStatus: CustomerTaxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE_INDIVIDUAL,
    val notes: String = "",
    val customerNumber: String? = null,
    /** Leitweg-ID for public-authority customers (§2.13, written as BuyerReference). */
    val buyerReference: String? = null,
)

/** A postal address, reused for a customer's own address and for delivery-address overrides. */
data class Address(
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String = "DE",
)

fun Customer.toAddress(): Address = Address(street, houseNumber, postalCode, city, country)
