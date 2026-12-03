package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeliveryNotePdfLayoutTest {

    private fun deliveryNote() = DeliveryNote(id = 1, orderId = 1, number = "LS-1", createdAt = LocalDate.of(2027, 1, 10))

    private fun customer() = Customer(
        id = 1, name = "Musterkunde GmbH", street = "Kundenweg", houseNumber = "5",
        postalCode = "54321", city = "Hamburg",
    )

    private fun business() = BusinessProfile(companyName = "Test GmbH", street = "Musterweg", houseNumber = "1", postalCode = "12345", city = "Berlin")

    private fun lineItems(count: Int) = (0 until count).map { index ->
        DeliveryNoteLineItem(deliveryNoteId = 1, displayOrder = index, description = "Position $index", quantity = BigDecimal.ONE, unitLabel = "Stück")
    }

    @Test
    fun `a delivery note fits on one page and never shows a price`() {
        val lines = lineItems(2)
        val pages = DeliveryNotePdfLayout.layOut(deliveryNote(), lines, null, customer(), business())

        assertEquals(1, pages.size)
        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.any { it == "LS-1" || it.contains("LS-1") })
        assertFalse(allText.any { it.contains("€") })
    }

    @Test
    fun `an explicit delivery address overrides the customer's own address`() {
        val address = Address(street = "Lieferweg", houseNumber = "9", postalCode = "11111", city = "Köln")
        val pages = DeliveryNotePdfLayout.layOut(deliveryNote(), lineItems(1), address, customer(), business())

        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.any { it.contains("Lieferweg 9") })
    }

    @Test
    fun `with no explicit delivery address, the customer's own address is used`() {
        val pages = DeliveryNotePdfLayout.layOut(deliveryNote(), lineItems(1), null, customer(), business())

        val allText = pages.single().textInstructions.map { it.text }
        assertTrue(allText.any { it.contains("Kundenweg 5") })
    }

    @Test
    fun `many line items paginate, with the signature line only on the last page`() {
        val lines = lineItems(40)
        val pages = DeliveryNotePdfLayout.layOut(deliveryNote(), lines, null, customer(), business())

        assertTrue("expected more than one page for 40 line items", pages.size > 1)
        assertTrue(pages.last().textInstructions.any { it.text == "Ware/Leistung erhalten:" })
        assertFalse(pages.dropLast(1).any { page -> page.textInstructions.any { it.text == "Ware/Leistung erhalten:" } })
        pages.dropLast(1).forEach { page -> assertTrue(page.textInstructions.any { it.text == MultiPageDocument.CONTINUATION_NOTE }) }

        val totalRowsDrawn = pages.sumOf { page -> page.textInstructions.count { it.text.startsWith("Position ") } }
        assertEquals(40, totalRowsDrawn)
    }
}
