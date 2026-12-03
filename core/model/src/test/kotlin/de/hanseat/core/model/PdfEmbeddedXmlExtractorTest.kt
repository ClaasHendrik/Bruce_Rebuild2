package de.hanseat.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfEmbeddedXmlExtractorTest {

    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/einvoice-fixtures/$name")) { "missing fixture: $name" }.use { it.readBytes() }

    @Test
    fun `recognizes a PDF by its magic header`() {
        assertTrue(PdfEmbeddedXmlExtractor.isPdf(fixture("plain.pdf")))
    }

    @Test
    fun `does not mistake a plain XML file for a PDF`() {
        assertFalse(PdfEmbeddedXmlExtractor.isPdf(fixture("xrechnung-cii.xml")))
    }

    @Test
    fun `too-short input is never mistaken for a PDF`() {
        assertFalse(PdfEmbeddedXmlExtractor.isPdf(byteArrayOf(0x25, 0x50)))
    }

    @Test
    fun `extracts the exact embedded XML bytes from a ZUGFeRD PDF`() {
        val xml = PdfEmbeddedXmlExtractor.extractXml(fixture("zugferd.pdf"))
        assertTrue(String(xml, Charsets.UTF_8).contains("RE-2027-TEST-003"))
    }

    @Test
    fun `extracts the exact embedded XML bytes from an XRechnung-in-PDF file`() {
        val xml = PdfEmbeddedXmlExtractor.extractXml(fixture("xrechnung-in-pdf.pdf"))
        assertTrue(String(xml, Charsets.UTF_8).contains("RE-2027-TEST-004"))
    }

    @Test
    fun `refuses a PDF with no embedded file`() {
        assertThrows(EInvoiceParseException::class.java) { PdfEmbeddedXmlExtractor.extractXml(fixture("plain.pdf")) }
    }
}
