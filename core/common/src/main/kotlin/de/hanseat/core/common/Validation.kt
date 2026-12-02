package de.hanseat.core.common

import java.math.BigInteger

/**
 * §4.8: hard-block validators for structurally-wrong data (IBAN checksum, a VAT ID or postal
 * code that doesn't match its country's *known* format), and soft-warn checks/normalization for
 * data that's merely unverifiable from the device alone. An unknown country's format is not
 * itself an error — there is nothing to check it against, so these return `true` (valid) rather
 * than blocking on a format this app simply doesn't know.
 */
object Validation {

    /** ISO 7064 mod-97-10 checksum, per the IBAN standard. */
    fun isValidIban(raw: String): Boolean {
        val iban = raw.replace(" ", "").uppercase()
        if (iban.length < 4 || !iban.matches(Regex("^[A-Z0-9]+$"))) return false
        val rearranged = iban.substring(4) + iban.substring(0, 4)
        val numeric = rearranged.map { c -> if (c.isDigit()) c.toString() else (c - 'A' + 10).toString() }
            .joinToString("")
        return try {
            BigInteger(numeric).mod(BigInteger.valueOf(97)) == BigInteger.ONE
        } catch (e: NumberFormatException) {
            false
        }
    }

    private val vatIdPatternsByCountry: Map<String, Regex> = mapOf(
        "DE" to Regex("^DE\\d{9}$"),
        "AT" to Regex("^ATU\\d{8}$"),
        "NL" to Regex("^NL\\d{9}B\\d{2}$"),
        "BE" to Regex("^BE0\\d{9}$"),
        "FR" to Regex("^FR[A-Z0-9]{2}\\d{9}$"),
        "IT" to Regex("^IT\\d{11}$"),
        "ES" to Regex("^ES[A-Z0-9]\\d{7}[A-Z0-9]$"),
        "PL" to Regex("^PL\\d{10}$"),
        "CZ" to Regex("^CZ\\d{8,10}$"),
        "DK" to Regex("^DK\\d{8}$"),
        "LU" to Regex("^LU\\d{8}$"),
        "CH" to Regex("^CHE\\d{9}(MWST|TVA|IVA)?$"),
    )

    fun isValidVatIdFormat(vatId: String): Boolean {
        val normalized = vatId.replace(" ", "").replace("-", "").uppercase()
        val pattern = vatIdPatternsByCountry[normalized.take(2)] ?: return true
        return pattern.matches(normalized)
    }

    private val postalCodePatternsByCountry: Map<String, Regex> = mapOf(
        "DE" to Regex("^\\d{5}$"),
        "AT" to Regex("^\\d{4}$"),
        "CH" to Regex("^\\d{4}$"),
        "NL" to Regex("^\\d{4}\\s?[A-Z]{2}$"),
        "FR" to Regex("^\\d{5}$"),
        "BE" to Regex("^\\d{4}$"),
        "IT" to Regex("^\\d{5}$"),
        "ES" to Regex("^\\d{5}$"),
        "PL" to Regex("^\\d{2}-\\d{3}$"),
        "CZ" to Regex("^\\d{3}\\s?\\d{2}$"),
        "LU" to Regex("^\\d{4}$"),
        "DK" to Regex("^\\d{4}$"),
    )

    /** A blank postal code is a soft-warn case (§4.8), not handled here — only format matters. */
    fun isValidPostalCodeFormat(postalCode: String, countryCode: String): Boolean {
        if (postalCode.isBlank()) return true
        val pattern = postalCodePatternsByCountry[countryCode.uppercase()] ?: return true
        return pattern.matches(postalCode.trim())
    }

    /** Soft-warn only: syntactically plausible, never verifiable from the device alone. */
    fun isPlausibleEmail(email: String): Boolean = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())

    /** Soft-warn only. */
    fun isPlausiblePhoneNumber(phone: String): Boolean {
        val cleaned = phone.filter { it.isDigit() || it == '+' }
        return cleaned.length >= 6 && cleaned.count { it == '+' } <= 1
    }

    /**
     * §4.8: a German national-format number ("0123 456789") becomes international format
     * ("+49 123 456789"); anything already international, or not recognisably national-format,
     * is left unchanged.
     */
    fun normalizeGermanPhoneToInternational(phone: String): String {
        val trimmed = phone.trim()
        return when {
            trimmed.startsWith("+") -> trimmed
            trimmed.startsWith("0") -> "+49 " + trimmed.removePrefix("0").trimStart()
            else -> trimmed
        }
    }
}
