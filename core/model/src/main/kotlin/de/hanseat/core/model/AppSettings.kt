package de.hanseat.core.model

/** §2.8: which screen the app opens on at cold start. */
enum class StartPage {
    HOME,
    INVOICE_LIST,
}

/** §2.17: "Standard" vs. "Besonders gut lesbar" (Atkinson Hyperlegible). */
enum class FontOption {
    STANDARD,
    ATKINSON_HYPERLEGIBLE,
}

/**
 * §2.6 "App" tab / §3 "UI preferences": device- and app-level settings that are not business
 * data (that's [BusinessProfile]). Single row, local to this device/install.
 */
data class AppSettings(
    val id: Long = 1, // single row
    val startPage: StartPage = StartPage.HOME,
    val fontOption: FontOption = FontOption.STANDARD,
    /** §4.1: this device's letter suffix in the invoice-number series (A if unset/first device). */
    val deviceSeriesLetter: Char = 'A',
    val backupDestinationUri: String? = null,
    val backupEncryptionEnabled: Boolean = true,
    val lastSuccessfulBackupAtEpochSeconds: Long? = null,
    /** §2.8: so the Home dashboard's backup warning can tell "never run" apart from "ran and failed". */
    val lastBackupFailedAtEpochSeconds: Long? = null,
    /** §2.3.7: permanently disabled the moment the first real invoice is finalized. */
    val practiceDataDeletionPermanentlyDisabled: Boolean = false,
    /** §2.19: version of the legal texts this device's user has confirmed, and when. */
    val legalTextsConsentedVersion: Int? = null,
    val legalTextsConsentedAtEpochSeconds: Long? = null,
)

/** §2.9: a remembered sort/filter choice for one list screen. */
data class ListPreference(
    val listId: String,
    val sortField: String,
    val sortAscending: Boolean,
    val filter: String? = null,
)
