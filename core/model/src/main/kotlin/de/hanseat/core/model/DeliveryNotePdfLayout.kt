package de.hanseat.core.model

/**
 * T11 / §2.11: a self-contained A4 "Lieferschein" document — no prices at all (§2.11's own rule
 * for delivery notes), paginated the same way as invoices/offers (see [MultiPageDocument]).
 */
object DeliveryNotePdfLayout {
    const val PAGE_WIDTH_MM = InvoicePdfLayout.PAGE_WIDTH_MM
    const val PAGE_HEIGHT_MM = InvoicePdfLayout.PAGE_HEIGHT_MM
    private const val BOTTOM_MARGIN_MM = 25.0
    private const val FOOTER_Y_MM = PAGE_HEIGHT_MM - 15.0
    private const val LINE_HEIGHT_MM = 4.5
    private const val TABLE_ROW_HEIGHT_MM = 7.0
    private const val TABLE_START_Y_MM = 100.0
    private const val TABLE_X_MM = 15.0
    private const val TITLE_FONT_SIZE = 16f

    private data class Column(val label: String, val xOffsetMm: Double, val widthMm: Double, val alignment: TextAlignment = TextAlignment.START)

    private fun columns(): List<Column> = listOf(
        Column("Beschreibung", 0.0, 95.0),
        Column("Menge", 95.0, 20.0, TextAlignment.END),
        Column("Einheit", 120.0, 20.0),
        Column("Hinweis", 145.0, 35.0),
    )

    fun layOut(
        deliveryNote: DeliveryNote,
        lineItems: List<DeliveryNoteLineItem>,
        deliveryAddress: Address?,
        customer: Customer,
        business: BusinessProfile,
    ): List<PdfPageLayout> {
        val address = deliveryAddress ?: customer.toAddress()
        val headerLines = listOf(
            PdfTextInstruction("Lieferschein", xMm = 130.0, yMm = 50.0, widthMm = null, alignment = TextAlignment.START, bold = true, fontSizePt = TITLE_FONT_SIZE),
            PdfTextInstruction(business.companyName, xMm = 15.0, yMm = 15.0, widthMm = null, alignment = TextAlignment.START, bold = true),
            PdfTextInstruction(
                "${business.companyName} · ${business.street} ${business.houseNumber} · ${business.postalCode} ${business.city}",
                xMm = 15.0, yMm = 40.0, widthMm = 85.0, alignment = TextAlignment.START, fontSizePt = 7f,
            ),
            PdfTextInstruction(customer.name, xMm = 15.0, yMm = 45.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("${address.street} ${address.houseNumber}", xMm = 15.0, yMm = 49.5, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("${address.postalCode} ${address.city}", xMm = 15.0, yMm = 54.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("Lieferschein-Nr.: ${deliveryNote.number}", xMm = 130.0, yMm = 65.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("Datum: ${deliveryNote.createdAt}", xMm = 130.0, yMm = 69.5, widthMm = null, alignment = TextAlignment.START),
        )

        val rowsPerPage = MultiPageDocument.rowsPerPage(PAGE_HEIGHT_MM, BOTTOM_MARGIN_MM, TABLE_START_Y_MM, TABLE_ROW_HEIGHT_MM)
        val sortedLines = lineItems.sortedBy { it.displayOrder }
        val pageChunks = MultiPageDocument.paginate(sortedLines, rowsPerPage)
        val totalPages = pageChunks.size

        return pageChunks.mapIndexed { pageIndex, pageLines ->
            val isFirstPage = pageIndex == 0
            val isLastPage = pageIndex == pageChunks.lastIndex

            val tableHeader = columns().map { column ->
                PdfTextInstruction(column.label, column.xOffsetMm + TABLE_X_MM, TABLE_START_Y_MM, column.widthMm, column.alignment, bold = true)
            }
            val rowInstructions = pageLines.mapIndexed { rowIndex, line ->
                val yMm = TABLE_START_Y_MM + (rowIndex + 1) * TABLE_ROW_HEIGHT_MM
                columns().map { column ->
                    val text = when (column.label) {
                        "Beschreibung" -> line.description
                        "Menge" -> line.quantity.toPlainString()
                        "Einheit" -> line.unitLabel
                        else -> line.notes
                    }
                    PdfTextInstruction(text, column.xOffsetMm + TABLE_X_MM, yMm, column.widthMm, column.alignment)
                }
            }.flatten()

            val tableBottomYMm = TABLE_START_Y_MM + (pageLines.size + 1) * TABLE_ROW_HEIGHT_MM
            val signatureLine = if (isLastPage) {
                listOf(
                    PdfTextInstruction(
                        "Ware/Leistung erhalten:", 15.0, tableBottomYMm + 3 * LINE_HEIGHT_MM, null, TextAlignment.START,
                    ),
                    PdfTextInstruction(
                        "Datum, Unterschrift", 15.0, tableBottomYMm + 10 * LINE_HEIGHT_MM, 80.0, TextAlignment.START, fontSizePt = 7f,
                    ),
                )
            } else {
                emptyList()
            }
            val signatureLineInstruction = if (isLastPage) {
                listOf(PdfLineInstruction(15.0, tableBottomYMm + 9 * LINE_HEIGHT_MM, 95.0, tableBottomYMm + 9 * LINE_HEIGHT_MM))
            } else {
                emptyList()
            }

            val tableBorders = listOf(
                PdfLineInstruction(TABLE_X_MM, TABLE_START_Y_MM, PAGE_WIDTH_MM - 15.0, TABLE_START_Y_MM),
                PdfLineInstruction(TABLE_X_MM, tableBottomYMm, PAGE_WIDTH_MM - 15.0, tableBottomYMm),
            ) + signatureLineInstruction
            val footer = MultiPageDocument.footerInstructions(pageIndex, totalPages, PAGE_WIDTH_MM, FOOTER_Y_MM)

            PdfPageLayout(
                textInstructions = (if (isFirstPage) headerLines else emptyList()) +
                    tableHeader + rowInstructions + signatureLine + footer,
                lines = tableBorders,
            )
        }
    }
}
