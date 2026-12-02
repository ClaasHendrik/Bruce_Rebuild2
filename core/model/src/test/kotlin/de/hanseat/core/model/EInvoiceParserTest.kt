package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EInvoiceParserTest {

    private val minimalCii = """
        <?xml version="1.0" encoding="UTF-8"?>
        <rsm:CrossIndustryInvoice
            xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100"
            xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100"
            xmlns:udt="urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100">
          <rsm:ExchangedDocument>
            <ram:ID>RE-2027-042</ram:ID>
            <ram:TypeCode>380</ram:TypeCode>
            <ram:IssueDateTime><udt:DateTimeString format="102">20270215</udt:DateTimeString></ram:IssueDateTime>
          </rsm:ExchangedDocument>
          <rsm:SupplyChainTradeTransaction>
            <ram:ApplicableHeaderTradeAgreement>
              <ram:SellerTradeParty><ram:Name>Lieferant AG</ram:Name></ram:SellerTradeParty>
            </ram:ApplicableHeaderTradeAgreement>
            <ram:ApplicableHeaderTradeSettlement>
              <ram:InvoiceCurrencyCode>EUR</ram:InvoiceCurrencyCode>
              <ram:SpecifiedTradePaymentTerms>
                <ram:DueDateDateTime><udt:DateTimeString format="102">20270301</udt:DateTimeString></ram:DueDateDateTime>
              </ram:SpecifiedTradePaymentTerms>
              <ram:SpecifiedTradeSettlementHeaderMonetarySummation>
                <ram:GrandTotalAmount>238.00</ram:GrandTotalAmount>
              </ram:SpecifiedTradeSettlementHeaderMonetarySummation>
            </ram:ApplicableHeaderTradeSettlement>
          </rsm:SupplyChainTradeTransaction>
        </rsm:CrossIndustryInvoice>
    """.trimIndent()

    @Test
    fun `parses a minimal CII invoice`() {
        val parsed = EInvoiceParser.parse(minimalCii.toByteArray())
        assertEquals("RE-2027-042", parsed.number)
        assertEquals("Lieferant AG", parsed.sellerName)
        assertEquals(LocalDate.of(2027, 2, 15), parsed.issueDate)
        assertEquals(LocalDate.of(2027, 3, 1), parsed.dueDate)
        assertEquals(BigDecimal("238.00"), parsed.total)
        assertEquals("EUR", parsed.currency)
        assertEquals(EInvoiceSyntax.CII, parsed.syntax)
        assertEquals(false, parsed.isCreditNote)
    }

    @Test
    fun `a CII type code 381 is a credit note`() {
        val creditNote = minimalCii.replace("<ram:TypeCode>380</ram:TypeCode>", "<ram:TypeCode>381</ram:TypeCode>")
        val parsed = EInvoiceParser.parse(creditNote.toByteArray())
        assertEquals(true, parsed.isCreditNote)
    }

    @Test
    fun `refuses a file with no recognizable e-invoice root element`() {
        val notAnInvoice = "<SomethingElse><Foo>bar</Foo></SomethingElse>"
        assertThrows(EInvoiceParseException::class.java) {
            EInvoiceParser.parse(notAnInvoice.toByteArray())
        }
    }

    @Test
    fun `refuses a CII document missing its invoice number`() {
        val missingNumber = minimalCii.replace("<ram:ID>RE-2027-042</ram:ID>", "")
        assertThrows(EInvoiceParseException::class.java) {
            EInvoiceParser.parse(missingNumber.toByteArray())
        }
    }
}
