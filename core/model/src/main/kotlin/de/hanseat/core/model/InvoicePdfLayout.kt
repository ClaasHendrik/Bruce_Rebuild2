package de.hanseat.core.model

import java.math.BigDecimal

/** A single piece of text to draw at an absolute page position, in millimetres from the top-left. */
data class PdfTextInstruction(
    val text: String,
    val xMm: Double,
    val yMm: Double,
    val widthMm: Double?,
    val alignment: TextAlignment,
    val bold: Boolean = false,
    val fontSizePt: Float = 10f,
)

data class PdfLineInstruction(val x1Mm: Double, val y1Mm: Double, val x2Mm: Double, val y2Mm: Double)

data class PdfPageLayout(
    val textInstructions: List<PdfTextInstruction>,
    val lines: List<PdfLineInstruction> = emptyList(),
)

/**
 * §2.4: converts a finalized invoice plus its [InvoiceTemplate] into page-by-page draw
 * instructions on an A4 page, in millimetres — pure data, independent of any actual rendering
 * API, so it's fully unit-testable without a device or Robolectric's native-graphics mode
 * (which this project found to be unusable here; see the screenshot-mockup work earlier in this
 * project's history). The Android-side renderer only has to walk these instructions and draw
 * them with a Canvas; it carries no layout decisions of its own.
 *
 * [TemplateLayoutMode.OVERLAY] draws only calibrated field values, at whatever position the user
 * set against their real letterhead paper — a field with no calibrated position is simply
 * skipped, totals included, since an overlay template is meant to be fully calibrated before use.
 * [TemplateLayoutMode.FULL_LAYOUT] also draws static labels, the table header and its borders,
 * and always positions the net/tax/gross totals immediately below wherever the table actually
 * ends (which varies with the line-item count), rather than at a fixed calibrated spot — a
 * self-contained document has no fixed-size zone to calibrate against.
 */
object InvoicePdfLayout {
    const val PAGE_WIDTH_MM = 210.0
    const val PAGE_HEIGHT_MM = 297.0
    private const val BOTTOM_MARGIN_MM = 25.0
    private const val FOOTER_Y_MM = PAGE_HEIGHT_MM - 15.0
    private const val LINE_HEIGHT_MM = 4.5
    private const val LABEL_FONT_SIZE = 10f
    private const val TITLE_FONT_SIZE = 16f
    private const val DEFAULT_TOTALS_X_MM = 130.0

    /**
     * A.7 #26: a DRAFT invoice may also be laid out — as a preview before finalizing — but is
     * watermarked and never shows bank details, since nothing is legally binding yet. The caller
     * is responsible for populating [Invoice.frozenCustomer]/[Invoice.frozenBusiness] with a
     * preview-only snapshot of the *live* customer/business profile for a draft (see
     * [Customer.toFrozenSnapshot]/[BusinessProfile.toFrozenSnapshot]), since a draft has no real
     * frozen snapshot of its own yet.
     */
    fun layOut(invoice: Invoice, lineItems: List<InvoiceLineItem>, totals: InvoiceTotals, template: InvoiceTemplate): List<PdfPageLayout> {
        val isDraft = invoice.status == InvoiceStatus.DRAFT
        if (!isDraft && invoice.status != InvoiceStatus.FINALIZED) {
            throw IllegalStateException("Invoice ${invoice.id} is not finalized and cannot be rendered as a PDF")
        }
        // T9 / § 33 UStDV: a Kleinbetragsrechnung may have no recipient at all.
        if (!invoice.isKleinbetragsrechnung && invoice.frozenCustomer == null) {
            throw IllegalStateException("Invoice ${invoice.id} has no frozen customer snapshot")
        }
        val customer = invoice.frozenCustomer
        val business = invoice.frozenBusiness
            ?: throw IllegalStateException("Invoice ${invoice.id} has no frozen business snapshot")

        val calibratedInstructions = fieldInstructions(template, fieldLines(invoice, customer, business, totals, omitBankDetails = isDraft))
        val fixedTotals = if (template.layoutMode == TemplateLayoutMode.OVERLAY) fixedTotalsInstructions(template, totals) else emptyList()
        val headerInstructions = calibratedInstructions + fixedTotals +
            (if (template.layoutMode == TemplateLayoutMode.FULL_LAYOUT) staticLabelInstructions(business) else emptyList()) +
            (if (isDraft) draftWatermarkInstructions() else emptyList())

        val anchor = template.tableAnchor ?: FieldPosition(xMm = 15.0, yMm = 120.0)
        val columns = template.tableColumns.ifEmpty { defaultColumns() }
        val rowsPerPage = ((PAGE_HEIGHT_MM - BOTTOM_MARGIN_MM - anchor.yMm) / template.tableRowHeightMm)
            .toInt().coerceAtLeast(1)

        val sortedLines = lineItems.sortedBy { it.displayOrder }
        val pageChunks = MultiPageDocument.paginate(sortedLines, rowsPerPage)
        val totalPages = pageChunks.size

        return pageChunks.mapIndexed { pageIndex, pageLines ->
            val isFirstPage = pageIndex == 0
            val isLastPage = pageIndex == pageChunks.lastIndex

            val tableHeaderInstructions = if (template.layoutMode == TemplateLayoutMode.FULL_LAYOUT) {
                tableHeaderRowInstructions(columns, anchor.yMm)
            } else {
                emptyList()
            }
            val rowInstructions = pageLines.mapIndexed { rowIndex, line ->
                tableRowInstructions(line, columns, anchor.yMm + (rowIndex + 1) * template.tableRowHeightMm)
            }.flatten()

            val tableBottomYMm = anchor.yMm + (pageLines.size + 1) * template.tableRowHeightMm
            val dynamicTotals = if (isLastPage && template.layoutMode == TemplateLayoutMode.FULL_LAYOUT) {
                dynamicTotalsInstructions(totals, tableBottomYMm + LINE_HEIGHT_MM)
            } else {
                emptyList()
            }

            val tableBorders = if (template.layoutMode == TemplateLayoutMode.FULL_LAYOUT) {
                listOf(
                    PdfLineInstruction(anchor.xMm, anchor.yMm, PAGE_WIDTH_MM - 15.0, anchor.yMm),
                    PdfLineInstruction(anchor.xMm, tableBottomYMm, PAGE_WIDTH_MM - 15.0, tableBottomYMm),
                )
            } else {
                emptyList()
            }

            val footer = MultiPageDocument.footerInstructions(pageIndex, totalPages, PAGE_WIDTH_MM, FOOTER_Y_MM)

            PdfPageLayout(
                textInstructions = (if (isFirstPage) headerInstructions else emptyList()) +
                    tableHeaderInstructions + rowInstructions + dynamicTotals + footer,
                lines = tableBorders,
            )
        }
    }

    private fun defaultColumns(): Map<TemplateTableColumn, TableColumnPosition> = mapOf(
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

    private fun tableHeaderRowInstructions(columns: Map<TemplateTableColumn, TableColumnPosition>, yMm: Double) =
        columns.map { (column, position) ->
            PdfTextInstruction(
                text = columnLabel(column), xMm = position.xOffsetMm, yMm = yMm, widthMm = position.widthMm,
                alignment = position.alignment, bold = true,
            )
        }

    private fun tableRowInstructions(line: InvoiceLineItem, columns: Map<TemplateTableColumn, TableColumnPosition>, yMm: Double) =
        columns.map { (column, position) ->
            val text = when (column) {
                TemplateTableColumn.DESCRIPTION -> line.description
                TemplateTableColumn.QUANTITY -> line.quantity.toPlainString()
                TemplateTableColumn.UNIT -> line.unitLabel
                TemplateTableColumn.UNIT_PRICE -> "${line.netUnitPrice} €"
                TemplateTableColumn.TAX_RATE -> "${line.taxRate.percent} %"
                TemplateTableColumn.LINE_TOTAL -> "${line.quantity.multiply(line.netUnitPrice)} €"
            }
            PdfTextInstruction(text = text, xMm = position.xOffsetMm, yMm = yMm, widthMm = position.widthMm, alignment = position.alignment)
        }

    /** OVERLAY only: totals at their calibrated letterhead position; a field with none is skipped. */
    private fun fixedTotalsInstructions(template: InvoiceTemplate, totals: InvoiceTotals): List<PdfTextInstruction> {
        val entries = listOf(
            Triple(TemplateField.NET_SUBTOTAL, "Netto: ${totals.totalNet} €", false),
            Triple(TemplateField.TAX_AMOUNT, "USt.: ${totals.totalTax} €", false),
            Triple(TemplateField.GROSS_TOTAL, "Gesamt: ${totals.gross} €", true),
        )
        return entries.mapNotNull { (field, text, bold) ->
            val position = template.fieldPositions[field] ?: return@mapNotNull null
            PdfTextInstruction(text, position.xMm, position.yMm, position.widthMm, position.alignment, bold = bold)
        }
    }

    /** FULL_LAYOUT only: totals always sit right below wherever the table actually ends. */
    private fun dynamicTotalsInstructions(totals: InvoiceTotals, startYMm: Double): List<PdfTextInstruction> = listOf(
        PdfTextInstruction("Netto: ${totals.totalNet} €", DEFAULT_TOTALS_X_MM, startYMm, null, TextAlignment.END),
        PdfTextInstruction("USt.: ${totals.totalTax} €", DEFAULT_TOTALS_X_MM, startYMm + LINE_HEIGHT_MM, null, TextAlignment.END),
        PdfTextInstruction("Gesamt: ${totals.gross} €", DEFAULT_TOTALS_X_MM, startYMm + 2 * LINE_HEIGHT_MM, null, TextAlignment.END, bold = true),
    )

    private fun taxFootnoteText(totals: InvoiceTotals): String? = when {
        totals.perRate.any { it.taxRate == TaxRate.REVERSE_CHARGE_0 } -> "Steuerschuldnerschaft des Leistungsempfängers (§ 13b UStG)."
        totals.perRate.any { it.taxRate == TaxRate.EXEMPT_0 } -> "Steuerbefreit gemäß § 4 UStG."
        else -> null
    }

    private data class FieldLines(val field: TemplateField, val lines: List<String>)

    /** A.7 #26: a draft preview never shows bank details, since nothing is legally binding yet. */
    private fun draftWatermarkInstructions(): List<PdfTextInstruction> = listOf(
        PdfTextInstruction(
            "ENTWURF – keine gültige Rechnung", xMm = 15.0, yMm = 8.0, widthMm = PAGE_WIDTH_MM - 30.0,
            alignment = TextAlignment.START, bold = true, fontSizePt = 14f,
        ),
    )

    /** Every field here goes through the generic calibrated-position mechanism, in both modes. */
    private fun fieldLines(
        invoice: Invoice,
        customer: FrozenCustomerSnapshot?,
        business: FrozenBusinessSnapshot,
        totals: InvoiceTotals,
        omitBankDetails: Boolean = false,
    ): List<FieldLines> {
        val dueDate = invoiceDueDate(invoice)
        val paymentTermsText = when (invoice.paymentTermsMode) {
            PaymentTermsMode.IMMEDIATE -> "Sofort fällig."
            PaymentTermsMode.ON_RECEIPT -> "Zahlbar bei Erhalt der Rechnung."
            PaymentTermsMode.CASH_ON_DELIVERY -> "Bar bei Lieferung bezahlt."
            PaymentTermsMode.DUE_IN_DAYS -> "Zahlbar bis $dueDate."
        }
        val bankLines = if (!omitBankDetails && !business.iban.isNullOrBlank()) {
            listOfNotNull(
                "IBAN: ${business.iban}",
                business.bic?.takeIf { it.isNotBlank() }?.let { "BIC: $it" },
                business.bankAccountHolder?.takeIf { it.isNotBlank() }?.let { "Kontoinhaber: $it" },
            )
        } else {
            emptyList()
        }
        val taxFootnoteLines = if (business.isKleinunternehmer) {
            listOf("Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.")
        } else {
            listOfNotNull(taxFootnoteText(totals))
        }

        return listOf(
            FieldLines(TemplateField.INVOICE_NUMBER, listOf(invoice.number.orEmpty())),
            FieldLines(TemplateField.INVOICE_DATE, listOf(invoice.invoiceDate.toString())),
            FieldLines(TemplateField.DATE_OF_SUPPLY, listOf(invoice.dateOfSupply.toString())),
            FieldLines(
                TemplateField.SENDER_LINE,
                listOf("${business.companyName} · ${business.street} ${business.houseNumber} · ${business.postalCode} ${business.city}"),
            ),
            FieldLines(TemplateField.CUSTOMER_NAME, listOfNotNull(customer?.name)),
            FieldLines(TemplateField.CUSTOMER_NUMBER, listOf(customer?.customerNumber.orEmpty())),
            FieldLines(
                TemplateField.CUSTOMER_ADDRESS,
                customer?.let { listOf(it.name, "${it.street} ${it.houseNumber}", "${it.postalCode} ${it.city}") } ?: emptyList(),
            ),
            FieldLines(
                TemplateField.DELIVERY_ADDRESS,
                invoice.deliveryAddress?.let { listOf("${it.street} ${it.houseNumber}", "${it.postalCode} ${it.city}") } ?: emptyList(),
            ),
            FieldLines(TemplateField.PAYMENT_TERMS, listOf(paymentTermsText)),
            FieldLines(TemplateField.DISCOUNT, if (invoice.discountPercent > BigDecimal.ZERO) listOf("Rabatt: ${invoice.discountPercent} %") else emptyList()),
            FieldLines(TemplateField.TAX_FOOTNOTE, taxFootnoteLines),
            FieldLines(TemplateField.BANK_DETAILS, bankLines),
        )
    }

    private fun fieldInstructions(template: InvoiceTemplate, fieldLines: List<FieldLines>): List<PdfTextInstruction> =
        fieldLines.flatMap { (field, lines) ->
            val position = template.fieldPositions[field] ?: return@flatMap emptyList()
            lines.mapIndexedNotNull { index, line ->
                if (line.isBlank()) return@mapIndexedNotNull null
                PdfTextInstruction(line, position.xMm, position.yMm + index * LINE_HEIGHT_MM, position.widthMm, position.alignment)
            }
        }

    private fun staticLabelInstructions(business: FrozenBusinessSnapshot): List<PdfTextInstruction> = listOf(
        PdfTextInstruction("Rechnung", xMm = DEFAULT_TOTALS_X_MM, yMm = 50.0, widthMm = null, alignment = TextAlignment.START, bold = true, fontSizePt = TITLE_FONT_SIZE),
        PdfTextInstruction(business.companyName, xMm = 15.0, yMm = 15.0, widthMm = null, alignment = TextAlignment.START, bold = true, fontSizePt = LABEL_FONT_SIZE),
    )

    /** A sensible default A4 FULL_LAYOUT template so the feature works before any calibration. */
    fun defaultFullLayoutTemplate(): InvoiceTemplate = InvoiceTemplate(
        name = "Standard",
        layoutMode = TemplateLayoutMode.FULL_LAYOUT,
        fieldPositions = mapOf(
            TemplateField.CUSTOMER_ADDRESS to FieldPosition(xMm = 15.0, yMm = 45.0),
            TemplateField.INVOICE_NUMBER to FieldPosition(xMm = 130.0, yMm = 65.0),
            TemplateField.INVOICE_DATE to FieldPosition(xMm = 130.0, yMm = 70.0),
            TemplateField.PAYMENT_TERMS to FieldPosition(xMm = 15.0, yMm = 100.0),
            TemplateField.TAX_FOOTNOTE to FieldPosition(xMm = 15.0, yMm = 275.0),
            TemplateField.BANK_DETAILS to FieldPosition(xMm = 15.0, yMm = 282.0),
        ),
        tableAnchor = FieldPosition(xMm = 15.0, yMm = 110.0),
        tableRowHeightMm = 7.0,
        tableColumns = defaultColumns(),
    )
}
