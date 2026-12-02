package de.hanseat.core.model

/**
 * §4.1: a gapless, per-calendar-year numbering scheme with a per-device letter suffix so two
 * offline devices can never independently issue the same number. The main device uses no
 * letter ('A'); devices B-F embed their letter. Always derives the next number from the actual
 * maximum already issued in that exact series — never "last number + 1" — so a restored backup
 * or a second device can't cause a skip or a collision. Reused for invoices (no tag) and offers
 * (tag "AN"); a Stornorechnung uses this same function with the invoice's own (no-tag) series.
 */
object SeriesNumbering {

    fun prefix(seriesTag: String?, year: Int, deviceSeriesLetter: Char): String {
        val tagPart = if (seriesTag.isNullOrEmpty()) "" else "$seriesTag-"
        return if (deviceSeriesLetter == 'A') "$tagPart$year-" else "$tagPart$year-$deviceSeriesLetter-"
    }

    /** A loose SQL-LIKE-friendly prefix for the DB query; use [nextNumber]'s strict regex to filter results. */
    fun queryPrefix(seriesTag: String?, year: Int): String {
        val tagPart = if (seriesTag.isNullOrEmpty()) "" else "$seriesTag-"
        return "$tagPart$year-"
    }

    private fun strictRegex(seriesTag: String?, year: Int, deviceSeriesLetter: Char): Regex {
        val tagPart = if (seriesTag.isNullOrEmpty()) "" else Regex.escape("$seriesTag-")
        return if (deviceSeriesLetter == 'A') {
            Regex("^$tagPart$year-(\\d{3,})$")
        } else {
            Regex("^$tagPart$year-${Regex.escape(deviceSeriesLetter.toString())}-(\\d{3,})$")
        }
    }

    /**
     * [candidateNumbers] may loosely over-match (e.g. include another device's lettered series) —
     * this applies the strict per-series regex itself, so callers can pass a broad DB prefetch.
     */
    fun nextNumber(seriesTag: String?, year: Int, deviceSeriesLetter: Char, candidateNumbers: List<String>): String {
        val regex = strictRegex(seriesTag, year, deviceSeriesLetter)
        val maxExisting = candidateNumbers
            .mapNotNull { regex.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        val next = (maxExisting + 1).toString().padStart(3, '0')
        return prefix(seriesTag, year, deviceSeriesLetter) + next
    }
}
