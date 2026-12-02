package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceFinalizationException
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.InvoiceNotDraftException
import de.hanseat.core.model.InvoiceNotFinalizedException
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class InvoiceRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var invoiceRepo: InvoiceRepository
    private lateinit var paymentRepo: PaymentRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        paymentRepo = PaymentRepository(db.paymentDao())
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
    fun tearDown() {
        db.close()
    }

    private fun sampleLine() = InvoiceLineItem(
        invoiceId = 0, displayOrder = 0, description = "Arbeit", quantity = BigDecimal("2"),
        unitLabel = "Stunde", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
    )

    private fun draftInvoice(custId: Long = customerId) =
        Invoice(customerId = custId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14)

    @Test
    fun `create and save a draft with correct totals`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val loaded = invoiceRepo.getWithLineItems(id)!!
        assertEquals(InvoiceStatus.DRAFT, loaded.invoice.status)
        assertEquals(1, loaded.lineItems.size)
        assertNull(loaded.invoice.number)
    }

    @Test
    fun `finalize assigns a number and the invoice becomes immutable`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val finalized = invoiceRepo.finalize(id, LocalDate.of(2027, 3, 1))

        assertEquals("2027-001", finalized.number)
        assertEquals(InvoiceStatus.FINALIZED, finalized.status)

        assertThrows(InvoiceNotDraftException::class.java) {
            runBlocking { invoiceRepo.saveDraft(finalized.copy(internalNotes = "changed"), listOf(sampleLine())) }
        }
        assertThrows(InvoiceNotDraftException::class.java) {
            runBlocking { invoiceRepo.deleteDraft(id) }
        }
    }

    @Test
    fun `finalize refuses with a specific message when the customer's address is incomplete`() = runTest {
        val badCustomerId = db.customerDao().insert(
            CustomerEntity(
                name = "Unvollständig", street = "", houseNumber = "", postalCode = "", city = "",
                country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
            ),
        )
        val id = invoiceRepo.saveDraft(draftInvoice(badCustomerId), listOf(sampleLine()))

        val ex = assertThrows(InvoiceFinalizationException::class.java) {
            runBlocking { invoiceRepo.finalize(id) }
        }
        assertTrue(ex.missingFields.any { it.contains("address") })

        val stillDraft = invoiceRepo.getWithLineItems(id)!!.invoice
        assertEquals(InvoiceStatus.DRAFT, stillDraft.status)
    }

    @Test
    fun `finalize auto-assigns a customer number rather than blocking on it`() = runTest {
        val noNumberId = db.customerDao().insert(
            CustomerEntity(
                name = "Ohne Nummer", street = "Weg", houseNumber = "3", postalCode = "11111",
                city = "Köln", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
            ),
        )
        val id = invoiceRepo.saveDraft(draftInvoice(noNumberId), listOf(sampleLine()))
        invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))

        val updatedCustomer = db.customerDao().getById(noNumberId)!!
        assertEquals("10002", updatedCustomer.customerNumber)
    }

    @Test
    fun `snapshot is frozen at finalization and survives a later customer edit`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val finalized = invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))
        assertEquals("Kunde", finalized.frozenCustomer!!.name)

        val customer = db.customerDao().getById(customerId)!!
        db.customerDao().update(customer.copy(name = "Geändert"))

        val reloaded = invoiceRepo.getWithLineItems(id)!!.invoice
        assertEquals("Kunde", reloaded.frozenCustomer!!.name)
    }

    @Test
    fun `cash on delivery records the full payment automatically at finalization`() = runTest {
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.CASH_ON_DELIVERY),
            listOf(sampleLine()),
        )
        invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))

        val payments = paymentRepo.getForInvoice(id)
        assertEquals(1, payments.size)
        assertEquals(BigDecimal("119.00"), payments[0].amount)
    }

    @Test
    fun `cancelling a finalized invoice creates a correctly negated Storno`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val finalized = invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))
        val storno = invoiceRepo.cancel(id, LocalDate.of(2027, 1, 2))

        assertEquals(InvoiceStatus.CANCELLED, storno.status)
        assertEquals(finalized.id, storno.cancelsInvoiceId)
        assertNotEquals(finalized.number, storno.number)

        val stornoLines = invoiceRepo.getWithLineItems(storno.id)!!.lineItems
        assertEquals(BigDecimal("-2"), stornoLines[0].quantity)

        val originalReloaded = invoiceRepo.getWithLineItems(id)!!.invoice
        assertEquals(InvoiceStatus.CANCELLED, originalReloaded.status)
    }

    @Test
    fun `cancelling a draft is refused`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        assertThrows(InvoiceNotFinalizedException::class.java) {
            runBlocking { invoiceRepo.cancel(id) }
        }
    }

    @Test
    fun `duplicating a cancelled invoice gives a fresh draft with positive quantities and no number`() = runTest {
        val id = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))
        invoiceRepo.cancel(id, LocalDate.of(2027, 1, 2))

        val newDraftId = invoiceRepo.duplicateAsDraft(id, LocalDate.of(2027, 1, 3))
        val newDraft = invoiceRepo.getWithLineItems(newDraftId)!!

        assertEquals(InvoiceStatus.DRAFT, newDraft.invoice.status)
        assertNull(newDraft.invoice.number)
        assertEquals(BigDecimal("2"), newDraft.lineItems[0].quantity)
    }

    @Test
    fun `invoice numbering restarts at a calendar year boundary`() = runTest {
        val id1 = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val f1 = invoiceRepo.finalize(id1, LocalDate.of(2026, 12, 30))
        assertEquals("2026-001", f1.number)

        val id2 = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val f2 = invoiceRepo.finalize(id2, LocalDate.of(2027, 1, 2))
        assertEquals("2027-001", f2.number)
    }
}
