package de.hanseat.core.data

import de.hanseat.core.common.Validation
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.BusinessProfile
import de.hanseat.core.model.InvalidIbanException
import de.hanseat.core.model.InvalidPostalCodeException
import de.hanseat.core.model.InvalidVatIdException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.6: the business's own master data ("Betrieb" tab) and this device's app-level settings
 * ("App" tab, not business data — §3). Both are always exactly one row, seeded by
 * `ensureRowExists()` at app startup.
 */
class SettingsRepository(
    private val businessProfileDao: BusinessProfileDao,
    private val appSettingsDao: AppSettingsDao,
) {
    fun observeBusinessProfile(): Flow<BusinessProfile?> = businessProfileDao.observe().map { it?.toDomain() }

    suspend fun getBusinessProfile(): BusinessProfile? = businessProfileDao.get()?.toDomain()

    suspend fun updateBusinessProfile(profile: BusinessProfile) {
        if (profile.postalCode.isNotBlank() && !Validation.isValidPostalCodeFormat(profile.postalCode, profile.country)) {
            throw InvalidPostalCodeException(profile.postalCode, profile.country)
        }
        profile.vatId?.takeIf { it.isNotBlank() }?.let {
            if (!Validation.isValidVatIdFormat(it)) throw InvalidVatIdException(it)
        }
        profile.iban?.takeIf { it.isNotBlank() }?.let {
            if (!Validation.isValidIban(it)) throw InvalidIbanException(it)
        }
        businessProfileDao.update(profile.toEntity())
    }

    fun observeAppSettings(): Flow<AppSettings?> = appSettingsDao.observe().map { it?.toDomain() }

    suspend fun getAppSettings(): AppSettings? = appSettingsDao.get()?.toDomain()

    suspend fun updateAppSettings(settings: AppSettings) = appSettingsDao.update(settings.toEntity())
}
