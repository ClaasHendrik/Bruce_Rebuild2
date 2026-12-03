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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountantExportRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var exportRepo: AccountantExportRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        exportRepo = AccountantExportRepository(
            db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(), db.customerDao(), db.businessProfileDao(),
            ReceivedInvoiceRepository(db.receivedInvoiceDao()),
        )
        invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        runBlocking {
            db.appSettingsDao().ensureRowExists()
            db.businessProfileDao().ensureRowExists()
            val business = db.businessProfileDao().get()!!.copy(
                companyName = "Test GmbH", street = "Musterweg", houseNumber = "1",
                postalCode = "12345", city = "Berlin", taxNumber = "12/345/67890",
            )
            db.businessProfileDao().update(business)
            customerId = db.customerDao().insert(
                CustomerEntity(
                    name = "Kunde", street = "Weg", houseNumber = "2", postalCode = "54321",
                    city = "Hamburg", country = "DE", email = null, phone = null, vatId = null,
                    taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = "10001", buyerReference = null,
                ),
            )
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun finalizeInvoice(netAmount: BigDecimal, date: LocalDate, rate: TaxRate = TaxRate.STANDARD_19): Invoice {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = netAmount, taxRate = rate,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `drafts are never included`() = runTest {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Entwurf", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("100.00"), taxRate = TaxRate.STANDARD_19,
        )
        invoiceRepo.saveDraft(Invoice(customerId = customerId, invoiceDate = LocalDate.of(2027, 1, 1)), listOf(line))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(0, data.invoiceRows.size)
    }

    @Test
    fun `a finalized invoice in range is included with its line items and totals`() = runTest {
        finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2027, 1, 10))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(1, data.invoiceRows.size)
        assertEquals(1, data.lineItemRows.size)
        assertEquals(BigDecimal("119.00"), data.invoiceRows.single().gross)
        assertEquals(BigDecimal("119.00"), data.summary.grossTotal)
    }

    @Test
    fun `an invoice outside the period is excluded`() = runTest {
        finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2026, 12, 1))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(0, data.invoiceRows.size)
    }

    @Test
    fun `a cancelled invoice and its storno both appear, and their totals net to zero`() = runTest {
        val finalized = finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        invoiceRepo.cancel(finalized.id, LocalDate.of(2027, 1, 15))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(2, data.invoiceRows.size)
        assertEquals(0, data.summary.grossTotal.signum())
    }

    @Test
    fun `a retroactive invoice contributes its gross total without line items`() = runTest {
        invoiceRepo.createRetroactive(
            customerId = customerId, invoiceDate = LocalDate.of(2027, 1, 5), originalNumber = "ALT-1",
            grossTotal = BigDecimal("238.00"), attachmentPath = "scan.jpg",
        )

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(1, data.invoiceRows.size)
        assertEquals("ALT-1", data.invoiceRows.single().number)
        assertEquals(BigDecimal("238.00"), data.invoiceRows.single().gross)
        assertEquals(0, data.lineItemRows.size)
        val target = data.pdfTargets.single()
        assertTrue(target.isRetroactiveImport)
        assertEquals("scan.jpg", target.retroactiveAttachmentPath)
    }

    @Test
    fun `payments are grouped by their own date regardless of the invoice's date`() = runTest {
        val invoice = finalizeInvoice(BigDecimal("100.00"), LocalDate.of(2026, 11, 1))
        db.paymentDao().insert(PaymentEntity(invoiceId = invoice.id, amount = BigDecimal("50.00"), date = LocalDate.of(2027, 1, 10), note = "Teilzahlung"))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(1, data.paymentRows.size)
        assertEquals(BigDecimal("50.00"), data.paymentRows.single().amount)
        assertEquals(invoice.number, data.paymentRows.single().invoiceNumber)
    }

    @Test
    fun `mixed tax rates in one invoice each contribute to the summary separately`() = runTest {
        val line19 = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Standard", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("100.00"), taxRate = TaxRate.STANDARD_19,
        )
        val line7 = InvoiceLineItem(
            invoiceId = 0, displayOrder = 1, description = "Ermäßigt", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = LocalDate.of(2027, 1, 10), paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line19, line7),
        )
        invoiceRepo.finalize(draftId, LocalDate.of(2027, 1, 10))

        val data = exportRepo.gather(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        val byRate = data.summary.perRate.associateBy { it.taxRate }
        assertEquals(BigDecimal("100.00"), byRate[TaxRate.STANDARD_19]!!.netAfterDiscount)
        assertEquals(BigDecimal("50.00"), byRate[TaxRate.REDUCED_7]!!.netAfterDiscount)
    }
}
