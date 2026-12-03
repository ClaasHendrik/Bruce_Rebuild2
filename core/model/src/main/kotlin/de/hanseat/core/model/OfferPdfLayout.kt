package de.hanseat.core.model

/**
 * T11 / §2.10: a self-contained A4 "Angebot" document — offers have no user-calibrated template
 * (only invoices do, §2.4), so this is one fixed layout, paginated the same way invoices are
 * (see [MultiPageDocument]) rather than the fixed line cap an earlier version of the reference
 * app used.
 */
object OfferPdfLayout {
    const val PAGE_WIDTH_MM = InvoicePdfLayout.PAGE_WIDTH_MM
    const val PAGE_HEIGHT_MM = InvoicePdfLayout.PAGE_HEIGHT_MM
    private const val BOTTOM_MARGIN_MM = 25.0
    private const val FOOTER_Y_MM = PAGE_HEIGHT_MM - 15.0
    private const val LINE_HEIGHT_MM = 4.5
    private const val TABLE_ROW_HEIGHT_MM = 7.0
    private const val TABLE_START_Y_MM = 110.0
    private const val TABLE_X_MM = 15.0
    private const val TITLE_FONT_SIZE = 16f

    private fun columns(): List<Pair<TemplateTableColumn, TableColumnPosition>> = listOf(
        TemplateTableColumn.DESCRIPTION to TableColumnPosition(xOffsetMm = 0.0, widthMm = 85.0),
        TemplateTableColumn.QUANTITY to TableColumnPosition(xOffsetMm = 85.0, widthMm = 15.0, alignment = TextAlignment.END),
        TemplateTableColumn.UNIT to TableColumnPosition(xOffsetMm = 100.0, widthMm = 15.0),
        TemplateTableColumn.UNIT_PRICE to TableColumnPosition(xOffsetMm = 115.0, widthMm = 25.0, alignment = TextAlignment.END),
        TemplateTableColumn.TAX_RATE to TableColumnPosition(xOffsetMm = 140.0, widthMm = 15.0, alignment = TextAlignment.END),
        TemplateTableColumn.LINE_TOTAL to TableColumnPosition(xOffsetMm = 155.0, widthMm = 25.0, alignment = TextAlignment.END),
    )

    private fun columnLabel(column: TemplateTableColumn): String = when (column) {
        TemplateTableColumn.DESCRIPTION -> "Beschreibung"
        TemplateTableColumn.QUANTITY -> "Menge"
        TemplateTableColumn.UNIT -> "Einheit"
        TemplateTableColumn.UNIT_PRICE -> "Preis"
        TemplateTableColumn.TAX_RATE -> "USt."
        TemplateTableColumn.LINE_TOTAL -> "Betrag"
    }

    /** A.14 #64: a DRAFT offer may also be laid out — watermarked, with no offer number or validity date yet. */
    fun layOut(offer: Offer, lineItems: List<OfferLineItem>, customer: Customer, business: BusinessProfile, totals: InvoiceTotals): List<PdfPageLayout> {
        val isDraft = offer.status == OfferStatus.DRAFT

        val headerLines = mutableListOf(
            PdfTextInstruction("Angebot", xMm = 130.0, yMm = 50.0, widthMm = null, alignment = TextAlignment.START, bold = true, fontSizePt = TITLE_FONT_SIZE),
            PdfTextInstruction(business.companyName, xMm = 15.0, yMm = 15.0, widthMm = null, alignment = TextAlignment.START, bold = true),
            PdfTextInstruction(
                "${business.companyName} · ${business.street} ${business.houseNumber} · ${business.postalCode} ${business.city}",
                xMm = 15.0, yMm = 40.0, widthMm = 85.0, alignment = TextAlignment.START, fontSizePt = 7f,
            ),
            PdfTextInstruction(customer.name, xMm = 15.0, yMm = 45.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("${customer.street} ${customer.houseNumber}", xMm = 15.0, yMm = 49.5, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("${customer.postalCode} ${customer.city}", xMm = 15.0, yMm = 54.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("Angebotsnummer: ${offer.number.orEmpty()}", xMm = 130.0, yMm = 65.0, widthMm = null, alignment = TextAlignment.START),
            PdfTextInstruction("Datum: ${offer.offerDate}", xMm = 130.0, yMm = 69.5, widthMm = null, alignment = TextAlignment.START),
        )
        offer.validUntil?.let {
            headerLines += PdfTextInstruction("Gültig bis: $it", xMm = 130.0, yMm = 74.0, widthMm = null, alignment = TextAlignment.START)
        }
        if (isDraft) {
            headerLines += PdfTextInstruction(
                "Angebotsentwurf – kein gültiges Angebot", xMm = 15.0, yMm = 8.0, widthMm = PAGE_WIDTH_MM - 30.0,
                alignment = TextAlignment.START, bold = true, fontSizePt = 14f,
            )
        }
        if (offer.introText.isNotBlank()) {
            offer.introText.lines().forEachIndexed { index, line ->
                headerLines += PdfTextInstruction(line, xMm = 15.0, yMm = 85.0 + index * LINE_HEIGHT_MM, widthMm = 180.0, alignment = TextAlignment.START)
            }
        }

        val rowsPerPage = MultiPageDocument.rowsPerPage(PAGE_HEIGHT_MM, BOTTOM_MARGIN_MM, TABLE_START_Y_MM, TABLE_ROW_HEIGHT_MM)
        val sortedLines = lineItems.sortedBy { it.displayOrder }
        val pageChunks = MultiPageDocument.paginate(sortedLines, rowsPerPage)
        val totalPages = pageChunks.size

        return pageChunks.mapIndexed { pageIndex, pageLines ->
            val isFirstPage = pageIndex == 0
            val isLastPage = pageIndex == pageChunks.lastIndex

            val tableHeader = columns().map { (column, position) ->
                PdfTextInstruction(columnLabel(column), position.xOffsetMm + TABLE_X_MM, TABLE_START_Y_MM, position.widthMm, position.alignment, bold = true)
            }
            val rowInstructions = pageLines.mapIndexed { rowIndex, line ->
                val yMm = TABLE_START_Y_MM + (rowIndex + 1) * TABLE_ROW_HEIGHT_MM
                columns().map { (column, position) ->
                    val text = when (column) {
                        TemplateTableColumn.DESCRIPTION -> line.description
                        TemplateTableColumn.QUANTITY -> line.quantity.toPlainString()
                        TemplateTableColumn.UNIT -> line.unitLabel
                        TemplateTableColumn.UNIT_PRICE -> "${line.netUnitPrice} €"
                        TemplateTableColumn.TAX_RATE -> "${line.taxRate.percent} %"
                        TemplateTableColumn.LINE_TOTAL -> "${line.quantity.multiply(line.netUnitPrice)} €"
                    }
                    PdfTextInstruction(text, position.xOffsetMm + TABLE_X_MM, yMm, position.widthMm, position.alignment)
                }
            }.flatten()

            val tableBottomYMm = TABLE_START_Y_MM + (pageLines.size + 1) * TABLE_ROW_HEIGHT_MM
            val totalsInstructions = if (isLastPage) {
                listOf(
                    PdfTextInstruction("Netto: ${totals.totalNet} €", 130.0, tableBottomYMm + LINE_HEIGHT_MM, null, TextAlignment.END),
                    PdfTextInstruction("USt.: ${totals.totalTax} €", 130.0, tableBottomYMm + 2 * LINE_HEIGHT_MM, null, TextAlignment.END),
                    PdfTextInstruction("Gesamt: ${totals.gross} €", 130.0, tableBottomYMm + 3 * LINE_HEIGHT_MM, null, TextAlignment.END, bold = true),
                )
            } else {
                emptyList()
            }
            val closingInstructions = if (isLastPage && offer.closingText.isNotBlank()) {
                offer.closingText.lines().mapIndexed { index, line ->
                    PdfTextInstruction(line, 15.0, tableBottomYMm + 4 * LINE_HEIGHT_MM + index * LINE_HEIGHT_MM, 180.0, TextAlignment.START)
                }
            } else {
                emptyList()
            }

            val tableBorders = listOf(
                PdfLineInstruction(TABLE_X_MM, TABLE_START_Y_MM, PAGE_WIDTH_MM - 15.0, TABLE_START_Y_MM),
                PdfLineInstruction(TABLE_X_MM, tableBottomYMm, PAGE_WIDTH_MM - 15.0, tableBottomYMm),
            )
            val footer = MultiPageDocument.footerInstructions(pageIndex, totalPages, PAGE_WIDTH_MM, FOOTER_Y_MM)

            PdfPageLayout(
                textInstructions = (if (isFirstPage) headerLines else emptyList()) +
                    tableHeader + rowInstructions + totalsInstructions + closingInstructions + footer,
                lines = tableBorders,
            )
        }
    }
}
