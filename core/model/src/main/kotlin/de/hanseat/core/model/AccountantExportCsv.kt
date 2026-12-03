package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * §2.7: "semicolon-separated, UTF-8 with byte-order mark, German decimal comma, dates as
 * dd.MM.yyyy — so the files open correctly in Excel or LibreOffice with German settings, without
 * an import dialog." The BOM is part of the returned string itself (as the `﻿` character),
 * so a caller just needs to write it out as UTF-8 bytes.
 */
object CsvFormatting {
    const val DELIMITER = ";"
    const val BOM = "﻿"
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun germanDate(date: LocalDate): String = date.format(dateFormatter)

    fun germanDecimal(amount: BigDecimal): String = amount.toPlainString().replace('.', ',')

    /** RFC 4180-style quoting: only when needed, doubling any embedded quote. */
    fun field(value: String): String =
        if (value.contains(DELIMITER) || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    fun row(vararg fields: String): String = fields.joinToString(DELIMITER)
}

data class AccountantInvoiceRow(
    val number: String,
    val invoiceDate: LocalDate,
    val dateOfSupply: LocalDate,
    val status: InvoiceStatus,
    val customerName: String,
    val customerAddress: String,
    val customerTaxStatus: CustomerTaxStatus?,
    val paymentTermsMode: PaymentTermsMode,
    val perRate: List<PerRateTotal>,
    val gross: BigDecimal,
    val paidToDate: BigDecimal,
    val openAmount: BigDecimal,
    val lastPaymentDate: LocalDate?,
)

data class AccountantLineItemRow(
    val invoiceNumber: String,
    val position: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val lineNet: BigDecimal,
)

data class AccountantPaymentRow(
    val date: LocalDate,
    val invoiceNumber: String?,
    val amount: BigDecimal,
    val note: String?,
)

data class AccountantExportSummary(
    val businessName: String,
    val taxNumber: String?,
    val vatId: String?,
    val periodFrom: LocalDate,
    val periodTo: LocalDate,
    val perRate: List<PerRateTotal>,
    val grossTotal: BigDecimal,
    val paymentsTotal: BigDecimal,
)

data class AccountantReceivedInvoiceRow(
    val issueDate: LocalDate,
    val sellerName: String,
    val number: String,
    val isCreditNote: Boolean,
    val amount: BigDecimal,
    val currency: String,
    val dueDate: LocalDate?,
    val isPaid: Boolean,
    val format: String,
    val fileName: String,
)

/** §2.7: builds each of the accountant export ZIP's files. Every tax-rate pair is always present, in a fixed order, so every row has the same columns regardless of which rates it actually used. */
object AccountantExportCsv {
    val RATE_ORDER = listOf(TaxRate.STANDARD_19, TaxRate.REDUCED_7, TaxRate.EXEMPT_0, TaxRate.REVERSE_CHARGE_0)

    private fun rateLabel(rate: TaxRate): String = when (rate) {
        TaxRate.STANDARD_19 -> "19"
        TaxRate.REDUCED_7 -> "7"
        TaxRate.EXEMPT_0 -> "0_befreit"
        TaxRate.REVERSE_CHARGE_0 -> "0_reverse"
    }

    private fun statusLabel(status: InvoiceStatus): String = when (status) {
        InvoiceStatus.DRAFT -> "Entwurf"
        InvoiceStatus.FINALIZED -> "Abgeschlossen"
        InvoiceStatus.CANCELLED -> "Storniert"
    }

    private fun taxStatusLabel(status: CustomerTaxStatus?): String = when (status) {
        null -> ""
        CustomerTaxStatus.DOMESTIC_PRIVATE_INDIVIDUAL -> "Privatperson (Inland)"
        CustomerTaxStatus.DOMESTIC_BUSINESS -> "Unternehmer (Inland)"
        CustomerTaxStatus.EU_PRIVATE_INDIVIDUAL -> "Privatperson (EU)"
        CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE -> "Unternehmer (EU, Reverse Charge)"
        CustomerTaxStatus.NON_EU -> "Drittland"
    }

    private fun paymentTermsLabel(mode: PaymentTermsMode): String = when (mode) {
        PaymentTermsMode.DUE_IN_DAYS -> "Fällig in X Tagen"
        PaymentTermsMode.IMMEDIATE -> "Sofort fällig"
        PaymentTermsMode.ON_RECEIPT -> "Zahlbar bei Erhalt"
        PaymentTermsMode.CASH_ON_DELIVERY -> "Bar bei Lieferung"
    }

    private fun perRateColumns(perRate: List<PerRateTotal>): List<String> {
        val byRate = perRate.associateBy { it.taxRate }
        return RATE_ORDER.flatMap { rate ->
            val total = byRate[rate]
            listOf(
                CsvFormatting.germanDecimal(total?.netAfterDiscount ?: BigDecimal.ZERO),
                CsvFormatting.germanDecimal(total?.tax ?: BigDecimal.ZERO),
            )
        }
    }

    private fun perRateHeader(): List<String> = RATE_ORDER.flatMap { rate -> listOf("Netto_${rateLabel(rate)}", "Steuer_${rateLabel(rate)}") }

    fun rechnungenCsv(rows: List<AccountantInvoiceRow>): String {
        val header = listOf(
            "Nummer", "Rechnungsdatum", "Leistungsdatum", "Status", "Kunde", "Kundenadresse", "Steuerstatus", "Zahlungsart",
        ) + perRateHeader() + listOf("Brutto", "BezahltBisher", "OffenerBetrag", "LetzteZahlungAm")
        val lines = rows.map { r ->
            (
                listOf(
                    CsvFormatting.field(r.number), CsvFormatting.germanDate(r.invoiceDate), CsvFormatting.germanDate(r.dateOfSupply),
                    statusLabel(r.status), CsvFormatting.field(r.customerName), CsvFormatting.field(r.customerAddress),
                    taxStatusLabel(r.customerTaxStatus), paymentTermsLabel(r.paymentTermsMode),
                ) + perRateColumns(r.perRate) + listOf(
                    CsvFormatting.germanDecimal(r.gross), CsvFormatting.germanDecimal(r.paidToDate),
                    CsvFormatting.germanDecimal(r.openAmount), r.lastPaymentDate?.let { CsvFormatting.germanDate(it) } ?: "",
                )
                ).joinToString(CsvFormatting.DELIMITER)
        }
        return (listOf(header.joinToString(CsvFormatting.DELIMITER)) + lines).joinToString("\r\n", prefix = CsvFormatting.BOM)
    }

    fun positionenCsv(rows: List<AccountantLineItemRow>): String {
        val header = CsvFormatting.row(
            "Rechnungsnummer", "Position", "Beschreibung", "Menge", "Einheit", "Einzelpreis_Netto", "Steuersatz", "Zeilensumme_Netto",
        )
        val lines = rows.map { r ->
            CsvFormatting.row(
                CsvFormatting.field(r.invoiceNumber), r.position.toString(), CsvFormatting.field(r.description),
                CsvFormatting.germanDecimal(r.quantity), CsvFormatting.field(r.unitLabel),
                CsvFormatting.germanDecimal(r.netUnitPrice), "${CsvFormatting.germanDecimal(r.taxRate.percent)}%",
                CsvFormatting.germanDecimal(r.lineNet),
            )
        }
        return (listOf(header) + lines).joinToString("\r\n", prefix = CsvFormatting.BOM)
    }

    fun zahlungenCsv(rows: List<AccountantPaymentRow>): String {
        val header = CsvFormatting.row("Datum", "Rechnungsnummer", "Betrag", "Notiz")
        val lines = rows.map { r ->
            CsvFormatting.row(
                CsvFormatting.germanDate(r.date), CsvFormatting.field(r.invoiceNumber ?: ""),
                CsvFormatting.germanDecimal(r.amount), CsvFormatting.field(r.note ?: ""),
            )
        }
        return (listOf(header) + lines).joinToString("\r\n", prefix = CsvFormatting.BOM)
    }

    fun zusammenfassungCsv(summary: AccountantExportSummary): String {
        val byRate = summary.perRate.associateBy { it.taxRate }
        val lines = mutableListOf(
            CsvFormatting.row("Feld", "Wert"),
            CsvFormatting.row("Firma", CsvFormatting.field(summary.businessName)),
            CsvFormatting.row("Steuernummer", summary.taxNumber ?: ""),
            CsvFormatting.row("USt-IdNr", summary.vatId ?: ""),
            CsvFormatting.row("Zeitraum_Von", CsvFormatting.germanDate(summary.periodFrom)),
            CsvFormatting.row("Zeitraum_Bis", CsvFormatting.germanDate(summary.periodTo)),
        )
        RATE_ORDER.forEach { rate ->
            val total = byRate[rate]
            lines += CsvFormatting.row("Netto_${rateLabel(rate)}", CsvFormatting.germanDecimal(total?.netAfterDiscount ?: BigDecimal.ZERO))
            lines += CsvFormatting.row("Steuer_${rateLabel(rate)}", CsvFormatting.germanDecimal(total?.tax ?: BigDecimal.ZERO))
        }
        lines += CsvFormatting.row("Brutto_Gesamt", CsvFormatting.germanDecimal(summary.grossTotal))
        lines += CsvFormatting.row("Zahlungen_Gesamt", CsvFormatting.germanDecimal(summary.paymentsTotal))
        return lines.joinToString("\r\n", prefix = CsvFormatting.BOM)
    }

    fun eingangsrechnungenCsv(rows: List<AccountantReceivedInvoiceRow>): String {
        val header = CsvFormatting.row(
            "Datum", "Lieferant", "Nummer", "Typ", "Betrag", "Währung", "Fälligkeitsdatum", "Bezahlt", "Format", "Dateiname",
        )
        val lines = rows.map { r ->
            CsvFormatting.row(
                CsvFormatting.germanDate(r.issueDate), CsvFormatting.field(r.sellerName), CsvFormatting.field(r.number),
                if (r.isCreditNote) "Gutschrift" else "Rechnung", CsvFormatting.germanDecimal(r.amount), r.currency,
                r.dueDate?.let { CsvFormatting.germanDate(it) } ?: "", if (r.isPaid) "Ja" else "Nein", r.format,
                CsvFormatting.field(r.fileName),
            )
        }
        return (listOf(header) + lines).joinToString("\r\n", prefix = CsvFormatting.BOM)
    }

    fun liesmichText(periodFrom: LocalDate, periodTo: LocalDate): String =
        """
        Hanseat – Export für Steuerberater/Buchhaltung
        Zeitraum: ${CsvFormatting.germanDate(periodFrom)} bis ${CsvFormatting.germanDate(periodTo)}

        Diese ZIP-Datei enthält:

        Rechnungen.csv
          Eine Zeile pro ausgestellter Rechnung (abgeschlossen oder storniert) in diesem Zeitraum,
          mit Kunde, Beträgen je Steuersatz, Brutto, bereits bezahltem und noch offenem Betrag.

        Positionen.csv
          Jede einzelne Rechnungsposition aller enthaltenen Rechnungen.

        Zahlungen.csv
          Jede im Zeitraum eingegangene Zahlung, mit Zuordnung zur Rechnung.

        Zusammenfassung.csv
          Firmenname, Steuernummer, Zeitraum und die Summen je Steuersatz, Bruttosumme und
          Zahlungssumme.

        Eingangsrechnungen.csv
          Liste der im Zeitraum empfangenen E-Rechnungen (sofern vorhanden).

        PDF/
          Jede enthaltene Rechnung als PDF. Rückwirkend erfasste Rechnungen liegen stattdessen
          als eingescannte Originaldatei unter PDF/Importiert/.

        Eingangsrechnungen/
          Die Originaldateien der empfangenen E-Rechnungen aus diesem Zeitraum, unverändert.

        Alle CSV-Dateien sind mit Semikolon getrennt, UTF-8 mit Byte-Order-Mark, deutschem
        Dezimalkomma und Datumsformat TT.MM.JJJJ gespeichert — sie lassen sich in Excel oder
        LibreOffice mit deutschen Spracheinstellungen direkt öffnen, ohne Importdialog.

        Entwürfe sind nie enthalten. Stornierte Rechnungen und die zugehörige Stornorechnung
        sind beide enthalten, damit die Summen mit der Rechnungsnummern-Folge übereinstimmen.
        """.trimIndent()
}
