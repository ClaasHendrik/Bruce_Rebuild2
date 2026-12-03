package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalTextsTest {

    @Test
    fun `there are exactly the three confirmations the spec requires`() {
        assertEquals(3, LegalTexts.ALL_CONFIRMATIONS.size)
        assertEquals(LegalTexts.CONFIRMATION_BUSINESS_USE, LegalTexts.ALL_CONFIRMATIONS[0])
        assertEquals(LegalTexts.CONFIRMATION_TERMS_ACCEPTED, LegalTexts.ALL_CONFIRMATIONS[1])
        assertEquals(LegalTexts.CONFIRMATION_RESPONSIBILITY, LegalTexts.ALL_CONFIRMATIONS[2])
    }

    @Test
    fun `the current version is a positive, stable number to compare consent against`() {
        assertTrue(LegalTexts.CURRENT_VERSION > 0)
    }

    @Test
    fun `every bundled font has a license entry`() {
        assertEquals(3, LegalTexts.FONT_LICENSES.size)
        LegalTexts.FONT_LICENSES.forEach { assertTrue(it.contains("Open Font License")) }
    }
}
