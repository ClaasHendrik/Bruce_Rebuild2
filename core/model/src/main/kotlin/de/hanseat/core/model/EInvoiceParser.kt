package de.hanseat.core.model

import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.LocalDate
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** §2.14 / §3: the list-display fields extracted from a received e-invoice at import time. */
data class ParsedEInvoiceMetadata(
    val sellerName: String,
    val number: String,
    val issueDate: LocalDate,
    val dueDate: LocalDate?,
    val total: BigDecimal,
    val currency: String,
    val syntax: EInvoiceSyntax,
    val isCreditNote: Boolean,
)

/**
 * §2.14: reads just enough of a UBL 2.1 (XRechnung/Peppol) or CII (ZUGFeRD/Factur-X) e-invoice
 * to populate [ReceivedInvoice]'s list fields — the detail view re-parses the original file
 * rather than trusting a cached copy, per that model's own doc comment. Matches elements by
 * local name only, ignoring the exact namespace URI, so minor profile/version differences in
 * either syntax don't break the lookup. Also accepts a ZUGFeRD/Factur-X hybrid PDF or an
 * XRechnung delivered as a PDF/A-3 attachment, transparently (§9.2): [PdfEmbeddedXmlExtractor]
 * pulls out the embedded XML first when [fileBytes] starts with a PDF header.
 */
object EInvoiceParser {

    fun parse(fileBytes: ByteArray): ParsedEInvoiceMetadata {
        val xmlBytes = if (PdfEmbeddedXmlExtractor.isPdf(fileBytes)) PdfEmbeddedXmlExtractor.extractXml(fileBytes) else fileBytes
        val root = try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            factory.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes)).documentElement
        } catch (e: Exception) {
            throw EInvoiceParseException("not well-formed XML (${e.message})")
        } ?: throw EInvoiceParseException("no root element")

        return when (root.localName) {
            "Invoice" -> parseUbl(root)
            "CrossIndustryInvoice" -> parseCii(root)
            else -> throw EInvoiceParseException("unrecognized root element <${root.localName}>")
        }
    }

    private fun parseUbl(root: Element): ParsedEInvoiceMetadata {
        val number = root.firstByLocalName("ID")?.textContent?.trim().orEmpty()
        val issueDateText = root.firstByLocalName("IssueDate")?.textContent?.trim().orEmpty()
        val dueDateText = root.firstByLocalName("DueDate")?.textContent?.trim()
        val typeCode = root.firstByLocalName("InvoiceTypeCode")?.textContent?.trim()
        val currency = root.firstByLocalName("DocumentCurrencyCode")?.textContent?.trim() ?: "EUR"

        val supplierParty = root.firstByLocalName("AccountingSupplierParty")
        val sellerName = supplierParty?.firstByLocalName("RegistrationName")?.textContent?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: supplierParty?.firstByLocalName("Name")?.textContent?.trim().orEmpty()

        val total = root.firstByLocalName("LegalMonetaryTotal")
            ?.firstByLocalName("PayableAmount")?.textContent?.trim()?.toBigDecimalOrNull()
            ?: BigDecimal.ZERO

        if (number.isBlank()) throw EInvoiceParseException("missing invoice number (cbc:ID)")
        if (issueDateText.isBlank()) throw EInvoiceParseException("missing issue date (cbc:IssueDate)")

        return ParsedEInvoiceMetadata(
            sellerName = sellerName,
            number = number,
            issueDate = LocalDate.parse(issueDateText.take(10)),
            dueDate = dueDateText?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it.take(10)) },
            total = total,
            currency = currency,
            syntax = EInvoiceSyntax.UBL,
            isCreditNote = typeCode == "381",
        )
    }

    private fun parseCii(root: Element): ParsedEInvoiceMetadata {
        val exchangedDocument = root.firstByLocalName("ExchangedDocument")
        val number = exchangedDocument?.firstByLocalName("ID")?.textContent?.trim().orEmpty()
        val typeCode = exchangedDocument?.firstByLocalName("TypeCode")?.textContent?.trim()
        val issueDateRaw = exchangedDocument?.firstByLocalName("IssueDateTime")
            ?.firstByLocalName("DateTimeString")?.textContent?.trim().orEmpty()

        val transaction = root.firstByLocalName("SupplyChainTradeTransaction")
        val sellerName = transaction?.firstByLocalName("ApplicableHeaderTradeAgreement")
            ?.firstByLocalName("SellerTradeParty")?.firstByLocalName("Name")?.textContent?.trim().orEmpty()

        val settlement = transaction?.firstByLocalName("ApplicableHeaderTradeSettlement")
        val currency = settlement?.firstByLocalName("InvoiceCurrencyCode")?.textContent?.trim() ?: "EUR"
        val dueDateRaw = settlement?.firstByLocalName("SpecifiedTradePaymentTerms")
            ?.firstByLocalName("DueDateDateTime")?.firstByLocalName("DateTimeString")?.textContent?.trim()
        val total = settlement?.firstByLocalName("SpecifiedTradeSettlementHeaderMonetarySummation")
            ?.firstByLocalName("GrandTotalAmount")?.textContent?.trim()?.toBigDecimalOrNull()
            ?: BigDecimal.ZERO

        if (number.isBlank()) throw EInvoiceParseException("missing invoice number (ram:ID)")
        if (issueDateRaw.isBlank()) throw EInvoiceParseException("missing issue date (ram:IssueDateTime)")

        return ParsedEInvoiceMetadata(
            sellerName = sellerName,
            number = number,
            issueDate = parseCiiDate(issueDateRaw),
            dueDate = dueDateRaw?.takeIf { it.isNotBlank() }?.let(::parseCiiDate),
            total = total,
            currency = currency,
            syntax = EInvoiceSyntax.CII,
            isCreditNote = typeCode == "381",
        )
    }

    /** CII typically uses format="102" (CCYYMMDD); fall back to plain ISO for other profiles. */
    private fun parseCiiDate(raw: String): LocalDate {
        val digitsOnly = raw.filter { it.isDigit() }
        return if (digitsOnly.length == 8) {
            LocalDate.of(digitsOnly.substring(0, 4).toInt(), digitsOnly.substring(4, 6).toInt(), digitsOnly.substring(6, 8).toInt())
        } else {
            LocalDate.parse(raw.take(10))
        }
    }

    private fun Element.firstByLocalName(localName: String): Element? {
        val nodes = getElementsByTagNameNS("*", localName)
        return if (nodes.length > 0) nodes.item(0) as Element else null
    }
}
