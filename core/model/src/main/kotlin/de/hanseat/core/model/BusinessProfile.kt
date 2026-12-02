package de.hanseat.core.model

/** §2.6 "Betrieb" tab / §4.4: the business's own master data, used on every issued document. */
data class BusinessProfile(
    val id: Long = 1, // single row
    val companyName: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "DE",
    val taxNumber: String? = null, // Steuernummer
    val vatId: String? = null, // USt-IdNr.
    val iban: String? = null,
    val bic: String? = null,
    val bankAccountHolder: String? = null,
    val email: String? = null,
    val phone: String? = null,
    /** §4.4 / §2.16: Kleinunternehmer per § 19 UStG. Frozen per-invoice at finalization time. */
    val isKleinunternehmer: Boolean = false,
    val defaultPaymentTermsMode: PaymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
    val defaultDueDays: Int = 14,
    /** Gross price entry by default (§2.2); hidden for Kleinunternehmer. */
    val grossPriceEntryEnabled: Boolean = true,
    val offerDefaultValidityDays: Int = 30,
    val offerDefaultIntroText: String = "",
    val offerDefaultClosingText: String = "",
    /** §2.13: switches off e-invoice generation for everything the app hands out. */
    val eInvoiceEnabled: Boolean = true,
)

/** An immutable snapshot of the parts of [BusinessProfile] a finalized invoice must freeze (§2.3.3, §4.2). */
data class FrozenBusinessSnapshot(
    val companyName: String,
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String,
    val taxNumber: String?,
    val vatId: String?,
    val iban: String?,
    val bic: String?,
    val bankAccountHolder: String?,
    val isKleinunternehmer: Boolean,
)

fun BusinessProfile.toFrozenSnapshot(): FrozenBusinessSnapshot = FrozenBusinessSnapshot(
    companyName = companyName,
    street = street,
    houseNumber = houseNumber,
    postalCode = postalCode,
    city = city,
    country = country,
    taxNumber = taxNumber,
    vatId = vatId,
    iban = iban,
    bic = bic,
    bankAccountHolder = bankAccountHolder,
    isKleinunternehmer = isKleinunternehmer,
)
