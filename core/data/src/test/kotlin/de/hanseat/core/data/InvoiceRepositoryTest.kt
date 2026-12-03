package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.InvalidRetroactiveInvoiceException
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
import org.junit.Assert.assertNotNull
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

    @Test
    fun `a retroactive entry is created directly as finalized with no number of our own`() = runTest {
        val id = invoiceRepo.createRetroactive(
            customerId = customerId, invoiceDate = LocalDate.of(2026, 6, 1), originalNumber = "RE-2026-0007",
            grossTotal = BigDecimal("238.00"), attachmentPath = "scans/re-2026-0007.pdf",
        )
        val invoice = invoiceRepo.getWithLineItems(id)!!.invoice

        assertEquals(InvoiceStatus.FINALIZED, invoice.status)
        assertNull(invoice.number)
        assertTrue(invoice.isRetroactiveImport)
        assertEquals("RE-2026-0007", invoice.retroactiveOriginalNumber)
        assertEquals(BigDecimal("238.00"), invoice.retroactiveGrossTotal)
        assertEquals("scans/re-2026-0007.pdf", invoice.retroactiveAttachmentPath)
    }

    @Test
    fun `two retroactive entries never collide on number even though both are null`() = runTest {
        val first = invoiceRepo.createRetroactive(customerId, LocalDate.of(2026, 6, 1), "RE-1", BigDecimal("100.00"), null)
        val second = invoiceRepo.createRetroactive(customerId, LocalDate.of(2026, 6, 2), "RE-2", BigDecimal("50.00"), null)
        assertNotNull(invoiceRepo.getWithLineItems(first)!!.invoice)
        assertNotNull(invoiceRepo.getWithLineItems(second)!!.invoice)
    }

    @Test
    fun `a retroactive entry marked paid auto-records a full payment`() = runTest {
        val id = invoiceRepo.createRetroactive(
            customerId, LocalDate.of(2026, 6, 1), "RE-1", BigDecimal("238.00"), null, markAsPaid = true,
        )
        val payments = PaymentRepository(db.paymentDao()).getForInvoice(id)
        assertEquals(1, payments.size)
        assertEquals(BigDecimal("238.00"), payments[0].amount)
    }

    @Test
    fun `creating a retroactive entry is refused with a blank original number or non-positive total`() = runTest {
        assertThrows(InvalidRetroactiveInvoiceException::class.java) {
            runBlocking { invoiceRepo.createRetroactive(customerId, LocalDate.of(2026, 6, 1), "", BigDecimal("100.00"), null) }
        }
        assertThrows(InvalidRetroactiveInvoiceException::class.java) {
            runBlocking { invoiceRepo.createRetroactive(customerId, LocalDate.of(2026, 6, 1), "RE-1", BigDecimal.ZERO, null) }
        }
    }

    @Test
    fun `deleting a retroactive entry succeeds but deleting a real finalized invoice through that path is refused`() = runTest {
        val retroactiveId = invoiceRepo.createRetroactive(customerId, LocalDate.of(2026, 6, 1), "RE-1", BigDecimal("100.00"), null)
        invoiceRepo.deleteRetroactive(retroactiveId)
        assertNull(invoiceRepo.getWithLineItems(retroactiveId))

        val draftId = invoiceRepo.saveDraft(draftInvoice(), listOf(sampleLine()))
        val finalized = invoiceRepo.finalize(draftId, LocalDate.of(2027, 1, 1))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { invoiceRepo.deleteRetroactive(finalized.id) }
        }
    }

    @Test
    fun `a Kleinbetragsrechnung with no customer at all finalizes successfully`() = runTest {
        val cheapLine = sampleLine().copy(quantity = BigDecimal("1"), netUnitPrice = BigDecimal("50.00"))
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = null, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14, isKleinbetragsrechnung = true),
            listOf(cheapLine),
        )
        val finalized = invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))

        assertEquals(InvoiceStatus.FINALIZED, finalized.status)
        assertNull(finalized.frozenCustomer)
        assertNotEquals(null, finalized.number)
    }

    @Test
    fun `a normal invoice with no customer is still refused`() = runTest {
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = null, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(sampleLine()),
        )
        assertThrows(InvoiceFinalizationException::class.java) {
            runBlocking { invoiceRepo.finalize(id) }
        }
    }

    @Test
    fun `a Kleinbetragsrechnung exceeding 250 euros gross is refused`() = runTest {
        // 2 x 200.00 net at 19% = 400.00 net, 476.00 gross — well over the 250€ cap.
        val expensiveLine = sampleLine().copy(quantity = BigDecimal("2"), netUnitPrice = BigDecimal("200.00"))
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = null, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14, isKleinbetragsrechnung = true),
            listOf(expensiveLine),
        )
        val ex = assertThrows(InvoiceFinalizationException::class.java) {
            runBlocking { invoiceRepo.finalize(id) }
        }
        assertTrue(ex.missingFields.any { it.contains("250") })

        val stillDraft = invoiceRepo.getWithLineItems(id)!!.invoice
        assertEquals(InvoiceStatus.DRAFT, stillDraft.status)
    }

    @Test
    fun `a Kleinbetragsrechnung at exactly 250 euros gross is allowed`() = runTest {
        // 1 x 210.08 net at 19% = 210.08 net, 250.00 gross (half-up rounding of 210.0952).
        val line = sampleLine().copy(quantity = BigDecimal("1"), netUnitPrice = BigDecimal("210.08"))
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = null, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14, isKleinbetragsrechnung = true),
            listOf(line),
        )
        val finalized = invoiceRepo.finalize(id, LocalDate.of(2027, 1, 1))
        assertEquals(InvoiceStatus.FINALIZED, finalized.status)
    }

    private class FakeWatermarkStore : NumberSeriesWatermarkStore {
        private val values = mutableMapOf<String, Int>()
        override suspend fun highWaterMark(seriesKey: String): Int? = values[seriesKey]
        override suspend fun advance(seriesKey: String, number: Int) {
            if (number > (values[seriesKey] ?: 0)) values[seriesKey] = number
        }
    }

    @Test
    fun `a watermark higher than any existing invoice prevents a lower number from being reissued`() = runTest {
        val watermarkStore = FakeWatermarkStore()
        val repoWithWatermark = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(), watermarkStore,
        )
        val seriesKey = de.hanseat.core.model.SeriesNumbering.prefix(null, 2027, 'A')
        watermarkStore.advance(seriesKey, 50)

        val id = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(sampleLine()),
        )
        val finalized = repoWithWatermark.finalize(id, LocalDate.of(2027, 1, 1))

        assertEquals("2027-051", finalized.number)
    }

    @Test
    fun `finalizing through a watermark-aware repository advances the watermark for next time`() = runTest {
        val watermarkStore = FakeWatermarkStore()
        val repoWithWatermark = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(), watermarkStore,
        )
        val id = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(sampleLine()),
        )
        repoWithWatermark.finalize(id, LocalDate.of(2027, 1, 1))

        val seriesKey = de.hanseat.core.model.SeriesNumbering.prefix(null, 2027, 'A')
        assertEquals(1, watermarkStore.highWaterMark(seriesKey))
    }
}
