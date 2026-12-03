package de.hanseat.core.data

/**
 * §2.18: the field-level transforms behind the "anonymised support copy" — pure, so each rule
 * can be checked on its own without a database. Deliberately narrow: only the fields the spec
 * names are touched; everything else (amounts, numbers, dates, products, line-item descriptions)
 * passes through unchanged, including a line item's free-text description — the screen that
 * offers this export says so explicitly, since that text is the one place a user could have
 * typed something personal that this pass doesn't catch.
 */
object Anonymization {
    const val PLACEHOLDER_COMPANY_NAME = "Beispiel GmbH"
    const val PLACEHOLDER_STREET = "Musterstraße"
    const val PLACEHOLDER_HOUSE_NUMBER = "1"
    const val PLACEHOLDER_POSTAL_CODE = "00000"
    const val PLACEHOLDER_CITY = "Musterstadt"

    fun customerName(sequenceNumber: Int): String = "Kunde $sequenceNumber"

    fun customer(entity: CustomerEntity, sequenceNumber: Int): CustomerEntity = entity.copy(
        name = customerName(sequenceNumber),
        street = "", houseNumber = "", postalCode = "", city = "",
        email = null, phone = null, vatId = null, notes = "", buyerReference = null,
    )

    fun invoice(entity: InvoiceEntity): InvoiceEntity = entity.copy(
        internalNotes = "",
        retroactiveAttachmentPath = null,
        frozenCustomer = null,
        frozenBusiness = null,
        deliveryAddress = entity.deliveryAddress?.let { clearedAddress(it.country) },
    )

    fun offer(entity: OfferEntity): OfferEntity = entity.copy(
        internalNotes = "",
        deliveryAddress = entity.deliveryAddress?.let { clearedAddress(it.country) },
    )

    fun order(entity: OrderEntity): OrderEntity = entity.copy(
        notes = "",
        deliveryAddress = entity.deliveryAddress?.let { clearedAddress(it.country) },
    )

    fun payment(entity: PaymentEntity): PaymentEntity = entity.copy(note = null)

    fun businessProfile(entity: BusinessProfileEntity): BusinessProfileEntity = entity.copy(
        companyName = PLACEHOLDER_COMPANY_NAME,
        street = PLACEHOLDER_STREET, houseNumber = PLACEHOLDER_HOUSE_NUMBER,
        postalCode = PLACEHOLDER_POSTAL_CODE, city = PLACEHOLDER_CITY,
        taxNumber = null, vatId = null, iban = null, bic = null, bankAccountHolder = null,
        email = null, phone = null,
    )

    fun appSettings(entity: AppSettingsEntity): AppSettingsEntity = entity.copy(backupDestinationUri = null)

    fun invoiceTemplate(entity: InvoiceTemplateEntity): InvoiceTemplateEntity = entity.copy(referencePhotoPath = null)

    private fun clearedAddress(country: String) =
        de.hanseat.core.model.Address(street = "", houseNumber = "", postalCode = "", city = "", country = country)
}
