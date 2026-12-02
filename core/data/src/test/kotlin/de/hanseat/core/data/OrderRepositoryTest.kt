package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderDisplayStatus
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.deriveOrderDisplayStatus
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrderRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var orderRepo: OrderRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        orderRepo = OrderRepository(
            db, db.orderDao(), db.orderLineItemDao(), db.businessProfileDao(),
            db.invoiceDao(), db.invoiceLineItemDao(),
        )
        runBlocking {
            db.appSettingsDao().ensureRowExists()
            db.businessProfileDao().ensureRowExists()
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

    private fun sampleLine() = OrderLineItem(
        orderId = 0, displayOrder = 0, description = "Material", quantity = BigDecimal("5"),
        unitLabel = "Stück", netUnitPrice = BigDecimal("12.00"), taxRate = TaxRate.STANDARD_19,
    )

    private fun draftOrder() = Order(customerId = customerId)

    @Test
    fun `saving an order persists header and lines`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        val loaded = orderRepo.getWithLineItems(id)!!
        assertEquals(1, loaded.lineItems.size)
        assertEquals(OrderDisplayStatus.OPEN, deriveOrderDisplayStatus(loaded.order))
    }

    @Test
    fun `confirming an order creates a draft invoice and freezes a line item snapshot`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        val confirmed = orderRepo.confirm(id, LocalDate.of(2027, 1, 10))

        assertNotNull(confirmed.invoiceId)
        assertEquals(LocalDate.of(2027, 1, 10), confirmed.confirmedAt)
        assertEquals(OrderDisplayStatus.CONFIRMED, deriveOrderDisplayStatus(confirmed))

        val invoice = db.invoiceDao().getById(confirmed.invoiceId!!)!!
        assertEquals(InvoiceStatus.DRAFT, invoice.status)
        assertEquals(id, invoice.sourceOrderId)
        val invoiceLines = db.invoiceLineItemDao().getForInvoice(invoice.id)
        assertEquals(1, invoiceLines.size)
        assertEquals(BigDecimal("12.00"), invoiceLines[0].netUnitPrice)
    }

    @Test
    fun `confirming twice never changes the invoice id or the confirmation date`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        val first = orderRepo.confirm(id, LocalDate.of(2027, 1, 10))
        val second = orderRepo.confirm(id, LocalDate.of(2027, 2, 1))

        assertEquals(first.invoiceId, second.invoiceId)
        assertEquals(first.confirmedAt, second.confirmedAt)
    }

    @Test
    fun `editing an order's lines after confirmation is detected against the frozen snapshot`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        orderRepo.confirm(id, LocalDate.of(2027, 1, 10))

        assertFalse(orderRepo.changedLineItemsSinceInvoiceCreation(id))

        orderRepo.save(
            Order(id = id, customerId = customerId),
            listOf(sampleLine().copy(quantity = BigDecimal("8"))),
        )

        assertTrue(orderRepo.changedLineItemsSinceInvoiceCreation(id))

        val stillHasOriginalInvoiceId = orderRepo.getWithLineItems(id)!!.order.invoiceId
        assertNotNull(stillHasOriginalInvoiceId)
    }

    @Test
    fun `stage dates are independent and each set at most once`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        orderRepo.markOnTheWay(id, LocalDate.of(2027, 1, 15))
        val delivered = orderRepo.markDelivered(id, LocalDate.of(2027, 1, 20))

        assertNull(delivered.confirmedAt)
        assertEquals(LocalDate.of(2027, 1, 15), delivered.onTheWayAt)
        assertEquals(LocalDate.of(2027, 1, 20), delivered.deliveredAt)
        assertEquals(OrderDisplayStatus.DELIVERED, deriveOrderDisplayStatus(delivered))

        val deliveredAgain = orderRepo.markDelivered(id, LocalDate.of(2027, 3, 1))
        assertEquals(LocalDate.of(2027, 1, 20), deliveredAgain.deliveredAt)
    }

    @Test
    fun `cancellation overrides every other derived status`() = runTest {
        val id = orderRepo.save(draftOrder(), listOf(sampleLine()))
        orderRepo.markDelivered(id, LocalDate.of(2027, 1, 20))
        val cancelled = orderRepo.cancel(id, LocalDate.of(2027, 1, 25))

        assertEquals(OrderDisplayStatus.CANCELLED, deriveOrderDisplayStatus(cancelled))
    }
}
