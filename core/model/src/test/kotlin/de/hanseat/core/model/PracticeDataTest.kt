package de.hanseat.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeDataTest {
    private fun customer(name: String) = Customer(
        name = name,
        street = "Musterstraße",
        houseNumber = "1",
        postalCode = "12345",
        city = "Berlin",
    )

    @Test
    fun `name with reserved prefix is practice data`() {
        assertTrue(customer("Testkunde – Müller").isPracticeData())
    }

    @Test
    fun `ordinary customer name is not practice data`() {
        assertFalse(customer("Müller GmbH").isPracticeData())
    }
}
