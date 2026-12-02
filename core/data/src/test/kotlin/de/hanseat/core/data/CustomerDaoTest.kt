package de.hanseat.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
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
class CustomerDaoTest {
    private lateinit var db: HanseatDatabase

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
    }

    @After
    fun closeDb() {
        db.close()
    }

    private fun sampleCustomer() = CustomerEntity(
        name = "Müller GmbH",
        street = "Musterstraße",
        houseNumber = "12a",
        postalCode = "12345",
        city = "Berlin",
        country = "DE",
        email = "info@mueller.example",
        phone = null,
        vatId = "DE123456789",
        taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS,
        notes = "",
        customerNumber = "10001",
        buyerReference = null,
    )

    @Test
    fun `insert and read a customer round-trips every field`() = runTest {
        val id = db.customerDao().insert(sampleCustomer())

        val loaded = db.customerDao().getById(id)

        assertEquals(sampleCustomer().copy(id = id), loaded)
    }

    @Test
    fun `deleting a customer referenced by an invoice is refused at the data layer`() = runTest {
        val customerId = db.customerDao().insert(sampleCustomer())
        val invoice = InvoiceEntity(
            customerId = customerId,
            templateId = null,
            status = de.hanseat.core.model.InvoiceStatus.DRAFT,
            number = null,
            invoiceDate = LocalDate.of(2026, 1, 1),
            dateOfSupply = LocalDate.of(2026, 1, 1),
            discountPercent = java.math.BigDecimal.ZERO,
            deliveryAddress = null,
            paymentTermsMode = de.hanseat.core.model.PaymentTermsMode.DUE_IN_DAYS,
            dueInDays = 14,
            installmentPlan = null,
            internalNotes = "",
            isKleinbetragsrechnung = false,
            frozenCustomer = null,
            frozenBusiness = null,
            cancelsInvoiceId = null,
            isRetroactiveImport = false,
            retroactiveOriginalNumber = null,
            retroactiveGrossTotal = null,
            retroactiveAttachmentPath = null,
            sourceOrderId = null,
            sourceOfferId = null,
        )
        db.invoiceDao().insert(invoice)
        val stored = db.customerDao().getById(customerId)!!

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.customerDao().delete(stored) }
        }
    }
}
