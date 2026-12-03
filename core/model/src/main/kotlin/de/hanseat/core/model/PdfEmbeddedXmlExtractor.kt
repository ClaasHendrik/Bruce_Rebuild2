package de.hanseat.core.model

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * §2.14 / §9.2: pulls the embedded e-invoice XML out of a ZUGFeRD/Factur-X hybrid PDF, or an
 * XRechnung delivered as a PDF/A-3 attachment (both legal delivery forms for a German e-invoice).
 * A minimal byte-level scanner for PDF `/Type /EmbeddedFile` stream objects — not a general PDF
 * parser, since this app only ever needs to pull out the one named attachment.
 */
object PdfEmbeddedXmlExtractor {

    private val embeddedFileObjectRegex = Regex(
        """\d+\s+0\s+obj\s*<<((?:(?!endobj).)*?)>>\s*stream\r?\n""",
        setOf(RegexOption.DOT_MATCHES_ALL),
    )
    private val lengthRegex = Regex("""/Length\s+(\d+)""")

    fun isPdf(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte()

    /** Throws [EInvoiceParseException] if the PDF has no embedded file, per §9.2's "plain PDF" test case. */
    fun extractXml(pdfBytes: ByteArray): ByteArray {
        val text = String(pdfBytes, Charsets.ISO_8859_1)
        for (match in embeddedFileObjectRegex.findAll(text)) {
            val dict = match.groupValues[1]
            if (!dict.contains("/EmbeddedFile")) continue

            val streamStart = match.range.last + 1
            val endstreamIndex = text.indexOf("endstream", streamStart)
            if (endstreamIndex < 0) continue
            val declaredLength = lengthRegex.find(dict)?.groupValues?.get(1)?.toIntOrNull()
            val streamEnd = declaredLength?.let { streamStart + it }?.takeIf { it in streamStart..endstreamIndex } ?: endstreamIndex

            val rawBytes = text.substring(streamStart, streamEnd).toByteArray(Charsets.ISO_8859_1)
            return if (dict.contains("FlateDecode")) inflate(rawBytes) else rawBytes
        }
        throw EInvoiceParseException("no embedded e-invoice XML found in this PDF")
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(data)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            output.write(buffer, 0, count)
        }
        inflater.end()
        return output.toByteArray()
    }
}
