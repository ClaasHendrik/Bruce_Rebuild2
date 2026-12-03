package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.PracticeDataDeletionLockedException
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PracticeDataRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var practiceDataRepo: PracticeDataRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private lateinit var orderRepo: OrderRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        practiceDataRepo = PracticeDataRepository(
            db, db.customerDao(), db.invoiceDao(), db.invoiceLineItemDao(), db.offerDao(), db.orderDao(),
            db.deliveryNoteDao(), db.appSettingsDao(),
        )
        invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        orderRepo = OrderRepository(db, db.orderDao(), db.orderLineItemDao(), db.businessProfileDao(), db.invoiceDao(), db.invoiceLineItemDao())
        runBlocking {
            db.appSettingsDao().ensureRowExists()
            db.businessProfileDao().ensureRowExists()
            val business = db.businessProfileDao().get()!!.copy(
                companyName = "Test GmbH", street = "Musterweg", houseNumber = "1",
                postalCode = "12345", city = "Berlin", taxNumber = "12/345/67890",
            )
            db.businessProfileDao().update(business)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertCustomer(name: String): Long = db.customerDao().insert(
        CustomerEntity(
            name = name, street = "Weg", houseNumber = "2", postalCode = "54321", city = "Hamburg",
            country = "DE", email = null, phone = null, vatId = null,
            taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
        ),
    )

    @Test
    fun `wiping practice data removes only customers with the reserved name prefix`() = runTest {
        val practiceCustomerId = insertCustomer("Testkunde – Müller")
        val realCustomerId = insertCustomer("Echter Kunde GmbH")

        val removed = practiceDataRepo.wipeAllPracticeData()

        assertEquals(1, removed)
        assertNull(db.customerDao().getById(practiceCustomerId))
        assertEquals("Echter Kunde GmbH", db.customerDao().getById(realCustomerId)!!.name)
    }

    @Test
    fun `wiping practice data cascades through a practice customer's invoice`() = runTest {
        val customerId = insertCustomer("Testkunde – Müller")
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Test", quantity = BigDecimal("1"),
            unitLabel = "Stück", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        invoiceRepo.finalize(draftId, LocalDate.of(2026, 1, 1))

        practiceDataRepo.wipeAllPracticeData()

        assertNull(invoiceRepo.getWithLineItems(draftId))
        assertNull(db.customerDao().getById(customerId))
    }

    @Test
    fun `wiping practice data cascades through a practice customer's order and delivery note`() = runTest {
        val customerId = insertCustomer("Testkunde – Müller")
        val line = OrderLineItem(
            orderId = 0, displayOrder = 0, description = "Material", quantity = BigDecimal("5"),
            unitLabel = "Stück", netUnitPrice = BigDecimal("12.00"), taxRate = TaxRate.STANDARD_19,
        )
        val orderId = orderRepo.save(Order(customerId = customerId), listOf(line))
        val deliveryNoteRepo = DeliveryNoteRepository(db, db.deliveryNoteDao(), db.deliveryNoteLineItemDao(), db.orderLineItemDao())
        deliveryNoteRepo.create(orderId, LocalDate.of(2026, 1, 1))

        practiceDataRepo.wipeAllPracticeData()

        assertNull(db.orderDao().getById(orderId))
        assertEquals(0, db.deliveryNoteDao().getForOrder(orderId).size)
    }

    @Test
    fun `the lock engages the moment a real invoice is finalized and is never re-enabled`() = runTest {
        assertFalse(practiceDataRepo.isDeletionLocked())

        val customerId = insertCustomer("Echter Kunde GmbH")
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Test", quantity = BigDecimal("1"),
            unitLabel = "Stück", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        val finalized = invoiceRepo.finalize(draftId, LocalDate.of(2026, 1, 1))

        assertTrue(practiceDataRepo.isDeletionLocked())

        invoiceRepo.cancel(finalized.id, LocalDate.of(2026, 1, 2))
        assertTrue("cancelling the real invoice must never re-enable deletion", practiceDataRepo.isDeletionLocked())

        assertThrows(PracticeDataDeletionLockedException::class.java) {
            runBlocking { practiceDataRepo.wipeAllPracticeData() }
        }
    }

    @Test
    fun `finalizing an invoice for a practice customer never engages the lock`() = runTest {
        val customerId = insertCustomer("Testkunde – Müller")
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Test", quantity = BigDecimal("1"),
            unitLabel = "Stück", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        invoiceRepo.finalize(draftId, LocalDate.of(2026, 1, 1))

        assertFalse(practiceDataRepo.isDeletionLocked())
        practiceDataRepo.wipeAllPracticeData()
    }

    @Test
    fun `loading sample data creates three practice customers and two draft invoices, wipeable afterward`() = runTest {
        practiceDataRepo.loadSampleData(LocalDate.of(2027, 1, 1))

        assertEquals(3, practiceDataRepo.countPracticeCustomers())
        val draftInvoices = db.invoiceDao().getAll().filter { it.status == de.hanseat.core.model.InvoiceStatus.DRAFT }
        assertEquals(2, draftInvoices.size)

        val removed = practiceDataRepo.wipeAllPracticeData()
        assertEquals(3, removed)
        assertEquals(0, practiceDataRepo.countPracticeCustomers())
    }
}
