package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfEmbeddedFileWriterTest {

    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/einvoice-fixtures/$name")) { "missing fixture: $name" }.use { it.readBytes() }

    @Test
    fun `embeds XML that the extractor can read back byte-for-byte`() {
        val plainPdf = fixture("plain.pdf")
        val xml = """<?xml version="1.0" encoding="UTF-8"?><Invoice>test äöü</Invoice>""".toByteArray(Charsets.UTF_8)

        val result = PdfEmbeddedFileWriter.embed(plainPdf, xml, "xrechnung.xml")

        assertTrue(PdfEmbeddedXmlExtractor.isPdf(result))
        val extracted = PdfEmbeddedXmlExtractor.extractXml(result)
        assertEquals(String(xml, Charsets.UTF_8), String(extracted, Charsets.UTF_8))
    }

    @Test
    fun `leaves every original byte of the source PDF untouched`() {
        val plainPdf = fixture("plain.pdf")
        val result = PdfEmbeddedFileWriter.embed(plainPdf, "<Invoice/>".toByteArray(), "factur-x.xml")

        assertTrue(result.size > plainPdf.size)
        assertEquals(String(plainPdf, Charsets.ISO_8859_1), String(result, 0, plainPdf.size, Charsets.ISO_8859_1))
    }

    @Test
    fun `refuses non-PDF input`() {
        assertThrows(PdfEmbedException::class.java) {
            PdfEmbeddedFileWriter.embed("not a pdf".toByteArray(), "<Invoice/>".toByteArray(), "x.xml")
        }
    }

    @Test
    fun `refuses to embed twice into the same PDF rather than risk clobbering the first attachment`() {
        val plainPdf = fixture("plain.pdf")
        val once = PdfEmbeddedFileWriter.embed(plainPdf, "<Invoice/>".toByteArray(), "factur-x.xml")
        assertThrows(PdfEmbedException::class.java) {
            PdfEmbeddedFileWriter.embed(once, "<Invoice/>".toByteArray(), "factur-x.xml")
        }
    }
}
