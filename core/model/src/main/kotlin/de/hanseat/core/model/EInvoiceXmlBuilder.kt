package de.hanseat.core.model

import java.math.BigDecimal

/**
 * §2.13: generates the XRechnung UBL 2.1 XML for a finalized invoice — the pure-data half of
 * e-invoice issuing, deliberately kept independent of any PDF step (ZUGFeRD's hybrid PDF+XML
 * packaging depends on the PDF generation work, which per the project's own ordering comes
 * later; a pure-XRechnung UBL file is a complete, standalone e-invoice and needs no PDF at all).
 *
 * Covers the EN16931/XRechnung core profile's mandatory structure for a simple invoice: parties,
 * one VAT breakdown per rate, line items, totals and (if known) payment means. This is a
 * faithful implementation of that core subset, not a claim of exhaustive schema/Schematron
 * compliance — real validation against the official XRechnung test suite is still pending (see
 * the project's test-fixtures task).
 */
object XRechnungBuilder {

    fun build(invoice: Invoice, lineItems: List<InvoiceLineItem>, totals: InvoiceTotals): String {
        val number = invoice.number
            ?: throw IllegalStateException("Invoice ${invoice.id} has no number and cannot be exported as an e-invoice")
        if (invoice.status != InvoiceStatus.FINALIZED) {
            throw IllegalStateException("Invoice ${invoice.id} is not finalized and cannot be exported as an e-invoice")
        }
        if (invoice.isRetroactiveImport) {
            throw IllegalStateException("Invoice ${invoice.id} is a retroactively imported invoice and cannot be exported as an e-invoice")
        }
        val customer = invoice.frozenCustomer
            ?: throw IllegalStateException("Invoice ${invoice.id} has no frozen customer snapshot")
        val business = invoice.frozenBusiness
            ?: throw IllegalStateException("Invoice ${invoice.id} has no frozen business snapshot")

        val currency = "EUR"
        val typeCode = if (invoice.cancelsInvoiceId != null) "381" else "380"

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append(
            """<Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2" """ +
                """xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2" """ +
                """xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">""",
        ).append('\n')
        sb.append("  <cbc:CustomizationID>urn:cen.eu:en16931:2017#compliant#urn:xoev-de:kosit:standard:xrechnung_3.0</cbc:CustomizationID>\n")
        sb.append("  <cbc:ProfileID>urn:fdc:peppol.eu:2017:poacc:billing:01:1.0</cbc:ProfileID>\n")
        sb.append("  <cbc:ID>${esc(number)}</cbc:ID>\n")
        sb.append("  <cbc:IssueDate>${invoice.invoiceDate}</cbc:IssueDate>\n")
        sb.append("  <cbc:InvoiceTypeCode>$typeCode</cbc:InvoiceTypeCode>\n")
        sb.append("  <cbc:DocumentCurrencyCode>$currency</cbc:DocumentCurrencyCode>\n")
        customer.buyerReference?.takeIf { it.isNotBlank() }?.let {
            sb.append("  <cbc:BuyerReference>${esc(it)}</cbc:BuyerReference>\n")
        }

        sb.append("  <cac:AccountingSupplierParty>\n")
        sb.append(
            party(
                business.companyName, business.street, business.houseNumber, business.postalCode, business.city,
                business.country, business.vatId, business.taxNumber, sellerTaxNumberForIdentification = business.taxNumber,
            ),
        )
        sb.append("  </cac:AccountingSupplierParty>\n")

        sb.append("  <cac:AccountingCustomerParty>\n")
        sb.append(party(customer.name, customer.street, customer.houseNumber, customer.postalCode, customer.city, customer.country, customer.vatId, null))
        sb.append("  </cac:AccountingCustomerParty>\n")

        if (!business.iban.isNullOrBlank()) {
            sb.append("  <cac:PaymentMeans>\n")
            sb.append("    <cbc:PaymentMeansCode>58</cbc:PaymentMeansCode>\n")
            sb.append("    <cac:PayeeFinancialAccount>\n")
            sb.append("      <cbc:ID>${esc(business.iban)}</cbc:ID>\n")
            if (!business.bic.isNullOrBlank()) {
                sb.append("      <cac:FinancialInstitutionBranch><cbc:ID>${esc(business.bic)}</cbc:ID></cac:FinancialInstitutionBranch>\n")
            }
            sb.append("    </cac:PayeeFinancialAccount>\n")
            sb.append("  </cac:PaymentMeans>\n")
        }

        sb.append("  <cac:TaxTotal>\n")
        sb.append("    <cbc:TaxAmount currencyID=\"$currency\">${totals.totalTax}</cbc:TaxAmount>\n")
        totals.perRate.forEach { per ->
            val (categoryId, exemptionReason) = taxCategoryFor(per.taxRate, business.isKleinunternehmer)
            sb.append("    <cac:TaxSubtotal>\n")
            sb.append("      <cbc:TaxableAmount currencyID=\"$currency\">${per.netAfterDiscount}</cbc:TaxableAmount>\n")
            sb.append("      <cbc:TaxAmount currencyID=\"$currency\">${per.tax}</cbc:TaxAmount>\n")
            sb.append("      <cac:TaxCategory>\n")
            sb.append("        <cbc:ID>$categoryId</cbc:ID>\n")
            sb.append("        <cbc:Percent>${if (categoryId == "S") per.taxRate.percent else BigDecimal.ZERO}</cbc:Percent>\n")
            exemptionReason?.let { sb.append("        <cbc:TaxExemptionReason>${esc(it)}</cbc:TaxExemptionReason>\n") }
            sb.append("        <cac:TaxScheme><cbc:ID>VAT</cbc:ID></cac:TaxScheme>\n")
            sb.append("      </cac:TaxCategory>\n")
            sb.append("    </cac:TaxSubtotal>\n")
        }
        sb.append("  </cac:TaxTotal>\n")

        sb.append("  <cac:LegalMonetaryTotal>\n")
        sb.append("    <cbc:LineExtensionAmount currencyID=\"$currency\">${totals.totalNet}</cbc:LineExtensionAmount>\n")
        sb.append("    <cbc:TaxExclusiveAmount currencyID=\"$currency\">${totals.totalNet}</cbc:TaxExclusiveAmount>\n")
        sb.append("    <cbc:TaxInclusiveAmount currencyID=\"$currency\">${totals.gross}</cbc:TaxInclusiveAmount>\n")
        sb.append("    <cbc:PayableAmount currencyID=\"$currency\">${totals.gross}</cbc:PayableAmount>\n")
        sb.append("  </cac:LegalMonetaryTotal>\n")

        lineItems.sortedBy { it.displayOrder }.forEachIndexed { index, line ->
            val (categoryId, exemptionReason) = taxCategoryFor(line.taxRate, business.isKleinunternehmer)
            val lineNet = line.quantity.multiply(line.netUnitPrice)
            sb.append("  <cac:InvoiceLine>\n")
            sb.append("    <cbc:ID>${index + 1}</cbc:ID>\n")
            sb.append("    <cbc:InvoicedQuantity unitCode=\"C62\">${line.quantity}</cbc:InvoicedQuantity>\n")
            sb.append("    <cbc:LineExtensionAmount currencyID=\"$currency\">$lineNet</cbc:LineExtensionAmount>\n")
            sb.append("    <cac:Item>\n")
            sb.append("      <cbc:Name>${esc(line.description)}</cbc:Name>\n")
            sb.append("      <cac:ClassifiedTaxCategory>\n")
            sb.append("        <cbc:ID>$categoryId</cbc:ID>\n")
            sb.append("        <cbc:Percent>${if (categoryId == "S") line.taxRate.percent else BigDecimal.ZERO}</cbc:Percent>\n")
            exemptionReason?.let { sb.append("        <cbc:TaxExemptionReason>${esc(it)}</cbc:TaxExemptionReason>\n") }
            sb.append("        <cac:TaxScheme><cbc:ID>VAT</cbc:ID></cac:TaxScheme>\n")
            sb.append("      </cac:ClassifiedTaxCategory>\n")
            sb.append("    </cac:Item>\n")
            sb.append("    <cac:Price><cbc:PriceAmount currencyID=\"$currency\">${line.netUnitPrice}</cbc:PriceAmount></cac:Price>\n")
            sb.append("  </cac:InvoiceLine>\n")
        }

        sb.append("</Invoice>\n")
        return sb.toString()
    }

    /** UNCL5305 category: "S" standard-rated, "E" exempt, "AE" reverse charge (§13b UStG) or Kleinunternehmer (§19 UStG). */
    private fun taxCategoryFor(rate: TaxRate, isKleinunternehmer: Boolean): Pair<String, String?> = when {
        isKleinunternehmer -> "E" to "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet."
        rate == TaxRate.REVERSE_CHARGE_0 -> "AE" to "Steuerschuldnerschaft des Leistungsempfängers (§ 13b UStG)."
        rate == TaxRate.EXEMPT_0 -> "E" to "Steuerbefreit gemäß § 4 UStG."
        else -> "S" to null
    }

    /**
     * [sellerTaxNumberForIdentification]: the German XRechnung profile additionally expects the
     * seller's own Finanzamt tax number (not the EU VAT ID) as a `PartyIdentification` under
     * scheme id `BRCO26` — distinct from, and in addition to, the `PartyTaxScheme` below. Only
     * ever passed for the seller/supplier party, never the buyer/customer.
     */
    private fun party(
        name: String, street: String, houseNumber: String, postalCode: String, city: String,
        country: String, vatId: String?, taxNumber: String?, sellerTaxNumberForIdentification: String? = null,
    ): String {
        val sb = StringBuilder()
        sb.append("    <cac:Party>\n")
        sellerTaxNumberForIdentification?.takeIf { it.isNotBlank() }?.let {
            sb.append("      <cac:PartyIdentification>\n")
            sb.append("        <cbc:ID schemeID=\"BRCO26\">${esc(it)}</cbc:ID>\n")
            sb.append("      </cac:PartyIdentification>\n")
        }
        sb.append("      <cac:PartyName><cbc:Name>${esc(name)}</cbc:Name></cac:PartyName>\n")
        sb.append("      <cac:PostalAddress>\n")
        sb.append("        <cbc:StreetName>${esc("$street $houseNumber".trim())}</cbc:StreetName>\n")
        sb.append("        <cbc:CityName>${esc(city)}</cbc:CityName>\n")
        sb.append("        <cbc:PostalZone>${esc(postalCode)}</cbc:PostalZone>\n")
        sb.append("        <cac:Country><cbc:IdentificationCode>${esc(country)}</cbc:IdentificationCode></cac:Country>\n")
        sb.append("      </cac:PostalAddress>\n")
        val taxId = vatId?.takeIf { it.isNotBlank() } ?: taxNumber?.takeIf { it.isNotBlank() }
        taxId?.let {
            sb.append("      <cac:PartyTaxScheme>\n")
            sb.append("        <cbc:CompanyID>${esc(it)}</cbc:CompanyID>\n")
            sb.append("        <cac:TaxScheme><cbc:ID>VAT</cbc:ID></cac:TaxScheme>\n")
            sb.append("      </cac:PartyTaxScheme>\n")
        }
        sb.append("      <cac:PartyLegalEntity><cbc:RegistrationName>${esc(name)}</cbc:RegistrationName></cac:PartyLegalEntity>\n")
        sb.append("    </cac:Party>\n")
        return sb.toString()
    }

    private fun esc(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
