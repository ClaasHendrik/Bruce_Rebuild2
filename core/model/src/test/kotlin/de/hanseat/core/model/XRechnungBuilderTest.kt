package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

class XRechnungBuilderTest {

    private fun finalizedInvoice(
        isKleinunternehmer: Boolean = false,
        cancelsInvoiceId: Long? = null,
        isRetroactiveImport: Boolean = false,
    ) = Invoice(
        id = 1,
        customerId = 1,
        status = InvoiceStatus.FINALIZED,
        number = "2027-001",
        invoiceDate = LocalDate.of(2027, 1, 10),
        frozenCustomer = FrozenCustomerSnapshot(
            name = "Musterkunde GmbH", street = "Kundenweg", houseNumber = "5", postalCode = "54321",
            city = "Hamburg", country = "DE", customerNumber = "10001", vatId = "DE987654321",
            buyerReference = "04011000-1234567890-06", taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS,
        ),
        frozenBusiness = FrozenBusinessSnapshot(
            companyName = "Test GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345",
            city = "Berlin", country = "DE", taxNumber = "12/345/67890", vatId = "DE123456789",
            iban = "DE89370400440532013000", bic = "COBADEFFXXX", bankAccountHolder = "Test GmbH",
            isKleinunternehmer = isKleinunternehmer,
        ),
        cancelsInvoiceId = cancelsInvoiceId,
        isRetroactiveImport = isRetroactiveImport,
    )

    private fun sampleLines() = listOf(
        InvoiceLineItem(
            invoiceId = 1, displayOrder = 0, description = "Beratung", quantity = BigDecimal("2"),
            unitLabel = "Stunde", netUnitPrice = BigDecimal("50.00"), taxRate = TaxRate.STANDARD_19,
        ),
    )

    private fun parseXml(xml: String): Element {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        return factory.newDocumentBuilder().parse(xml.byteInputStream()).documentElement
    }

    @Test
    fun `refuses to build for a non-finalized invoice`() {
        val draft = Invoice(customerId = 1)
        assertThrows(IllegalStateException::class.java) {
            XRechnungBuilder.build(draft, sampleLines(), computeInvoiceTotals(sampleLines(), BigDecimal.ZERO))
        }
    }

    @Test
    fun `produces well-formed XML with the invoice number and totals`() {
        val invoice = finalizedInvoice()
        val totals = computeInvoiceTotals(sampleLines(), BigDecimal.ZERO)
        val xml = XRechnungBuilder.build(invoice, sampleLines(), totals)

        val root = parseXml(xml)
        assertEquals("Invoice", root.localName)
        assertEquals("2027-001", root.getElementsByTagNameNS("*", "ID").item(0).textContent)
        assertEquals("380", root.getElementsByTagNameNS("*", "InvoiceTypeCode").item(0).textContent)
        assertEquals(
            totals.gross.toString(),
            (root.getElementsByTagNameNS("*", "PayableAmount").item(0)).textContent,
        )
    }

    @Test
    fun `a Storno uses credit note type code 381`() {
        val invoice = finalizedInvoice(cancelsInvoiceId = 5)
        val totals = computeInvoiceTotals(sampleLines(), BigDecimal.ZERO)
        val xml = XRechnungBuilder.build(invoice, sampleLines(), totals)
        val root = parseXml(xml)
        assertEquals("381", root.getElementsByTagNameNS("*", "InvoiceTypeCode").item(0).textContent)
    }

    @Test
    fun `a Kleinunternehmer invoice marks every line as VAT-exempt regardless of its nominal rate`() {
        val invoice = finalizedInvoice(isKleinunternehmer = true)
        val totals = computeInvoiceTotals(sampleLines(), BigDecimal.ZERO)
        val xml = XRechnungBuilder.build(invoice, sampleLines(), totals)
        val root = parseXml(xml)

        val categoryIds = root.getElementsByTagNameNS("*", "ClassifiedTaxCategory")
        for (i in 0 until categoryIds.length) {
            val category = categoryIds.item(i) as Element
            assertEquals("E", category.getElementsByTagNameNS("*", "ID").item(0).textContent)
        }
        assertTrue(xml.contains("§ 19 UStG"))
    }

    @Test
    fun `refuses to build for a retroactively imported invoice`() {
        val invoice = finalizedInvoice(isRetroactiveImport = true)
        assertThrows(IllegalStateException::class.java) {
            XRechnungBuilder.build(invoice, sampleLines(), computeInvoiceTotals(sampleLines(), BigDecimal.ZERO))
        }
    }

    @Test
    fun `emits the seller's tax number as a BRCO26 PartyIdentification`() {
        val invoice = finalizedInvoice()
        val totals = computeInvoiceTotals(sampleLines(), BigDecimal.ZERO)
        val xml = XRechnungBuilder.build(invoice, sampleLines(), totals)
        val root = parseXml(xml)

        val supplierParty = root.getElementsByTagNameNS("*", "AccountingSupplierParty").item(0) as Element
        val partyIdentification = supplierParty.getElementsByTagNameNS("*", "PartyIdentification")
        assertEquals(1, partyIdentification.length)
        val id = (partyIdentification.item(0) as Element).getElementsByTagNameNS("*", "ID").item(0) as Element
        assertEquals("BRCO26", id.getAttribute("schemeID"))
        assertEquals("12/345/67890", id.textContent)

        val customerParty = root.getElementsByTagNameNS("*", "AccountingCustomerParty").item(0) as Element
        assertEquals(0, customerParty.getElementsByTagNameNS("*", "PartyIdentification").length)
    }

    @Test
    fun `round-trips through the receiving parser`() {
        val invoice = finalizedInvoice()
        val totals = computeInvoiceTotals(sampleLines(), BigDecimal.ZERO)
        val xml = XRechnungBuilder.build(invoice, sampleLines(), totals)

        val parsed = EInvoiceParser.parse(xml.toByteArray())
        assertEquals("2027-001", parsed.number)
        assertEquals(LocalDate.of(2027, 1, 10), parsed.issueDate)
        assertEquals("Test GmbH", parsed.sellerName)
        assertEquals(totals.gross, parsed.total)
        assertEquals(EInvoiceSyntax.UBL, parsed.syntax)
        assertEquals(false, parsed.isCreditNote)
    }
}
