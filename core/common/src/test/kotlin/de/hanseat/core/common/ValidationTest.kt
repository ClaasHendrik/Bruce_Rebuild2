package de.hanseat.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {
    @Test
    fun `well-known valid German IBAN passes the mod-97 checksum`() {
        assertTrue(Validation.isValidIban("DE89 3704 0044 0532 0130 00"))
    }

    @Test
    fun `IBAN with a corrupted digit fails the checksum`() {
        assertFalse(Validation.isValidIban("DE88 3704 0044 0532 0130 00"))
    }

    @Test
    fun `German VAT ID format is checked`() {
        assertTrue(Validation.isValidVatIdFormat("DE123456789"))
        assertFalse(Validation.isValidVatIdFormat("DE12345678")) // one digit short
    }

    @Test
    fun `unknown country's VAT ID format is not blocked`() {
        assertTrue(Validation.isValidVatIdFormat("XX12345"))
    }

    @Test
    fun `German postal code must be exactly 5 digits`() {
        assertTrue(Validation.isValidPostalCodeFormat("12345", "DE"))
        assertFalse(Validation.isValidPostalCodeFormat("1234", "DE"))
    }

    @Test
    fun `blank postal code is not a format error`() {
        assertTrue(Validation.isValidPostalCodeFormat("", "DE"))
    }

    @Test
    fun `plausible and implausible email addresses`() {
        assertTrue(Validation.isPlausibleEmail("kontakt@beispiel.de"))
        assertFalse(Validation.isPlausibleEmail("not-an-email"))
    }

    @Test
    fun `national German phone number normalizes to international format`() {
        assertEquals("+49 123 456789", Validation.normalizeGermanPhoneToInternational("0123 456789"))
    }

    @Test
    fun `already-international phone number is left unchanged`() {
        assertEquals("+49 123 456789", Validation.normalizeGermanPhoneToInternational("+49 123 456789"))
    }
}
