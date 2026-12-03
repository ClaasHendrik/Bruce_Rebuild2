package de.hanseat.core.model

/**
 * §2.4 / T11: the page-counter and continuation-note behavior every multi-page document in this
 * app shows the same way — "an invoice/offer/delivery note whose line items do not fit on one
 * page must continue on further pages, with a page counter ('Seite 1 von 2') and a continuation
 * note at the bottom of each non-final page." Shared so invoices, offers and delivery notes all
 * paginate identically rather than each getting its own slightly-different implementation.
 */
object MultiPageDocument {
    const val CONTINUATION_NOTE = "Fortsetzung auf der nächsten Seite"
    private const val FOOTER_FONT_SIZE_PT = 8f

    /** How many table rows fit between [tableStartYMm] and the page's bottom margin. */
    fun rowsPerPage(pageHeightMm: Double, bottomMarginMm: Double, tableStartYMm: Double, rowHeightMm: Double): Int =
        ((pageHeightMm - bottomMarginMm - tableStartYMm) / rowHeightMm).toInt().coerceAtLeast(1)

    /** Splits [sortedRows] into pages of at most [rowsPerPage] rows each; always at least one (possibly empty) page. */
    fun <T> paginate(sortedRows: List<T>, rowsPerPage: Int): List<List<T>> =
        if (sortedRows.isEmpty()) listOf(emptyList()) else sortedRows.chunked(rowsPerPage)

    fun pageCounterInstruction(pageIndex: Int, totalPages: Int, xMm: Double, yMm: Double): PdfTextInstruction =
        PdfTextInstruction(
            text = "Seite ${pageIndex + 1} von $totalPages", xMm = xMm, yMm = yMm, widthMm = null,
            alignment = TextAlignment.END, fontSizePt = FOOTER_FONT_SIZE_PT,
        )

    fun continuationNoteInstruction(xMm: Double, yMm: Double): PdfTextInstruction =
        PdfTextInstruction(
            text = CONTINUATION_NOTE, xMm = xMm, yMm = yMm, widthMm = null,
            alignment = TextAlignment.START, fontSizePt = FOOTER_FONT_SIZE_PT,
        )

    /** The footer every non-final page gets; the last page gets only the counter (if there's more than one page). */
    fun footerInstructions(pageIndex: Int, totalPages: Int, pageWidthMm: Double, footerYMm: Double): List<PdfTextInstruction> {
        if (totalPages <= 1) return emptyList()
        val isLastPage = pageIndex == totalPages - 1
        val counter = pageCounterInstruction(pageIndex, totalPages, xMm = pageWidthMm - 15.0, yMm = footerYMm)
        return if (isLastPage) listOf(counter) else listOf(continuationNoteInstruction(xMm = 15.0, yMm = footerYMm), counter)
    }
}
