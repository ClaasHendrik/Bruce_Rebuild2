package de.hanseat.app.backup

import android.content.Context
import de.hanseat.core.data.NumberSeriesWatermarkStore

/**
 * §2.5: backs [NumberSeriesWatermarkStore] with a plain `SharedPreferences` file that a backup
 * restore never touches (restore only replaces the Room database file) — see that interface's
 * own doc comment for why this has to live outside the database.
 */
class SharedPreferencesNumberSeriesWatermarkStore(context: Context) : NumberSeriesWatermarkStore {
    private val prefs = context.applicationContext.getSharedPreferences("number_series_watermarks", Context.MODE_PRIVATE)

    override suspend fun highWaterMark(seriesKey: String): Int? =
        prefs.getInt(seriesKey, -1).takeIf { it >= 0 }

    override suspend fun advance(seriesKey: String, number: Int) {
        val current = prefs.getInt(seriesKey, -1)
        if (number > current) prefs.edit().putInt(seriesKey, number).apply()
    }
}
