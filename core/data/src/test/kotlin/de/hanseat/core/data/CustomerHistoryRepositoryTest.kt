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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomerHistoryRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var historyRepo: CustomerHistoryRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var customerId: Long = 0
    private var otherCustomerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        historyRepo = CustomerHistoryRepository(db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao())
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
            customerId = insertCustomer("Kunde A")
            otherCustomerId = insertCustomer("Kunde B")
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun insertCustomer(name: String) = db.customerDao().insert(
        CustomerEntity(
            name = name, street = "Weg", houseNumber = "2", postalCode = "54321",
            city = "Hamburg", country = "DE", email = null, phone = null, vatId = null,
            taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
        ),
    )

    private suspend fun finalizeInvoice(forCustomer: Long, netAmount: BigDecimal, date: LocalDate): Invoice {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = netAmount, taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = forCustomer, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `a customer with no invoices has an empty history`() = runTest {
        val history = historyRepo.forCustomer(customerId)
        assertEquals(0, history.invoiceRows.size)
        assertEquals(BigDecimal.ZERO.setScale(2), history.totals.totalOpen.setScale(2))
    }

    @Test
    fun `only invoices belonging to this customer are included`() = runTest {
        finalizeInvoice(customerId, BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        finalizeInvoice(otherCustomerId, BigDecimal("500.00"), LocalDate.of(2027, 1, 10))

        val history = historyRepo.forCustomer(customerId, LocalDate.of(2027, 6, 1))
        assertEquals(1, history.invoiceRows.size)
        assertEquals(BigDecimal("119.00"), history.invoiceRows.single().gross)
    }

    @Test
    fun `a payment recorded on an invoice is reflected in the customer's open total`() = runTest {
        val finalized = finalizeInvoice(customerId, BigDecimal("100.00"), LocalDate.of(2027, 1, 10))
        db.paymentDao().insert(PaymentEntity(invoiceId = finalized.id, amount = BigDecimal("50.00"), date = LocalDate.of(2027, 1, 15), note = null))

        val history = historyRepo.forCustomer(customerId, LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal("69.00"), history.totals.totalOpen)
    }
}
