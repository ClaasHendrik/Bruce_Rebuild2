package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoicePdfLayoutTest {

    private fun finalizedInvoice(isKleinunternehmer: Boolean = false, iban: String? = "DE89370400440532013000") = Invoice(
        id = 1,
        customerId = 1,
        status = InvoiceStatus.FINALIZED,
        number = "2027-001",
        invoiceDate = LocalDate.of(2027, 1, 10),
        paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
        dueInDays = 14,
        frozenCustomer = FrozenCustomerSnapshot(
            name = "Musterkunde GmbH", street = "Kundenweg", houseNumber = "5", postalCode = "54321",
            city = "Hamburg", country = "DE", customerNumber = "10001", vatId = null,
            buyerReference = null, taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS,
        ),
        frozenBusiness = FrozenBusinessSnapshot(
            companyName = "Test GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345",
            city = "Berlin", country = "DE", taxNumber = "12/345/67890", vatId = null,
            iban = iban, bic = "COBADEFFXXX", bankAccountHolder = "Test GmbH",
            isKleinunternehmer = isKleinunternehmer,
        ),
    )

    private fun lineItems(count: Int, taxRate: TaxRate = TaxRate.STANDARD_19) = (0 until count).map { index ->
        InvoiceLineItem(
            invoiceId = 1, displayOrder = index, description = "Position $index", quantity = BigDecimal("1"),
            unitLabel = "Stück", netUnitPrice = BigDecimal("10.00"), taxRate = taxRate,
        )
    }

    @Test
    fun `refuses to lay out a cancelled invoice`() {
        val cancelled = finalizedInvoice().copy(status = InvoiceStatus.CANCELLED)
        assertThrows(IllegalStateException::class.java) {
            InvoicePdfLayout.layOut(cancelled, lineItems(1), computeInvoiceTotals(lineItems(1), BigDecimal.ZERO), InvoicePdfLayout.defaultFullLayoutTemplate())
        }
    }

    @Test
    fun `refuses a draft with no snapshot provided by the caller`() {
        val draft = Invoice(customerId = 1)
        assertThrows(IllegalStateException::class.java) {
            InvoicePdfLayout.layOut(draft, lineItems(1), computeInvoiceTotals(lineItems(1), BigDecimal.ZERO), InvoicePdfLayout.defaultFullLayoutTemplate())
        }
    }

    @Test
    fun `a draft preview shows the watermark and omits bank details`() {
        val draft = finalizedInvoice().copy(status = InvoiceStatus.DRAFT, number = null)
        val lines = lineItems(2)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(draft, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        val allText = pages[0].textInstructions.map { it.text }
        assertTrue(allText.any { it.contains("ENTWURF") })
        assertTrue(allText.none { it.contains("IBAN") })
    }

    @Test
    fun `a finalized invoice preview shows no watermark and keeps bank details`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(2)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        val allText = pages[0].textInstructions.map { it.text }
        assertTrue(allText.none { it.contains("ENTWURF") })
        assertTrue(allText.any { it.contains("IBAN") })
    }

    @Test
    fun `a full-layout invoice fits on one page with header, table and totals`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(3)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertEquals(1, pages.size)
        val allText = pages[0].textInstructions.map { it.text }
        assertTrue(allText.contains("2027-001"))
        assertTrue(allText.any { it.contains("Musterkunde GmbH") })
        assertTrue(allText.any { it.contains("Position 0") })
        assertTrue(allText.any { it == "Netto: ${totals.totalNet} €" })
        assertTrue(allText.any { it == "Gesamt: ${totals.gross} €" })
        assertTrue(allText.any { it.contains("IBAN") })
    }

    @Test
    fun `many line items paginate, with header only on the first page and totals only on the last`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(40)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertTrue("expected more than one page for 40 line items", pages.size > 1)
        assertTrue(pages.first().textInstructions.any { it.text == "2027-001" })
        assertTrue("later pages must not repeat the invoice number header", pages.drop(1).none { page -> page.textInstructions.any { it.text == "2027-001" } })
        assertTrue(pages.last().textInstructions.any { it.text == "Gesamt: ${totals.gross} €" })
        assertTrue(pages.dropLast(1).none { page -> page.textInstructions.any { it.text.startsWith("Gesamt:") } })

        val totalRowsDrawn = pages.sumOf { page -> page.textInstructions.count { it.text.startsWith("Position ") } }
        assertEquals(40, totalRowsDrawn)
    }

    @Test
    fun `a multi-page invoice gets a page counter and a continuation note on every non-final page`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(40)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertTrue("expected more than one page for 40 line items", pages.size > 1)
        pages.dropLast(1).forEach { page ->
            assertTrue(page.textInstructions.any { it.text == MultiPageDocument.CONTINUATION_NOTE })
        }
        assertTrue(pages.last().textInstructions.none { it.text == MultiPageDocument.CONTINUATION_NOTE })
        pages.forEachIndexed { index, page ->
            assertTrue(page.textInstructions.any { it.text == "Seite ${index + 1} von ${pages.size}" })
        }
    }

    @Test
    fun `a single-page invoice gets no page counter or continuation note at all`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(2)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertEquals(1, pages.size)
        assertTrue(pages.single().textInstructions.none { it.text == MultiPageDocument.CONTINUATION_NOTE })
        assertTrue(pages.single().textInstructions.none { it.text.startsWith("Seite ") })
    }

    @Test
    fun `a Kleinunternehmer invoice shows the §19 footnote regardless of line tax rates`() {
        val invoice = finalizedInvoice(isKleinunternehmer = true)
        val lines = lineItems(1)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertTrue(pages[0].textInstructions.any { it.text.contains("§ 19 UStG") })
    }

    @Test
    fun `a reverse-charge invoice shows the §13b footnote`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(1, taxRate = TaxRate.REVERSE_CHARGE_0)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, InvoicePdfLayout.defaultFullLayoutTemplate())

        assertTrue(pages[0].textInstructions.any { it.text.contains("§ 13b UStG") })
    }

    @Test
    fun `overlay mode draws only calibrated fields, skipping totals with no calibrated position`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(1)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val overlayTemplate = InvoiceTemplate(
            name = "Letterhead",
            layoutMode = TemplateLayoutMode.OVERLAY,
            fieldPositions = mapOf(TemplateField.INVOICE_NUMBER to FieldPosition(xMm = 150.0, yMm = 60.0)),
            tableAnchor = FieldPosition(xMm = 15.0, yMm = 110.0),
            tableColumns = mapOf(TemplateTableColumn.DESCRIPTION to TableColumnPosition(xOffsetMm = 0.0, widthMm = 100.0)),
        )
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, overlayTemplate)

        val allText = pages[0].textInstructions.map { it.text }
        assertEquals(listOf("2027-001", "Position 0"), allText)
    }

    @Test
    fun `overlay mode draws totals only where the template calibrated a position for them`() {
        val invoice = finalizedInvoice()
        val lines = lineItems(1)
        val totals = computeInvoiceTotals(lines, BigDecimal.ZERO)
        val overlayTemplate = InvoiceTemplate(
            name = "Letterhead",
            layoutMode = TemplateLayoutMode.OVERLAY,
            fieldPositions = mapOf(TemplateField.GROSS_TOTAL to FieldPosition(xMm = 150.0, yMm = 200.0)),
            tableAnchor = FieldPosition(xMm = 15.0, yMm = 110.0),
            tableColumns = mapOf(TemplateTableColumn.DESCRIPTION to TableColumnPosition(xOffsetMm = 0.0, widthMm = 100.0)),
        )
        val pages = InvoicePdfLayout.layOut(invoice, lines, totals, overlayTemplate)

        val allText = pages[0].textInstructions.map { it.text }
        assertTrue(allText.contains("Gesamt: ${totals.gross} €"))
        assertTrue(allText.none { it.startsWith("Netto:") })
    }
}
