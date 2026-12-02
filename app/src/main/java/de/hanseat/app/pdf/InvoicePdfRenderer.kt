package de.hanseat.app.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import de.hanseat.core.model.InvoicePdfLayout
import de.hanseat.core.model.PdfLineInstruction
import de.hanseat.core.model.PdfPageLayout
import de.hanseat.core.model.PdfTextInstruction
import de.hanseat.core.model.TextAlignment
import java.io.ByteArrayOutputStream

/**
 * §2.4: the only Android-specific step in PDF generation — walks the already-computed
 * [PdfPageLayout] instructions and paints them with [android.graphics.pdf.PdfDocument]. Carries
 * no layout decisions of its own; everything about *where* things go was already decided by
 * [InvoicePdfLayout], which is why that half is unit-tested and this thin half isn't (consistent
 * with this project's earlier finding that real Canvas rendering can't be exercised here).
 */
object InvoicePdfRenderer {
    /** Points per millimetre at 72pt/inch — chosen so a Paint's point-based textSize needs no further conversion. */
    private const val MM_TO_PT = 72f / 25.4f

    fun render(pages: List<PdfPageLayout>): ByteArray {
        val document = PdfDocument()
        val pageWidthPt = (InvoicePdfLayout.PAGE_WIDTH_MM * MM_TO_PT).toInt()
        val pageHeightPt = (InvoicePdfLayout.PAGE_HEIGHT_MM * MM_TO_PT).toInt()

        pages.forEachIndexed { index, pageLayout ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, index + 1).create()
            val page = document.startPage(pageInfo)
            draw(pageLayout, page)
            document.finishPage(page)
        }

        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun draw(pageLayout: PdfPageLayout, page: PdfDocument.Page) {
        val canvas = page.canvas
        val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 1f }
        pageLayout.lines.forEach { line: PdfLineInstruction ->
            canvas.drawLine(
                (line.x1Mm * MM_TO_PT).toFloat(), (line.y1Mm * MM_TO_PT).toFloat(),
                (line.x2Mm * MM_TO_PT).toFloat(), (line.y2Mm * MM_TO_PT).toFloat(),
                linePaint,
            )
        }

        val textPaint = Paint().apply { isAntiAlias = true; color = Color.BLACK }
        pageLayout.textInstructions.forEach { instruction: PdfTextInstruction ->
            textPaint.textSize = instruction.fontSizePt
            textPaint.typeface = if (instruction.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textPaint.textAlign = when (instruction.alignment) {
                TextAlignment.START -> Paint.Align.LEFT
                TextAlignment.CENTER -> Paint.Align.CENTER
                TextAlignment.END -> Paint.Align.RIGHT
            }
            val boxLeftPt = instruction.xMm * MM_TO_PT
            val widthMm = instruction.widthMm
            val xPt = when {
                widthMm == null -> boxLeftPt
                instruction.alignment == TextAlignment.END -> boxLeftPt + widthMm * MM_TO_PT
                instruction.alignment == TextAlignment.CENTER -> boxLeftPt + widthMm * MM_TO_PT / 2
                else -> boxLeftPt
            }
            canvas.drawText(instruction.text, xPt.toFloat(), (instruction.yMm * MM_TO_PT).toFloat(), textPaint)
        }
    }
}
