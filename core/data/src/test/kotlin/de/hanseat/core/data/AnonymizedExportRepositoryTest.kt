package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AnonymizedExportRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var exportRepo: AnonymizedExportRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        exportRepo = AnonymizedExportRepository(db)
        invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        runBlocking {
            db.appSettingsDao().ensureRowExists()
            db.businessProfileDao().ensureRowExists()
            val business = db.businessProfileDao().get()!!.copy(
                companyName = "Echte Firma GmbH", street = "Echte Straße", houseNumber = "1",
                postalCode = "12345", city = "Berlin", taxNumber = "12/345/67890", vatId = "DE123456789",
                iban = "DE89370400440532013000",
            )
            db.businessProfileDao().update(business)
            customerId = db.customerDao().insert(
                CustomerEntity(
                    name = "Echter Kunde GmbH", street = "Echter Weg", houseNumber = "2", postalCode = "54321",
                    city = "Hamburg", country = "DE", email = "kunde@firma.de", phone = "+491234", vatId = "DE999999999",
                    taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "wichtiger Kunde", customerNumber = "10001",
                    buyerReference = null,
                ),
            )
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun finalizeInvoice(netAmount: BigDecimal, date: LocalDate): Invoice {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Beratung für Herrn Müller", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = netAmount, taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `after anonymizing, the customer's name becomes a placeholder and personal fields are cleared`() = runTest {
        exportRepo.anonymizeInPlace()

        val customer = db.customerDao().getById(customerId)!!
        assertEquals("Kunde 1", customer.name)
        assertEquals("", customer.street)
        assertNull(customer.email)
        assertNull(customer.vatId)
        assertEquals("10001", customer.customerNumber) // not personal, kept
    }

    @Test
    fun `after anonymizing, an invoice keeps its amounts but loses its frozen snapshot`() = runTest {
        val finalized = finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        exportRepo.anonymizeInPlace()

        val invoice = db.invoiceDao().getById(finalized.id)!!
        assertEquals(finalized.number, invoice.number)
        assertNull(invoice.frozenCustomer)
        assertNull(invoice.frozenBusiness)
    }

    @Test
    fun `after anonymizing, a line item's free-text description is left untouched`() = runTest {
        val finalized = finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        exportRepo.anonymizeInPlace()

        val lines = db.invoiceLineItemDao().getForInvoice(finalized.id)
        assertEquals("Beratung für Herrn Müller", lines.single().description)
    }

    @Test
    fun `after anonymizing, a payment's note is cleared but its amount survives`() = runTest {
        val finalized = finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        db.paymentDao().insert(PaymentEntity(invoiceId = finalized.id, amount = BigDecimal("119.00"), date = LocalDate.of(2027, 1, 15), note = "von Herrn Müller persönlich erhalten"))

        exportRepo.anonymizeInPlace()

        val payments = db.paymentDao().getForInvoice(finalized.id)
        assertEquals(1, payments.size)
        assertNull(payments.single().note)
        assertEquals(BigDecimal("119.00"), payments.single().amount)
    }

    @Test
    fun `after anonymizing, the business profile's identity and bank data are replaced`() = runTest {
        exportRepo.anonymizeInPlace()

        val business = db.businessProfileDao().get()!!
        assertEquals(Anonymization.PLACEHOLDER_COMPANY_NAME, business.companyName)
        assertNull(business.taxNumber)
        assertNull(business.vatId)
        assertNull(business.iban)
    }

    @Test
    fun `received invoices are removed entirely`() = runTest {
        db.receivedInvoiceDao().insert(
            ReceivedInvoiceEntity(
                sellerName = "Lieferant GmbH", number = "RE-1", issueDate = LocalDate.of(2027, 1, 1), dueDate = null,
                total = BigDecimal("50.00"), currency = "EUR", syntax = de.hanseat.core.model.EInvoiceSyntax.UBL,
                sourceFileName = "re1.xml", isCreditNote = false, isPaid = false,
            ),
        )
        exportRepo.anonymizeInPlace()

        assertTrue(db.receivedInvoiceDao().inRange(LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1)).isEmpty())
    }
}
