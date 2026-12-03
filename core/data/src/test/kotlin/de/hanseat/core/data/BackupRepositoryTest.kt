package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.Instant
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
class BackupRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var backupRepo: BackupRepository
    private lateinit var invoiceRepo: InvoiceRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        backupRepo = BackupRepository(db.invoiceDao(), db.customerDao(), db.businessProfileDao())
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
    fun tearDown() = db.close()

    private suspend fun finalizeInvoice(date: LocalDate): Invoice {
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Leistung", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("100.00"), taxRate = TaxRate.STANDARD_19,
        )
        val draftId = invoiceRepo.saveDraft(
            Invoice(customerId = customerId, invoiceDate = date, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14),
            listOf(line),
        )
        return invoiceRepo.finalize(draftId, date)
    }

    @Test
    fun `an empty database produces a manifest with zero counts and no last number`() = runTest {
        val manifest = backupRepo.currentManifest(Instant.ofEpochSecond(1000))
        assertEquals("Test GmbH", manifest.businessName)
        assertEquals(1, manifest.customerCount)
        assertEquals(0, manifest.finalizedInvoiceCount)
        assertEquals(null, manifest.lastInvoiceNumber)
    }

    @Test
    fun `the manifest reflects finalized and draft invoice counts separately`() = runTest {
        finalizeInvoice(LocalDate.of(2027, 1, 1))
        finalizeInvoice(LocalDate.of(2027, 1, 2))
        val line = InvoiceLineItem(
            invoiceId = 0, displayOrder = 0, description = "Entwurf", quantity = BigDecimal.ONE,
            unitLabel = "pauschal", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        )
        invoiceRepo.saveDraft(Invoice(customerId = customerId), listOf(line))

        val manifest = backupRepo.currentManifest()
        assertEquals(2, manifest.finalizedInvoiceCount)
        assertEquals(1, manifest.draftInvoiceCount)
        assertEquals("2027-002", manifest.lastInvoiceNumber)
    }

    @Test
    fun `comparing to a backup with fewer finalized invoices flags the loss`() = runTest {
        finalizeInvoice(LocalDate.of(2027, 1, 1))
        finalizeInvoice(LocalDate.of(2027, 1, 2))
        val currentManifest = backupRepo.currentManifest()

        val olderBackupManifest = currentManifest.copy(finalizedInvoiceCount = 1)
        val comparison = backupRepo.compareToCurrent(olderBackupManifest)
        assertTrue(comparison.wouldLoseFinalizedInvoices)
    }

    @Test
    fun `comparing to a backup with the same or more finalized invoices does not flag a loss`() = runTest {
        finalizeInvoice(LocalDate.of(2027, 1, 1))
        val currentManifest = backupRepo.currentManifest()

        val comparison = backupRepo.compareToCurrent(currentManifest)
        assertFalse(comparison.wouldLoseFinalizedInvoices)
    }
}
