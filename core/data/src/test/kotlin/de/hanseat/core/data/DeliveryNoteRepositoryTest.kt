package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderLineItem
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
class DeliveryNoteRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var deliveryNoteRepo: DeliveryNoteRepository
    private var orderId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        deliveryNoteRepo = DeliveryNoteRepository(db, db.deliveryNoteDao(), db.deliveryNoteLineItemDao(), db.orderLineItemDao())
        runBlocking {
            val customerId = db.customerDao().insert(
                CustomerEntity(
                    name = "Kunde", street = "Weg", houseNumber = "2", postalCode = "54321",
                    city = "Hamburg", country = "DE", email = null, phone = null, vatId = null,
                    taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = "10001", buyerReference = null,
                ),
            )
            orderId = db.orderDao().insert(Order(customerId = customerId).toEntity())
            db.orderLineItemDao().insertAll(
                listOf(
                    OrderLineItem(
                        orderId = orderId, displayOrder = 0, description = "Material", quantity = BigDecimal("5"),
                        unitLabel = "Stück", netUnitPrice = BigDecimal("12.00"), taxRate = TaxRate.STANDARD_19,
                    ).toEntity(),
                ),
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `creating a delivery note carries the order's quantities and units but no prices`() = runTest {
        val noteId = deliveryNoteRepo.create(orderId, LocalDate.of(2027, 1, 20))
        val (note, lines) = deliveryNoteRepo.getWithLineItems(noteId)!!

        assertEquals("LS-$orderId", note.number)
        assertEquals(1, lines.size)
        assertEquals("Material", lines[0].description)
        assertEquals(BigDecimal("5"), lines[0].quantity)
        assertEquals("Stück", lines[0].unitLabel)
    }

    @Test
    fun `a second delivery note for the same order gets the same stable number`() = runTest {
        val firstId = deliveryNoteRepo.create(orderId, LocalDate.of(2027, 1, 20))
        val secondId = deliveryNoteRepo.create(orderId, LocalDate.of(2027, 1, 22))

        val firstNumber = deliveryNoteRepo.getWithLineItems(firstId)!!.first.number
        val secondNumber = deliveryNoteRepo.getWithLineItems(secondId)!!.first.number
        assertEquals(firstNumber, secondNumber)
    }
}
