package de.hanseat.core.model

import kotlinx.serialization.Serializable

/** §2.4: a named, calibratable field on a document template. */
@Serializable
enum class TemplateField {
    INVOICE_NUMBER,
    INVOICE_DATE,
    DATE_OF_SUPPLY,
    SENDER_LINE,
    CUSTOMER_NAME,
    CUSTOMER_NUMBER,
    CUSTOMER_ADDRESS,
    DELIVERY_ADDRESS,
    PAYMENT_TERMS,
    NET_SUBTOTAL,
    DISCOUNT,
    TAX_AMOUNT,
    GROSS_TOTAL,
    TAX_FOOTNOTE,
    BANK_DETAILS,
}

/** §2.4: a column of the line-item table, each with its own horizontal offset/width/alignment. */
@Serializable
enum class TemplateTableColumn {
    DESCRIPTION,
    QUANTITY,
    UNIT,
    UNIT_PRICE,
    TAX_RATE,
    LINE_TOTAL,
}

@Serializable
enum class TextAlignment { START, CENTER, END }

/** A calibrated position in millimetres from the page's top-left corner. */
@Serializable
data class FieldPosition(
    val xMm: Double,
    val yMm: Double,
    val widthMm: Double? = null,
    val alignment: TextAlignment = TextAlignment.START,
)

/** A table column's horizontal slot; row height/anchor live on the owning [InvoiceTemplate]. */
@Serializable
data class TableColumnPosition(
    val xOffsetMm: Double,
    val widthMm: Double,
    val alignment: TextAlignment = TextAlignment.START,
)

/**
 * §2.4 / §3: a document template — either [TemplateLayoutMode.OVERLAY] (prints only variable
 * data onto pre-printed letterhead) or [TemplateLayoutMode.FULL_LAYOUT] (draws a complete,
 * self-contained document). A business may keep more than one template.
 */
data class InvoiceTemplate(
    val id: Long = 0,
    val name: String,
    val layoutMode: TemplateLayoutMode,
    /** Optional calibration reference photo of the business's actual blank paper form. */
    val referencePhotoPath: String? = null,
    val fieldPositions: Map<TemplateField, FieldPosition> = emptyMap(),
    val tableAnchor: FieldPosition? = null,
    val tableRowHeightMm: Double = 7.0,
    val tableColumns: Map<TemplateTableColumn, TableColumnPosition> = emptyMap(),
)
