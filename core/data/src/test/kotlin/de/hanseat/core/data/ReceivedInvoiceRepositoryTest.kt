package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.EInvoiceParseException
import de.hanseat.core.model.EInvoiceSyntax
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReceivedInvoiceRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var repository: ReceivedInvoiceRepository

    private val sampleUbl = """
        <?xml version="1.0" encoding="UTF-8"?>
        <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                 xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                 xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
          <cbc:ID>RE-9001</cbc:ID>
          <cbc:IssueDate>2027-02-10</cbc:IssueDate>
          <cbc:InvoiceTypeCode>380</cbc:InvoiceTypeCode>
          <cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
          <cac:AccountingSupplierParty>
            <cac:Party>
              <cac:PartyLegalEntity><cbc:RegistrationName>Lieferant AG</cbc:RegistrationName></cac:PartyLegalEntity>
            </cac:Party>
          </cac:AccountingSupplierParty>
          <cac:LegalMonetaryTotal>
            <cbc:PayableAmount currencyID="EUR">595.00</cbc:PayableAmount>
          </cac:LegalMonetaryTotal>
        </Invoice>
    """.trimIndent()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
        repository = ReceivedInvoiceRepository(db.receivedInvoiceDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `importing a received invoice extracts its metadata`() = runTest {
        val received = repository.import(sampleUbl.toByteArray(), "re_9001.xml")
        assertEquals("RE-9001", received.number)
        assertEquals("Lieferant AG", received.sellerName)
        assertEquals(LocalDate.of(2027, 2, 10), received.issueDate)
        assertEquals(BigDecimal("595.00"), received.total)
        assertEquals(EInvoiceSyntax.UBL, received.syntax)
        assertEquals(false, received.isPaid)
    }

    @Test
    fun `importing the same invoice twice returns the already-stored one`() = runTest {
        val first = repository.import(sampleUbl.toByteArray(), "re_9001.xml")
        val second = repository.import(sampleUbl.toByteArray(), "re_9001_copy.xml")

        assertEquals(first.id, second.id)
        assertEquals(1, db.receivedInvoiceDao().inRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)).size)
    }

    @Test
    fun `an unparseable file is refused rather than imported`() = runTest {
        assertThrows(EInvoiceParseException::class.java) {
            kotlinx.coroutines.runBlocking { repository.import("not xml at all".toByteArray(), "bad.xml") }
        }
    }

    @Test
    fun `marking a received invoice paid persists`() = runTest {
        val received = repository.import(sampleUbl.toByteArray(), "re_9001.xml")
        repository.setPaid(received, true)

        val reloaded = db.receivedInvoiceDao().inRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)).first()
        assertEquals(true, reloaded.isPaid)
    }
}
