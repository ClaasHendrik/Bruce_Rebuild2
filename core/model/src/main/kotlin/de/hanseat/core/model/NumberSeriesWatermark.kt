package de.hanseat.core.model

/**
 * §2.5: "the invoice-number counter must never move backward as a result of a restore." A
 * restore replaces the whole database outright, which could otherwise reset an invoice series
 * back to an earlier number if the restored backup predates numbers already issued on this
 * device. The watermark is persisted outside the database restore touches (see
 * `NumberSeriesWatermarkStore` in core:data) — this function is just the one-line rule, isolated
 * so it's trivially testable: the next number issued is never lower than either the highest
 * number already in the (possibly just-restored) data, or the watermark.
 */
fun effectiveBaseNumber(highestExistingNumber: Int, watermark: Int?): Int = maxOf(highestExistingNumber, watermark ?: 0)
