package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.InvoiceNotOverdueException
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.ReminderLimitReachedException
import de.hanseat.core.model.ReminderStage
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReminderRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var finalizedInvoiceId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        reminderRepo = ReminderRepository(db, db.reminderDao(), db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao())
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
            val draftId = invoiceRepo.saveDraft(
                Invoice(customerId = customerId, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
                listOf(line),
            )
            invoiceRepo.finalize(draftId, LocalDate.of(2027, 1, 1))
            finalizedInvoiceId = draftId
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `creating a reminder is refused before the invoice is overdue`() = runTest {
        assertThrows(InvoiceNotOverdueException::class.java) {
            runBlocking {
                reminderRepo.create(finalizedInvoiceId, BigDecimal("5.00"), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 1, 10))
            }
        }
    }

    @Test
    fun `the first reminder is a payment reminder and freezes fee and open amount`() = runTest {
        val reminder = reminderRepo.create(finalizedInvoiceId, BigDecimal("5.00"), LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 1))
        assertEquals(ReminderStage.PAYMENT_REMINDER, reminder.stage)
        assertEquals(BigDecimal("5.00"), reminder.fee)
        assertEquals(BigDecimal("119.00"), reminder.openAmountAsPrinted)
    }

    @Test
    fun `reminders escalate in order and are capped at three`() = runTest {
        val first = reminderRepo.create(finalizedInvoiceId, BigDecimal.ZERO, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 1))
        val second = reminderRepo.create(finalizedInvoiceId, BigDecimal("5.00"), LocalDate.of(2027, 3, 1), LocalDate.of(2027, 2, 16))
        val third = reminderRepo.create(finalizedInvoiceId, BigDecimal("10.00"), LocalDate.of(2027, 3, 15), LocalDate.of(2027, 3, 2))

        assertEquals(ReminderStage.PAYMENT_REMINDER, first.stage)
        assertEquals(ReminderStage.FIRST_REMINDER, second.stage)
        assertEquals(ReminderStage.SECOND_REMINDER, third.stage)

        assertThrows(ReminderLimitReachedException::class.java) {
            runBlocking {
                reminderRepo.create(finalizedInvoiceId, BigDecimal("15.00"), LocalDate.of(2027, 4, 1), LocalDate.of(2027, 3, 20))
            }
        }
    }

    @Test
    fun `a later payment never changes an already-created reminder's printed amount`() = runTest {
        val reminder = reminderRepo.create(finalizedInvoiceId, BigDecimal.ZERO, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 1))
        PaymentRepository(db.paymentDao()).record(finalizedInvoiceId, BigDecimal("50.00"), LocalDate.of(2027, 2, 5), null)

        val reloaded = reminderRepo.getForInvoice(finalizedInvoiceId).first()
        assertEquals(reminder.openAmountAsPrinted, reloaded.openAmountAsPrinted)
        assertEquals(BigDecimal("119.00"), reloaded.openAmountAsPrinted)
    }
}
