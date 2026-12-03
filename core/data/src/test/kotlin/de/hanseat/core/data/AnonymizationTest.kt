package de.hanseat.core.data

import de.hanseat.core.model.Address
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.FrozenBusinessSnapshot
import de.hanseat.core.model.FrozenCustomerSnapshot
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.StartPage
import de.hanseat.core.model.TemplateLayoutMode
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnonymizationTest {

    private fun sampleCustomer() = CustomerEntity(
        id = 7, name = "Müller GmbH", street = "Hauptstraße", houseNumber = "12", postalCode = "20095",
        city = "Hamburg", country = "DE", email = "info@mueller.de", phone = "+49123456",
        vatId = "DE123456789", taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "zahlt immer spät",
        customerNumber = "10042", buyerReference = "991-12345-67",
    )

    @Test
    fun `a customer's name becomes a sequential placeholder`() {
        assertEquals("Kunde 1", Anonymization.customer(sampleCustomer(), 1).name)
        assertEquals("Kunde 42", Anonymization.customer(sampleCustomer(), 42).name)
    }

    @Test
    fun `a customer's address, contact details, notes and buyer reference are all cleared`() {
        val result = Anonymization.customer(sampleCustomer(), 1)
        assertEquals("", result.street)
        assertEquals("", result.houseNumber)
        assertEquals("", result.postalCode)
        assertEquals("", result.city)
        assertNull(result.email)
        assertNull(result.phone)
        assertNull(result.vatId)
        assertEquals("", result.notes)
        assertNull(result.buyerReference)
    }

    @Test
    fun `a customer's id, customer number, country and tax status survive unchanged`() {
        val result = Anonymization.customer(sampleCustomer(), 1)
        assertEquals(7, result.id)
        assertEquals("10042", result.customerNumber)
        assertEquals("DE", result.country)
        assertEquals(CustomerTaxStatus.DOMESTIC_BUSINESS, result.taxStatus)
    }

    private fun sampleInvoice() = InvoiceEntity(
        id = 1, customerId = 7, templateId = null, status = InvoiceStatus.FINALIZED, number = "2027-001",
        invoiceDate = LocalDate.of(2027, 1, 10), dateOfSupply = LocalDate.of(2027, 1, 10),
        discountPercent = BigDecimal.ZERO, deliveryAddress = Address("Lieferweg", "3", "11111", "Köln", "DE"),
        paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14, installmentPlan = null,
        internalNotes = "Kunde hat Mahnung bekommen", isKleinbetragsrechnung = false,
        frozenCustomer = FrozenCustomerSnapshot("Müller GmbH", "Hauptstraße", "12", "20095", "Hamburg", "DE", "10042", null, null, CustomerTaxStatus.DOMESTIC_BUSINESS),
        frozenBusiness = FrozenBusinessSnapshot("Meine Firma", "Weg", "1", "10000", "Berlin", "DE", null, null, null, null, null, false),
        cancelsInvoiceId = null, isRetroactiveImport = true, retroactiveOriginalNumber = "ALT-99",
        retroactiveGrossTotal = BigDecimal("238.00"), retroactiveAttachmentPath = "scan123.jpg",
        sourceOrderId = null, sourceOfferId = null,
    )

    @Test
    fun `an invoice's frozen snapshots, attachment path, internal notes and delivery address are cleared`() {
        val result = Anonymization.invoice(sampleInvoice())
        assertNull(result.frozenCustomer)
        assertNull(result.frozenBusiness)
        assertNull(result.retroactiveAttachmentPath)
        assertEquals("", result.internalNotes)
        assertEquals("", result.deliveryAddress!!.street)
        assertEquals("DE", result.deliveryAddress!!.country)
    }

    @Test
    fun `an invoice's amounts, numbers and dates survive unchanged`() {
        val result = Anonymization.invoice(sampleInvoice())
        assertEquals("2027-001", result.number)
        assertEquals(LocalDate.of(2027, 1, 10), result.invoiceDate)
        assertEquals(BigDecimal("238.00"), result.retroactiveGrossTotal)
        assertEquals("ALT-99", result.retroactiveOriginalNumber)
    }

    @Test
    fun `an invoice with no delivery address keeps it null rather than inventing one`() {
        val result = Anonymization.invoice(sampleInvoice().copy(deliveryAddress = null))
        assertNull(result.deliveryAddress)
    }

    @Test
    fun `a payment's note is cleared but its amount and date survive`() {
        val payment = PaymentEntity(id = 1, invoiceId = 1, amount = BigDecimal("50.00"), date = LocalDate.of(2027, 1, 20), note = "Teilzahlung per Überweisung")
        val result = Anonymization.payment(payment)
        assertNull(result.note)
        assertEquals(BigDecimal("50.00"), result.amount)
    }

    @Test
    fun `the business profile's identity, bank and tax data are replaced, but its behavioral settings survive`() {
        val profile = BusinessProfileEntity(
            companyName = "Echte Firma GmbH", street = "Echte Straße", houseNumber = "5", postalCode = "99999",
            city = "Echtstadt", country = "DE", taxNumber = "12/345/67890", vatId = "DE999999999",
            iban = "DE89370400440532013000", bic = "COBADEFFXXX", bankAccountHolder = "Echte Firma GmbH",
            email = "echt@firma.de", phone = "+49987654321", isKleinunternehmer = true,
            defaultPaymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, defaultDueDays = 21,
            grossPriceEntryEnabled = false, offerDefaultValidityDays = 45,
            offerDefaultIntroText = "Vielen Dank für Ihre Anfrage", offerDefaultClosingText = "Mit freundlichen Grüßen",
            eInvoiceEnabled = true,
        )
        val result = Anonymization.businessProfile(profile)

        assertEquals(Anonymization.PLACEHOLDER_COMPANY_NAME, result.companyName)
        assertNull(result.taxNumber)
        assertNull(result.vatId)
        assertNull(result.iban)
        assertNull(result.bic)
        assertNull(result.bankAccountHolder)
        assertNull(result.email)
        assertNull(result.phone)

        // Behavioral settings are not personal data and stay, so the support copy still reproduces the bug.
        assertEquals(true, result.isKleinunternehmer)
        assertEquals(21, result.defaultDueDays)
        assertEquals(45, result.offerDefaultValidityDays)
    }

    @Test
    fun `app settings only clear the backup destination, nothing else`() {
        val settings = AppSettingsEntity(
            startPage = StartPage.HOME, fontOption = de.hanseat.core.model.FontOption.STANDARD,
            deviceSeriesLetter = 'B', backupDestinationUri = "content://com.android.externalstorage/tree/abc",
            backupEncryptionEnabled = true, lastSuccessfulBackupAtEpochSeconds = 123L,
            lastBackupFailedAtEpochSeconds = null, practiceDataDeletionPermanentlyDisabled = true,
            legalTextsConsentedVersion = 1, legalTextsConsentedAtEpochSeconds = 456L,
        )
        val result = Anonymization.appSettings(settings)
        assertNull(result.backupDestinationUri)
        assertEquals('B', result.deviceSeriesLetter)
        assertEquals(true, result.practiceDataDeletionPermanentlyDisabled)
    }

    @Test
    fun `an invoice template's reference photo path is cleared`() {
        val template = InvoiceTemplateEntity(
            name = "Standard", layoutMode = TemplateLayoutMode.FULL_LAYOUT, referencePhotoPath = "calibration123.jpg",
            fieldPositions = emptyMap(), tableAnchor = null, tableRowHeightMm = 7.0, tableColumns = emptyMap(),
        )
        assertNull(Anonymization.invoiceTemplate(template).referencePhotoPath)
    }
}
