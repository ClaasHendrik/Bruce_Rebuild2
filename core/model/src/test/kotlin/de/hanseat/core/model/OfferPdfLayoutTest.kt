package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfferPdfLayoutTest {

    private fun finishedOffer(introText: String = "", closingText: String = "") = Offer(
        id = 1, customerId = 1, status = OfferStatus.FINISHED, number = "AN-2027-001",
        offerDate = LocalDate.of(2027, 1, 10), validUntil = LocalDate.of(2027, 2, 9),
        introText = introText, closingText = closingText,
    )

    private fun customer() = Customer(
        id = 1, name = "Musterkunde GmbH", street = "Kundenweg", houseNumber = "5",
        postalCode = "54321", city = "Hamburg",
    )

    private fun business() = BusinessProfile(companyName = "Test GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345", city = "Berlin")

    private fun lineItems(count: Int) = (0 until count).map { index ->
        OfferLineItem(
            offerId = 1, displayOrder = index, description = "Position $index", quantity = BigDecimal.ONE,
            unitLabel = "Stück", netUnitPrice = BigDecimal("10.00"), taxRate = TaxRate.STANDARD_19,
        )
    }

    @Test
    fun `a draft offer renders with the draft watermark and no validity date`() {
        val draft = Offer(customerId = 1)
        val lines = lineItems(1)
        val totals = computeInvoiceTotalsFor(lines)
        val pages = OfferPdfLayout.layOut(draft, lines, customer(), business(), totals)

        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.any { it.contains("Angebotsentwurf") })
        assertTrue(allText.none { it.startsWith("Gültig bis:") })
    }

    @Test
    fun `a finished offer shows no draft watermark`() {
        val offer = finishedOffer()
        val lines = lineItems(1)
        val totals = computeInvoiceTotalsFor(lines)
        val pages = OfferPdfLayout.layOut(offer, lines, customer(), business(), totals)

        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.none { it.contains("Angebotsentwurf") })
        assertTrue(allText.any { it.startsWith("Gültig bis:") })
    }

    @Test
    fun `a finished offer fits on one page with header, table and totals`() {
        val offer = finishedOffer()
        val lines = lineItems(2)
        val totals = computeInvoiceTotalsFor(lines)
        val pages = OfferPdfLayout.layOut(offer, lines, customer(), business(), totals)

        assertEquals(1, pages.size)
        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.any { it.contains("AN-2027-001") })
        assertTrue(allText.any { it.contains("Gesamt:") })
    }

    @Test
    fun `many line items paginate, with the offer number only on the first page and totals only on the last`() {
        val offer = finishedOffer()
        val lines = lineItems(40)
        val totals = computeInvoiceTotalsFor(lines)
        val pages = OfferPdfLayout.layOut(offer, lines, customer(), business(), totals)

        assertTrue("expected more than one page for 40 line items", pages.size > 1)
        assertTrue(pages.first().textInstructions.any { it.text.contains("AN-2027-001") })
        assertTrue(pages.drop(1).none { page -> page.textInstructions.any { it.text.contains("AN-2027-001") } })
        assertTrue(pages.last().textInstructions.any { it.text.startsWith("Gesamt:") })
        assertTrue(pages.dropLast(1).none { page -> page.textInstructions.any { it.text.startsWith("Gesamt:") } })
        pages.dropLast(1).forEach { page -> assertTrue(page.textInstructions.any { it.text == MultiPageDocument.CONTINUATION_NOTE }) }
    }

    private fun computeInvoiceTotalsFor(lines: List<OfferLineItem>): InvoiceTotals {
        val asInvoiceLines = lines.map { InvoiceLineItem(invoiceId = 0, displayOrder = it.displayOrder, description = it.description, quantity = it.quantity, unitLabel = it.unitLabel, netUnitPrice = it.netUnitPrice, taxRate = it.taxRate) }
        return computeInvoiceTotals(asInvoiceLines, BigDecimal.ZERO)
    }
}
