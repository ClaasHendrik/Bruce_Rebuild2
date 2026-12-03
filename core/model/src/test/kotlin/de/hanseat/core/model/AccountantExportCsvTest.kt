package de.hanseat.core.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountantExportCsvTest {

    @Test
    fun `german decimal uses a comma, not a dot`() {
        assertEquals("1234,50", CsvFormatting.germanDecimal(BigDecimal("1234.50")))
    }

    @Test
    fun `german date formats as dd dot MM dot yyyy`() {
        assertEquals("05.03.2027", CsvFormatting.germanDate(LocalDate.of(2027, 3, 5)))
    }

    @Test
    fun `a field without special characters is left unquoted`() {
        assertEquals("Hamburg", CsvFormatting.field("Hamburg"))
    }

    @Test
    fun `a field containing the delimiter is quoted`() {
        assertEquals("\"Musterweg 1; Hinterhaus\"", CsvFormatting.field("Musterweg 1; Hinterhaus"))
    }

    @Test
    fun `a field containing a quote doubles it and wraps the whole field`() {
        assertEquals("\"Say \"\"hi\"\"\"", CsvFormatting.field("Say \"hi\""))
    }

    @Test
    fun `rechnungen csv starts with a BOM and always has all four rate column pairs`() {
        val row = AccountantInvoiceRow(
            number = "2027-001", invoiceDate = LocalDate.of(2027, 1, 10), dateOfSupply = LocalDate.of(2027, 1, 10),
            status = InvoiceStatus.FINALIZED, customerName = "Kunde GmbH", customerAddress = "Weg 1, 12345 Stadt",
            customerTaxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
            perRate = listOf(PerRateTotal(TaxRate.STANDARD_19, BigDecimal("100.00"), BigDecimal("19.00"))),
            gross = BigDecimal("119.00"), paidToDate = BigDecimal("119.00"), openAmount = BigDecimal.ZERO,
            lastPaymentDate = LocalDate.of(2027, 1, 15),
        )
        val csv = AccountantExportCsv.rechnungenCsv(listOf(row))

        assertTrue(csv.startsWith(CsvFormatting.BOM))
        val lines = csv.removePrefix(CsvFormatting.BOM).split("\r\n")
        val header = lines[0].split(CsvFormatting.DELIMITER)
        assertEquals(listOf("Netto_19", "Steuer_19", "Netto_7", "Steuer_7", "Netto_0_befreit", "Steuer_0_befreit", "Netto_0_reverse", "Steuer_0_reverse"), header.slice(8..15))

        val dataFields = lines[1].split(CsvFormatting.DELIMITER)
        // Netto_19 / Steuer_19 populated, every other rate pair zeroed, not omitted.
        assertEquals("100,00", dataFields[8])
        assertEquals("19,00", dataFields[9])
        assertEquals("0", dataFields[10])
        assertEquals("119,00", dataFields[16]) // Brutto
    }

    @Test
    fun `positionen csv includes one row per line item with its own percent`() {
        val rows = listOf(
            AccountantLineItemRow("2027-001", 1, "Beratung", BigDecimal("2"), "Std", BigDecimal("50.00"), TaxRate.STANDARD_19, BigDecimal("100.00")),
            AccountantLineItemRow("2027-001", 2, "Material", BigDecimal("1"), "pauschal", BigDecimal("30.00"), TaxRate.REDUCED_7, BigDecimal("30.00")),
        )
        val csv = AccountantExportCsv.positionenCsv(rows)
        val lines = csv.removePrefix(CsvFormatting.BOM).split("\r\n")
        assertEquals(3, lines.size) // header + 2 rows
        assertTrue(lines[1].contains("Beratung"))
        assertTrue(lines[2].contains("Material"))
    }

    @Test
    fun `zahlungen csv handles a payment with no linked invoice number gracefully`() {
        val rows = listOf(AccountantPaymentRow(LocalDate.of(2027, 2, 1), null, BigDecimal("50.00"), "Anzahlung"))
        val csv = AccountantExportCsv.zahlungenCsv(rows)
        assertTrue(csv.contains("50,00"))
    }

    @Test
    fun `zusammenfassung csv includes the business name, period and gross total`() {
        val summary = AccountantExportSummary(
            businessName = "Test GmbH", taxNumber = "12/345/67890", vatId = null,
            periodFrom = LocalDate.of(2027, 1, 1), periodTo = LocalDate.of(2027, 12, 31),
            perRate = listOf(PerRateTotal(TaxRate.STANDARD_19, BigDecimal("1000.00"), BigDecimal("190.00"))),
            grossTotal = BigDecimal("1190.00"), paymentsTotal = BigDecimal("1190.00"),
        )
        val csv = AccountantExportCsv.zusammenfassungCsv(summary)
        assertTrue(csv.contains("Test GmbH"))
        assertTrue(csv.contains("01.01.2027"))
        assertTrue(csv.contains("1190,00"))
    }

    @Test
    fun `liesmich text mentions the period dates`() {
        val text = AccountantExportCsv.liesmichText(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))
        assertTrue(text.contains("01.01.2027"))
        assertTrue(text.contains("31.12.2027"))
    }
}
