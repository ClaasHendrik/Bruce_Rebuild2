package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.Customer
import de.hanseat.core.model.CustomerHasInvoicesException
import de.hanseat.core.model.DuplicateCustomerNumberException
import de.hanseat.core.model.InvalidPostalCodeException
import de.hanseat.core.model.InvalidVatIdException
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.PaymentTermsMode
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomerRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var repository: CustomerRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        repository = CustomerRepository(db.customerDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleCustomer(customerNumber: String? = "10001") = Customer(
        name = "Müller GmbH",
        street = "Musterstraße",
        houseNumber = "1",
        postalCode = "12345",
        city = "Berlin",
        email = "info@mueller.example",
        phone = "0123 456789",
        notes = "VIP customer",
        customerNumber = customerNumber,
    )

    @Test
    fun `duplicate customer number is refused`() = runTest {
        repository.insert(sampleCustomer(customerNumber = "10001"))

        assertThrows(DuplicateCustomerNumberException::class.java) {
            runBlockingTest { repository.insert(sampleCustomer(customerNumber = "10001")) }
        }
    }

    @Test
    fun `malformed German postal code is refused`() = runTest {
        assertThrows(InvalidPostalCodeException::class.java) {
            runBlockingTest { repository.insert(sampleCustomer().copy(postalCode = "1234")) }
        }
    }

    @Test
    fun `malformed VAT ID is refused`() = runTest {
        assertThrows(InvalidVatIdException::class.java) {
            runBlockingTest { repository.insert(sampleCustomer().copy(vatId = "DE12345678")) }
        }
    }

    @Test
    fun `deleting a customer with an invoice throws a domain exception naming the count`() = runTest {
        val id = repository.insert(sampleCustomer())
        db.invoiceDao().insert(
            Invoice(customerId = id, invoiceDate = LocalDate.of(2026, 1, 1), paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS)
                .toEntity(),
        )
        val stored = repository.getById(id)!!

        val ex = assertThrows(CustomerHasInvoicesException::class.java) {
            runBlockingTest { repository.delete(stored) }
        }
        assertEquals(1, ex.invoiceCount)
    }

    @Test
    fun `anonymise clears exactly email, phone and notes`() = runTest {
        val id = repository.insert(sampleCustomer())
        val stored = repository.getById(id)!!

        repository.anonymize(stored)

        val reloaded = repository.getById(id)!!
        assertNull(reloaded.email)
        assertNull(reloaded.phone)
        assertEquals("", reloaded.notes)
        // Everything else survives.
        assertEquals(stored.name, reloaded.name)
        assertEquals(stored.street, reloaded.street)
        assertEquals(stored.customerNumber, reloaded.customerNumber)
    }
}

/** A plain blocking call for assertions inside [assertThrows]'s non-suspend lambda. */
private fun runBlockingTest(block: suspend () -> Unit) = kotlinx.coroutines.runBlocking { block() }
