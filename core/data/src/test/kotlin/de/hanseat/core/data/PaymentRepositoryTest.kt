package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.PaymentStatus
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.derivePaymentStatus
import de.hanseat.core.model.invoiceDueDate
import de.hanseat.core.model.openAmount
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
class PaymentRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var invoiceRepo: InvoiceRepository
    private lateinit var paymentRepo: PaymentRepository
    private var invoiceId: Long = 0
    private lateinit var finalized: Invoice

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
            val customerId = db.customerDao().insert(
                CustomerEntity(
                    name = "Kunde", street = "Weg", houseNumber = "2", postalCode = "54321",
                    city = "Hamburg", country = "DE", email = null, phone = null, vatId = null,
                    taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = "10001", buyerReference = null,
                ),
            )
            val line = InvoiceLineItem(
                invoiceId = 0, displayOrder = 0, description = "Arbeit", quantity = BigDecimal("2"),
                unitLabel = "Stunde", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
            )
            invoiceId = invoiceRepo.saveDraft(
                Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
                listOf(line),
            )
            finalized = invoiceRepo.finalize(invoiceId, LocalDate.of(2027, 1, 10))
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `recording a payment makes it retrievable for that invoice`() = runTest {
        paymentRepo.record(invoiceId, BigDecimal("50.00"), LocalDate.of(2027, 1, 15), "Anzahlung")
        val payments = paymentRepo.getForInvoice(invoiceId)
        assertEquals(1, payments.size)
        assertEquals(BigDecimal("50.00"), payments[0].amount)
    }

    @Test
    fun `a partial payment derives PARTIALLY_PAID before the due date`() = runTest {
        paymentRepo.record(invoiceId, BigDecimal("50.00"), LocalDate.of(2027, 1, 15), null)
        val paid = paymentRepo.getForInvoice(invoiceId).sumOf { it.amount }
        val due = invoiceDueDate(finalized)

        assertEquals(PaymentStatus.PARTIALLY_PAID, derivePaymentStatus(BigDecimal("119.00"), paid, due, LocalDate.of(2027, 1, 20)))
        assertEquals(BigDecimal("69.00"), openAmount(BigDecimal("119.00"), paid))
    }

    @Test
    fun `a full payment derives FULLY_PAID`() = runTest {
        paymentRepo.record(invoiceId, BigDecimal("119.00"), LocalDate.of(2027, 1, 20), null)
        val paid = paymentRepo.getForInvoice(invoiceId).sumOf { it.amount }
        val due = invoiceDueDate(finalized)

        assertEquals(PaymentStatus.FULLY_PAID, derivePaymentStatus(BigDecimal("119.00"), paid, due, LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun `removing a payment drops it back to the amount still open`() = runTest {
        val payments = run {
            paymentRepo.record(invoiceId, BigDecimal("119.00"), LocalDate.of(2027, 1, 20), null)
            paymentRepo.getForInvoice(invoiceId)
        }
        assertEquals(1, payments.size)

        paymentRepo.remove(payments[0])
        val remaining = paymentRepo.getForInvoice(invoiceId)
        assertTrue(remaining.isEmpty())

        val due = invoiceDueDate(finalized)
        assertEquals(PaymentStatus.OVERDUE, derivePaymentStatus(BigDecimal("119.00"), BigDecimal.ZERO, due, LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun `an overdue invoice with no payments is OVERDUE past the due date`() = runTest {
        val due = invoiceDueDate(finalized)
        assertEquals(LocalDate.of(2027, 1, 24), due)
        assertEquals(PaymentStatus.OVERDUE, derivePaymentStatus(BigDecimal("119.00"), BigDecimal.ZERO, due, LocalDate.of(2027, 1, 25)))
    }
}
