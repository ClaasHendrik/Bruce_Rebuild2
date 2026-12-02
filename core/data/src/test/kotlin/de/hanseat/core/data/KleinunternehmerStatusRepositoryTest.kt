package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.KleinunternehmerLimits
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KleinunternehmerStatusRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var statusRepo: KleinunternehmerStatusRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        statusRepo = KleinunternehmerStatusRepository(db.invoiceDao(), db.invoiceLineItemDao(), db.customerDao())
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
    fun tearDown() {
        db.close()
    }

    private suspend fun finalizeInvoice(netAmount: BigDecimal, date: LocalDate): Invoice {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = netAmount, taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `an empty year reports zero turnover and full headroom`() = runTest {
        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal.ZERO, report.currentYearNetTurnover)
        assertEquals(KleinunternehmerLimits.CURRENT_YEAR_LIMIT, report.remainingUntilCurrentYearCap)
        assertFalse(report.hasCrossedCurrentYearCap)
        assertTrue(report.isPriorYearEligible)
    }

    @Test
    fun `current year turnover sums net totals of finalized invoices`() = runTest {
        finalizeInvoice(BigDecimal("1000.00"), LocalDate.of(2027, 1, 10))
        finalizeInvoice(BigDecimal("2000.00"), LocalDate.of(2027, 2, 10))

        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal("3000.00"), report.currentYearNetTurnover)
    }

    @Test
    fun `crossing 100000 net in the current year is detected`() = runTest {
        finalizeInvoice(BigDecimal("60000.00"), LocalDate.of(2027, 1, 10))
        finalizeInvoice(BigDecimal("50000.00"), LocalDate.of(2027, 2, 10))

        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.hasCrossedCurrentYearCap)
        assertEquals(BigDecimal.ZERO, report.remainingUntilCurrentYearCap)
    }

    @Test
    fun `a cancelled invoice never counts toward turnover`() = runTest {
        val finalized = finalizeInvoice(BigDecimal("5000.00"), LocalDate.of(2027, 1, 10))
        invoiceRepo.cancel(finalized.id, LocalDate.of(2027, 1, 15))

        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal.ZERO, report.currentYearNetTurnover)
    }

    @Test
    fun `an invoice for a practice-data customer never counts toward turnover`() = runTest {
        val practiceCustomerId = db.customerDao().insert(
            CustomerEntity(
                name = "Testkunde – Müller", street = "Weg", houseNumber = "3", postalCode = "11111",
                city = "Köln", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = "10002", buyerReference = null,
            ),
        )
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Test", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("9000.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = practiceCustomerId, invoiceDate = LocalDate.of(2027, 1, 10), paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        invoiceRepo.finalize(draftId, LocalDate.of(2027, 1, 10))

        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal.ZERO, report.currentYearNetTurnover)
    }

    @Test
    fun `a retroactive entry's gross total counts as net turnover`() = runTest {
        invoiceRepo.createRetroactive(
            customerId = customerId, invoiceDate = LocalDate.of(2027, 3, 1), originalNumber = "RE-1",
            grossTotal = BigDecimal("4000.00"), attachmentPath = null,
        )

        val report = statusRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal("4000.00"), report.currentYearNetTurnover)
    }

    @Test
    fun `last year's turnover is checked independently against the 25000 limit`() = runTest {
        finalizeInvoice(BigDecimal("30000.00"), LocalDate.of(2026, 6, 1))

        val report = statusRepo.report(LocalDate.of(2027, 1, 15))
        assertEquals(2026, report.priorYear)
        assertEquals(BigDecimal("30000.00"), report.priorYearNetTurnover)
        assertFalse(report.isPriorYearEligible)
    }
}
