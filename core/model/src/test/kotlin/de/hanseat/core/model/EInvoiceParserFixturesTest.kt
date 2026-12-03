package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * §9.2: drives [EInvoiceParser] (and, for the two PDF fixtures, [PdfEmbeddedXmlExtractor]) against
 * the synthetic fixture set under `src/test/resources/einvoice-fixtures/` — an interim stand-in
 * for the real shared `CHC-KON-Testdateien-Dateiformate-261202-v1.zip`, which wasn't available
 * when this rebuild was written. See that folder's own LIESMICH.txt for the full explanation, and
 * each fixture's own `<name>.LIESMICH.txt` for the single expected result asserted here.
 */
class EInvoiceParserFixturesTest {

    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/einvoice-fixtures/$name")) { "missing fixture: $name" }.use { it.readBytes() }

    @Test
    fun `fixture xrechnung-ubl-invoice imports as a UBL invoice`() {
        val parsed = EInvoiceParser.parse(fixture("xrechnung-ubl-invoice.xml"))
        assertEquals("Testkunde Lieferant GmbH", parsed.sellerName)
        assertEquals("RE-2027-TEST-001", parsed.number)
        assertEquals(LocalDate.of(2027, 2, 15), parsed.issueDate)
        assertEquals(LocalDate.of(2027, 3, 15), parsed.dueDate)
        assertEquals(BigDecimal("357.00"), parsed.total)
        assertEquals(EInvoiceSyntax.UBL, parsed.syntax)
        assertEquals(false, parsed.isCreditNote)
    }

    @Test
    fun `fixture xrechnung-ubl-creditnote imports as a UBL credit note`() {
        val parsed = EInvoiceParser.parse(fixture("xrechnung-ubl-creditnote.xml"))
        assertEquals("RE-2027-TEST-001-STORNO", parsed.number)
        assertEquals(BigDecimal("-357.00"), parsed.total)
        assertEquals(EInvoiceSyntax.UBL, parsed.syntax)
        assertEquals(true, parsed.isCreditNote)
    }

    @Test
    fun `fixture xrechnung-cii imports as a CII invoice`() {
        val parsed = EInvoiceParser.parse(fixture("xrechnung-cii.xml"))
        assertEquals("RE-2027-TEST-002", parsed.number)
        assertEquals(BigDecimal("119.00"), parsed.total)
        assertEquals(EInvoiceSyntax.CII, parsed.syntax)
    }

    @Test
    fun `fixture zugferd pdf's embedded CII XML is extracted and imported`() {
        val parsed = EInvoiceParser.parse(fixture("zugferd.pdf"))
        assertEquals("RE-2027-TEST-003", parsed.number)
        assertEquals(BigDecimal("119.00"), parsed.total)
        assertEquals(EInvoiceSyntax.CII, parsed.syntax)
    }

    @Test
    fun `fixture xrechnung-in-pdf's embedded UBL XML is extracted and imported`() {
        val parsed = EInvoiceParser.parse(fixture("xrechnung-in-pdf.pdf"))
        assertEquals("RE-2027-TEST-004", parsed.number)
        assertEquals(BigDecimal("357.00"), parsed.total)
        assertEquals(EInvoiceSyntax.UBL, parsed.syntax)
    }

    @Test
    fun `fixture plain pdf (no embedded e-invoice) is refused, not crashed on`() {
        assertThrows(EInvoiceParseException::class.java) { EInvoiceParser.parse(fixture("plain.pdf")) }
    }

    @Test
    fun `fixture zugferd-1_0 (unsupported old profile) is refused, not crashed on`() {
        assertThrows(EInvoiceParseException::class.java) { EInvoiceParser.parse(fixture("zugferd-1.0.xml")) }
    }

    @Test
    fun `fixture not-an-invoice (well-formed but unrelated XML) is refused`() {
        assertThrows(EInvoiceParseException::class.java) { EInvoiceParser.parse(fixture("not-an-invoice.xml")) }
    }

    @Test
    fun `fixture broken (malformed XML) is refused`() {
        assertThrows(EInvoiceParseException::class.java) { EInvoiceParser.parse(fixture("broken.xml")) }
    }
}
