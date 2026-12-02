package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.Offer
import de.hanseat.core.model.OfferLineItem
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderLineItem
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
class HomeRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var homeRepo: HomeRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private lateinit var offerRepo: OfferRepository
    private lateinit var orderRepo: OrderRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        homeRepo = HomeRepository(
            db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(), db.customerDao(),
            db.offerDao(), db.orderDao(), db.reminderDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        offerRepo = OfferRepository(
            db, db.offerDao(), db.offerLineItemDao(), db.businessProfileDao(), db.appSettingsDao(),
            db.invoiceDao(), db.invoiceLineItemDao(),
        )
        orderRepo = OrderRepository(
            db, db.orderDao(), db.orderLineItemDao(), db.businessProfileDao(), db.invoiceDao(), db.invoiceLineItemDao(),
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

    private suspend fun finalizeInvoice(gross: BigDecimal, date: LocalDate, dueInDays: Int = 14): Invoice {
        val net = gross.divide(BigDecimal("1.19"), 2, java.math.RoundingMode.HALF_UP)
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = net, taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = dueInDays),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `a database with just one customer and no documents only shows the backup warning`() = runTest {
        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.isEmptyInstall.not())
        assertEquals(1, report.toDoItems.size)
        assertEquals(HomeToDoKind.BACKUP_NOT_SET_UP, report.toDoItems.single().kind)
        assertEquals(BigDecimal.ZERO, report.thisYearTurnoverGross)
    }

    @Test
    fun `a database with no customers, invoices, offers or orders at all is an empty install`() = runTest {
        val freshDb = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        val freshRepo = HomeRepository(
            freshDb.invoiceDao(), freshDb.invoiceLineItemDao(), freshDb.paymentDao(), freshDb.customerDao(),
            freshDb.offerDao(), freshDb.orderDao(), freshDb.reminderDao(), freshDb.businessProfileDao(), freshDb.appSettingsDao(),
        )
        freshDb.appSettingsDao().ensureRowExists()
        freshDb.businessProfileDao().ensureRowExists()

        val report = freshRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.isEmptyInstall)
        freshDb.close()
    }

    @Test
    fun `an unfinished draft shows up as a to-do`() = runTest {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("100.00"), taxRate = TaxRate.STANDARD_19,
        )
        invoiceRepo.saveDraft(Invoice(customerId = customerId), listOf(line))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.toDoItems.any { it.kind == HomeToDoKind.DRAFT_INVOICE })
        assertTrue(report.isEmptyInstall.not())
    }

    @Test
    fun `an overdue finalized invoice reports its stage and open amount`() = runTest {
        finalizeInvoice(BigDecimal("238.00"), LocalDate.of(2027, 1, 1), dueInDays = 7)

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        val overdue = report.toDoItems.single { it.kind == HomeToDoKind.OVERDUE_INVOICE }
        assertTrue(overdue.label.contains("Zahlungserinnerung fällig"))
        assertTrue(overdue.label.contains("238.00"))
    }

    @Test
    fun `a fully paid invoice is never reported as overdue`() = runTest {
        val invoice = finalizeInvoice(BigDecimal("238.00"), LocalDate.of(2027, 1, 1), dueInDays = 7)
        db.paymentDao().insert(PaymentEntity(invoiceId = invoice.id, amount = BigDecimal("238.00"), date = LocalDate.of(2027, 1, 5), note = null))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.toDoItems.none { it.kind == HomeToDoKind.OVERDUE_INVOICE })
    }

    @Test
    fun `this year's turnover sums gross totals of finalized invoices and tracks what's still open`() = runTest {
        val invoice = finalizeInvoice(BigDecimal("238.00"), LocalDate.of(2027, 1, 10))
        finalizeInvoice(BigDecimal("119.00"), LocalDate.of(2027, 2, 10))
        db.paymentDao().insert(PaymentEntity(invoiceId = invoice.id, amount = BigDecimal("238.00"), date = LocalDate.of(2027, 1, 12), note = null))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal("357.00"), report.thisYearTurnoverGross)
        assertEquals(BigDecimal("119.00"), report.thisYearOpenAmount)
    }

    @Test
    fun `a practice-data customer's invoices never count toward turnover or the to-do list`() = runTest {
        val practiceCustomerId = db.customerDao().insert(
            CustomerEntity(
                name = "Testkunde – Müller", street = "Weg", houseNumber = "3", postalCode = "11111",
                city = "Köln", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = "10002", buyerReference = null,
            ),
        )
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Test", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("500.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = practiceCustomerId, invoiceDate = LocalDate.of(2027, 1, 1), paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 1),
            listOf(line),
        )
        invoiceRepo.finalize(draftId, LocalDate.of(2027, 1, 1))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(BigDecimal.ZERO, report.thisYearTurnoverGross)
        assertTrue(report.toDoItems.none { it.kind == HomeToDoKind.OVERDUE_INVOICE })
    }

    @Test
    fun `an order confirmed but not yet delivered shows up as a to-do`() = runTest {
        val line = OrderLineItem(
            orderId = 0, displayOrder = 0, description = "Lieferung", quantity = BigDecimal.ONE,
            unitLabel = "Stk", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val orderId = orderRepo.save(Order(customerId = customerId), listOf(line))
        orderRepo.confirm(orderId, LocalDate.of(2027, 6, 1))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.toDoItems.any { it.kind == HomeToDoKind.ORDER_UNDELIVERED })
    }

    @Test
    fun `a delivered order is no longer a to-do`() = runTest {
        val line = OrderLineItem(
            orderId = 0, displayOrder = 0, description = "Lieferung", quantity = BigDecimal.ONE,
            unitLabel = "Stk", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val orderId = orderRepo.save(Order(customerId = customerId), listOf(line))
        orderRepo.confirm(orderId, LocalDate.of(2027, 6, 1))
        orderRepo.markOnTheWay(orderId, LocalDate.of(2027, 6, 2))
        orderRepo.markDelivered(orderId, LocalDate.of(2027, 6, 3))

        val report = homeRepo.report(LocalDate.of(2027, 6, 5))
        assertTrue(report.toDoItems.none { it.kind == HomeToDoKind.ORDER_UNDELIVERED })
    }

    @Test
    fun `a finished offer expiring within 7 days is a to-do, one expiring later is not`() = runTest {
        val business = db.businessProfileDao().get()!!.copy(offerDefaultValidityDays = 5)
        db.businessProfileDao().update(business)
        val line = OfferLineItem(
            offerId = 0, displayOrder = 0, description = "Angebot", quantity = BigDecimal.ONE,
            unitLabel = "Stk", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        val soonOfferId = offerRepo.saveDraft(Offer(customerId = customerId), listOf(line))
        offerRepo.finish(soonOfferId, LocalDate.of(2027, 6, 1))

        val laterBusiness = db.businessProfileDao().get()!!.copy(offerDefaultValidityDays = 30)
        db.businessProfileDao().update(laterBusiness)
        val laterOfferId = offerRepo.saveDraft(Offer(customerId = customerId), listOf(line))
        offerRepo.finish(laterOfferId, LocalDate.of(2027, 6, 1))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        val expiring = report.toDoItems.filter { it.kind == HomeToDoKind.OFFER_EXPIRING_SOON }
        assertEquals(1, expiring.size)
        assertEquals(soonOfferId, expiring.single().offerId)
    }

    @Test
    fun `backup not configured is reported ahead of a failed backup`() = runTest {
        val settings = db.appSettingsDao().get()!!.copy(
            backupDestinationUri = "content://backup",
            lastSuccessfulBackupAtEpochSeconds = 1000L,
            lastBackupFailedAtEpochSeconds = 2000L,
        )
        db.appSettingsDao().update(settings)

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals(HomeToDoKind.BACKUP_FAILED, report.toDoItems.first().kind)
    }

    @Test
    fun `a backup that succeeded after an earlier failure clears the warning`() = runTest {
        val settings = db.appSettingsDao().get()!!.copy(
            backupDestinationUri = "content://backup",
            lastBackupFailedAtEpochSeconds = 1000L,
            lastSuccessfulBackupAtEpochSeconds = 2000L,
        )
        db.appSettingsDao().update(settings)

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertTrue(report.toDoItems.none { it.kind == HomeToDoKind.BACKUP_FAILED || it.kind == HomeToDoKind.BACKUP_NOT_SET_UP })
    }

    @Test
    fun `the next invoice number preview reflects already-issued numbers`() = runTest {
        finalizeInvoice(BigDecimal("119.00"), LocalDate.of(2027, 1, 10))

        val report = homeRepo.report(LocalDate.of(2027, 6, 1))
        assertEquals("2027-002", report.nextInvoiceNumberPreview)
    }
}
