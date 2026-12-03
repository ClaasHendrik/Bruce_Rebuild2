package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.Offer
import de.hanseat.core.model.OfferLineItem
import de.hanseat.core.model.OfferNotAcceptedException
import de.hanseat.core.model.OfferNotDecidableException
import de.hanseat.core.model.OfferNotDraftException
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfferRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var offerRepo: OfferRepository
    private var customerId: Long = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        offerRepo = OfferRepository(
            db, db.offerDao(), db.offerLineItemDao(), db.businessProfileDao(), db.appSettingsDao(),
            db.invoiceDao(), db.invoiceLineItemDao(),
        )
        runBlocking {
            db.appSettingsDao().ensureRowExists()
            db.businessProfileDao().ensureRowExists()
            val business = db.businessProfileDao().get()!!.copy(
                companyName = "Test GmbH", street = "Musterweg", houseNumber = "1",
                postalCode = "12345", city = "Berlin", taxNumber = "12/345/67890",
                offerDefaultValidityDays = 30,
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

    private fun sampleLine() = OfferLineItem(
        offerId = 0, displayOrder = 0, description = "Beratung", quantity = BigDecimal("3"),
        unitLabel = "Stunde", netUnitPrice = BigDecimal("80.00"), taxRate = TaxRate.STANDARD_19,
    )

    private fun draftOffer() = Offer(customerId = customerId)

    @Test
    fun `create and save a draft`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        val loaded = offerRepo.getWithLineItems(id)!!
        assertEquals(OfferStatus.DRAFT, loaded.offer.status)
        assertEquals(1, loaded.lineItems.size)
        assertNull(loaded.offer.number)
    }

    @Test
    fun `finishing assigns an AN-prefixed number and sets validity from the business default`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        val finished = offerRepo.finish(id, LocalDate.of(2027, 3, 1))

        assertEquals("AN-2027-001", finished.number)
        assertEquals(OfferStatus.FINISHED, finished.status)
        assertEquals(LocalDate.of(2027, 3, 31), finished.validUntil)
    }

    @Test
    fun `finishing a draft with its own intended validity span shifts that span onto the finish date`() = runTest {
        val draft = draftOffer().copy(offerDate = LocalDate.of(2027, 3, 1), validUntil = LocalDate.of(2027, 3, 31))
        val id = offerRepo.saveDraft(draft, listOf(sampleLine()))
        val finished = offerRepo.finish(id, LocalDate.of(2027, 3, 5))

        assertEquals(LocalDate.of(2027, 3, 5), finished.offerDate)
        assertEquals(LocalDate.of(2027, 4, 4), finished.validUntil)
    }

    @Test
    fun `a finished offer is no longer a draft and cannot be edited or deleted`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        offerRepo.finish(id, LocalDate.of(2027, 1, 1))

        assertThrows(OfferNotDraftException::class.java) {
            runBlocking { offerRepo.saveDraft(Offer(id = id, customerId = customerId, internalNotes = "x"), listOf(sampleLine())) }
        }
        assertThrows(OfferNotDraftException::class.java) {
            runBlocking { offerRepo.deleteDraft(id) }
        }
    }

    @Test
    fun `accepting a draft offer is refused`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        assertThrows(OfferNotDecidableException::class.java) {
            runBlocking { offerRepo.accept(id) }
        }
    }

    @Test
    fun `accept and reject are terminal decisions`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        offerRepo.finish(id, LocalDate.of(2027, 1, 1))
        val accepted = offerRepo.accept(id)
        assertEquals(OfferStatus.ACCEPTED, accepted.status)

        assertThrows(OfferNotDecidableException::class.java) {
            runBlocking { offerRepo.reject(id) }
        }
    }

    @Test
    fun `converting to invoice is refused before acceptance`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        offerRepo.finish(id, LocalDate.of(2027, 1, 1))
        assertThrows(OfferNotAcceptedException::class.java) {
            runBlocking { offerRepo.convertToInvoice(id) }
        }
    }

    @Test
    fun `converting an accepted offer creates a draft invoice with matching line items`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        offerRepo.finish(id, LocalDate.of(2027, 1, 1))
        offerRepo.accept(id)

        val invoiceId = offerRepo.convertToInvoice(id, LocalDate.of(2027, 1, 5))
        val invoice = db.invoiceDao().getById(invoiceId)!!
        assertEquals(InvoiceStatus.DRAFT, invoice.status)
        assertEquals(id, invoice.sourceOfferId)
        assertEquals(customerId, invoice.customerId)

        val lines = db.invoiceLineItemDao().getForInvoice(invoiceId)
        assertEquals(1, lines.size)
        assertEquals(BigDecimal("80.00"), lines[0].netUnitPrice)
    }

    @Test
    fun `converting twice returns the same invoice instead of creating a second one`() = runTest {
        val id = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        offerRepo.finish(id, LocalDate.of(2027, 1, 1))
        offerRepo.accept(id)

        val firstInvoiceId = offerRepo.convertToInvoice(id, LocalDate.of(2027, 1, 5))
        val secondInvoiceId = offerRepo.convertToInvoice(id, LocalDate.of(2027, 1, 9))

        assertEquals(firstInvoiceId, secondInvoiceId)
        assertNotNull(offerRepo.getWithLineItems(id)!!.offer.convertedToInvoiceId)
    }

    @Test
    fun `offer numbering is independent of invoice numbering`() = runTest {
        val offerId = offerRepo.saveDraft(draftOffer(), listOf(sampleLine()))
        val finishedOffer = offerRepo.finish(offerId, LocalDate.of(2027, 1, 1))
        assertEquals("AN-2027-001", finishedOffer.number)

        val invoiceRepo = InvoiceRepository(
            db, db.invoiceDao(), db.invoiceLineItemDao(), db.paymentDao(),
            db.customerDao(), db.businessProfileDao(), db.appSettingsDao(),
        )
        val invoiceId = invoiceRepo.saveDraft(
            de.hanseat.core.model.Invoice(customerId = customerId),
            listOf(de.hanseat.core.model.InvoiceLineItem(invoiceId = 0, displayOrder = 0, description = "x", quantity = BigDecimal.ONE, unitLabel = "Stk", netUnitPrice = BigDecimal.TEN, taxRate = TaxRate.STANDARD_19)),
        )
        val finalizedInvoice = invoiceRepo.finalize(invoiceId, LocalDate.of(2027, 1, 2))
        assertEquals("2027-001", finalizedInvoice.number)
    }
}
