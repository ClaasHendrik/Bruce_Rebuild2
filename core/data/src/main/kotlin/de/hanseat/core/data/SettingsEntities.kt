package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.BusinessProfile
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.StartPage
import kotlinx.coroutines.flow.Flow

/** §2.6 "Betrieb" tab: single row (id is always 1). */
@Entity(tableName = "business_profile")
data class BusinessProfileEntity(
    @PrimaryKey val id: Long = 1,
    val companyName: String,
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String,
    val taxNumber: String?,
    val vatId: String?,
    val iban: String?,
    val bic: String?,
    val bankAccountHolder: String?,
    val email: String?,
    val phone: String?,
    val isKleinunternehmer: Boolean,
    val defaultPaymentTermsMode: PaymentTermsMode,
    val defaultDueDays: Int,
    val grossPriceEntryEnabled: Boolean,
    val offerDefaultValidityDays: Int,
    val offerDefaultIntroText: String,
    val offerDefaultClosingText: String,
    val eInvoiceEnabled: Boolean,
)

fun BusinessProfileEntity.toDomain() = BusinessProfile(
    id, companyName, street, houseNumber, postalCode, city, country, taxNumber, vatId, iban, bic,
    bankAccountHolder, email, phone, isKleinunternehmer, defaultPaymentTermsMode, defaultDueDays,
    grossPriceEntryEnabled, offerDefaultValidityDays, offerDefaultIntroText, offerDefaultClosingText,
    eInvoiceEnabled,
)

fun BusinessProfile.toEntity() = BusinessProfileEntity(
    id, companyName, street, houseNumber, postalCode, city, country, taxNumber, vatId, iban, bic,
    bankAccountHolder, email, phone, isKleinunternehmer, defaultPaymentTermsMode, defaultDueDays,
    grossPriceEntryEnabled, offerDefaultValidityDays, offerDefaultIntroText, offerDefaultClosingText,
    eInvoiceEnabled,
)

/** §2.6 "App" tab / §3 "UI preferences": single row (id is always 1), not business data. */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Long = 1,
    val startPage: StartPage,
    val fontOption: FontOption,
    val deviceSeriesLetter: Char,
    val backupDestinationUri: String?,
    val backupEncryptionEnabled: Boolean,
    val lastSuccessfulBackupAtEpochSeconds: Long?,
    val lastBackupFailedAtEpochSeconds: Long?,
    val practiceDataDeletionPermanentlyDisabled: Boolean,
    val legalTextsConsentedVersion: Int?,
    val legalTextsConsentedAtEpochSeconds: Long?,
)

fun AppSettingsEntity.toDomain() = AppSettings(
    id, startPage, fontOption, deviceSeriesLetter, backupDestinationUri, backupEncryptionEnabled,
    lastSuccessfulBackupAtEpochSeconds, lastBackupFailedAtEpochSeconds, practiceDataDeletionPermanentlyDisabled,
    legalTextsConsentedVersion, legalTextsConsentedAtEpochSeconds,
)

fun AppSettings.toEntity() = AppSettingsEntity(
    id, startPage, fontOption, deviceSeriesLetter, backupDestinationUri, backupEncryptionEnabled,
    lastSuccessfulBackupAtEpochSeconds, lastBackupFailedAtEpochSeconds, practiceDataDeletionPermanentlyDisabled,
    legalTextsConsentedVersion, legalTextsConsentedAtEpochSeconds,
)

@Dao
interface BusinessProfileDao {
    @Update
    suspend fun update(entity: BusinessProfileEntity)

    @Query("INSERT OR IGNORE INTO business_profile (id, companyName, street, houseNumber, postalCode, city, country, taxNumber, vatId, iban, bic, bankAccountHolder, email, phone, isKleinunternehmer, defaultPaymentTermsMode, defaultDueDays, grossPriceEntryEnabled, offerDefaultValidityDays, offerDefaultIntroText, offerDefaultClosingText, eInvoiceEnabled) VALUES (1, '', '', '', '', '', 'DE', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, 'DUE_IN_DAYS', 14, 1, 30, '', '', 1)")
    suspend fun ensureRowExists()

    @Query("SELECT * FROM business_profile WHERE id = 1")
    fun observe(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profile WHERE id = 1")
    suspend fun get(): BusinessProfileEntity?
}

@Dao
interface AppSettingsDao {
    @Update
    suspend fun update(entity: AppSettingsEntity)

    // deviceSeriesLetter is a Char column, which Room stores as INTEGER (the Unicode code point);
    // 65 is 'A' — a text literal here would not get numeric-coerced by SQLite's INTEGER affinity.
    @Query("INSERT OR IGNORE INTO app_settings (id, startPage, fontOption, deviceSeriesLetter, backupDestinationUri, backupEncryptionEnabled, lastSuccessfulBackupAtEpochSeconds, lastBackupFailedAtEpochSeconds, practiceDataDeletionPermanentlyDisabled, legalTextsConsentedVersion, legalTextsConsentedAtEpochSeconds) VALUES (1, 'HOME', 'STANDARD', 65, NULL, 1, NULL, NULL, 0, NULL, NULL)")
    suspend fun ensureRowExists()

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?
}
