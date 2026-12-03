package de.hanseat.core.model

import java.io.ByteArrayOutputStream

/**
 * §2.4 / §2.13 / A.16: embeds an e-invoice XML (XRechnung/Factur-X) into an already-rendered
 * invoice PDF as a named file attachment, via a standard PDF *incremental update* — i.e. without
 * touching a single byte of the original PDF, only appending new objects, a new xref section and
 * a new trailer (with `/Prev` pointing back at the original one) after the existing `%%EOF`. This
 * is the inverse of [PdfEmbeddedXmlExtractor] and is designed to round-trip against it.
 *
 * This is a minimal, regex-based writer — not a general PDF editor — and it makes one assumption
 * that holds for every PDF this app itself renders (via `android.graphics.pdf.PdfDocument`) but
 * has never been verified against that renderer's actual byte output on a real device, since no
 * Android device/emulator is available in this development environment: that the document's
 * `/Catalog` object is a simple, non-stream, non-nested dictionary reachable via the last
 * `trailer`'s `/Root` entry, and that the file ends with a classic (non cross-reference-stream)
 * `xref`/`trailer` structure. If either assumption is wrong, [embed] throws [PdfEmbedException]
 * rather than emit a corrupted PDF; callers must catch it and fall back to the unembedded PDF.
 */
object PdfEmbeddedFileWriter {

    private val objOffsetRegex = Regex("""(\d+)\s+0\s+obj""")
    private val trailerRegex = Regex("""trailer\s*<<((?:(?!>>).)*)>>""", RegexOption.DOT_MATCHES_ALL)
    private val startXrefRegex = Regex("""startxref\s*[\r\n]+\s*(\d+)""")
    private val rootRefRegex = Regex("""/Root\s+(\d+)\s+0\s+R""")

    fun embed(pdfBytes: ByteArray, xmlBytes: ByteArray, attachmentName: String): ByteArray {
        if (!PdfEmbeddedXmlExtractor.isPdf(pdfBytes)) {
            throw PdfEmbedException("not a PDF")
        }
        val text = String(pdfBytes, Charsets.ISO_8859_1)

        val maxObjNum = objOffsetRegex.findAll(text).maxOfOrNull { it.groupValues[1].toInt() }
            ?: throw PdfEmbedException("no indirect objects found")
        val lastTrailer = trailerRegex.findAll(text).lastOrNull()?.groupValues?.get(1)
            ?: throw PdfEmbedException("no trailer found")
        val rootObjNum = rootRefRegex.find(lastTrailer)?.groupValues?.get(1)?.toInt()
            ?: throw PdfEmbedException("no /Root entry found in trailer")
        val prevXrefOffset = startXrefRegex.findAll(text).lastOrNull()?.groupValues?.get(1)?.toInt()
            ?: throw PdfEmbedException("no startxref found")
        val catalogDict = findObjectDict(text, rootObjNum)
            ?: throw PdfEmbedException("could not locate the /Catalog object (#$rootObjNum)")
        if (catalogDict.contains("/Names")) {
            throw PdfEmbedException("the /Catalog already has a /Names entry; refusing to risk clobbering it")
        }

        val embeddedFileObjNum = maxObjNum + 1
        val filespecObjNum = maxObjNum + 2

        val out = ByteArrayOutputStream()
        out.write(pdfBytes)
        if (pdfBytes.isNotEmpty() && pdfBytes.last() != '\n'.code.toByte()) out.write('\n'.code)

        val offsets = LinkedHashMap<Int, Int>()

        offsets[embeddedFileObjNum] = out.size()
        out.write(latin1("$embeddedFileObjNum 0 obj\n<< /Type /EmbeddedFile /Subtype /application#2Fxml /Length ${xmlBytes.size} >>\nstream\n"))
        out.write(xmlBytes)
        out.write(latin1("\nendstream\nendobj\n"))

        offsets[filespecObjNum] = out.size()
        out.write(
            latin1(
                "$filespecObjNum 0 obj\n<< /Type /Filespec /F (${pdfEscape(attachmentName)}) " +
                    "/EF << /F $embeddedFileObjNum 0 R >> >>\nendobj\n",
            ),
        )

        offsets[rootObjNum] = out.size()
        val namesAddition = "/Names << /EmbeddedFiles << /Names [ (${pdfEscape(attachmentName)}) $filespecObjNum 0 R ] >> >>"
        out.write(latin1("$rootObjNum 0 obj\n<<${catalogDict.trimEnd()} $namesAddition >>\nendobj\n"))

        val xrefOffset = out.size()
        out.write(latin1("xref\n"))
        offsets.entries.sortedBy { it.key }.forEach { (num, offset) ->
            out.write(latin1("$num 1\n"))
            out.write(latin1("%010d %05d n\r\n".format(offset, 0)))
        }
        val newSize = maxOf(maxObjNum, filespecObjNum) + 1
        out.write(
            latin1(
                "trailer\n<< /Size $newSize /Root $rootObjNum 0 R /Prev $prevXrefOffset >>\nstartxref\n$xrefOffset\n%%EOF\n",
            ),
        )

        return out.toByteArray()
    }

    /**
     * Finds `num 0 obj << ... >> endobj` (a plain dictionary object, not a stream) and returns the
     * dict's inner text — the *last* such object in the file, since a prior incremental update may
     * have appended a newer version of the same object number after the original one.
     */
    private fun findObjectDict(text: String, num: Int): String? {
        val regex = Regex("""(?<![0-9])$num\s+0\s+obj\s*<<((?:(?!endobj).)*?)>>\s*endobj""", RegexOption.DOT_MATCHES_ALL)
        return regex.findAll(text).lastOrNull()?.groupValues?.get(1)
    }

    private fun pdfEscape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("(", "\\(")
        .replace(")", "\\)")

    private fun latin1(value: String): ByteArray = value.toByteArray(Charsets.ISO_8859_1)
}

class PdfEmbedException(reason: String) : RuntimeException("Could not embed e-invoice XML into PDF: $reason")
