package de.hanseat.core.data

/**
 * §2.5: a persisted "highest number ever issued" per series, kept OUTSIDE anything a backup
 * restore touches — the whole point is that restoring an older backup must never make the next
 * invoice number go backward (see [de.hanseat.core.model.effectiveBaseNumber]). The app-layer
 * implementation backs this with Android `SharedPreferences`, which a database restore (which
 * only replaces the Room database file) never resets.
 */
interface NumberSeriesWatermarkStore {
    suspend fun highWaterMark(seriesKey: String): Int?

    /** A no-op if [number] is not higher than what's already stored. */
    suspend fun advance(seriesKey: String, number: Int)
}
