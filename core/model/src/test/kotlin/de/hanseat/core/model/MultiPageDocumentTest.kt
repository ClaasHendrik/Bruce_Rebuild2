package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiPageDocumentTest {

    @Test
    fun `an empty list of rows still produces exactly one (empty) page`() {
        val pages = MultiPageDocument.paginate(emptyList<Int>(), rowsPerPage = 5)
        assertEquals(1, pages.size)
        assertTrue(pages.single().isEmpty())
    }

    @Test
    fun `rows that fit on one page produce exactly one page`() {
        val pages = MultiPageDocument.paginate((1..3).toList(), rowsPerPage = 5)
        assertEquals(1, pages.size)
        assertEquals(listOf(1, 2, 3), pages.single())
    }

    @Test
    fun `rows that overflow one page continue onto further pages, never splitting a row`() {
        val pages = MultiPageDocument.paginate((1..12).toList(), rowsPerPage = 5)
        assertEquals(3, pages.size)
        assertEquals(listOf(1, 2, 3, 4, 5), pages[0])
        assertEquals(listOf(6, 7, 8, 9, 10), pages[1])
        assertEquals(listOf(11, 12), pages[2])
    }

    @Test
    fun `a single-page document gets no footer at all`() {
        val footer = MultiPageDocument.footerInstructions(pageIndex = 0, totalPages = 1, pageWidthMm = 210.0, footerYMm = 280.0)
        assertTrue(footer.isEmpty())
    }

    @Test
    fun `a non-final page of a multi-page document gets both the continuation note and the page counter`() {
        val footer = MultiPageDocument.footerInstructions(pageIndex = 0, totalPages = 2, pageWidthMm = 210.0, footerYMm = 280.0)
        assertEquals(2, footer.size)
        assertTrue(footer.any { it.text == MultiPageDocument.CONTINUATION_NOTE })
        assertTrue(footer.any { it.text == "Seite 1 von 2" })
    }

    @Test
    fun `the final page of a multi-page document gets only the page counter, no continuation note`() {
        val footer = MultiPageDocument.footerInstructions(pageIndex = 1, totalPages = 2, pageWidthMm = 210.0, footerYMm = 280.0)
        assertEquals(1, footer.size)
        assertEquals("Seite 2 von 2", footer.single().text)
    }

    @Test
    fun `rowsPerPage never goes below one, even if the table starts very low on the page`() {
        val rows = MultiPageDocument.rowsPerPage(pageHeightMm = 297.0, bottomMarginMm = 25.0, tableStartYMm = 290.0, rowHeightMm = 7.0)
        assertEquals(1, rows)
    }
}
