package de.hanseat.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.BusinessProfile
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.StartPage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val companyName: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "DE",
    val taxNumber: String = "",
    val vatId: String = "",
    val iban: String = "",
    val bic: String = "",
    val bankAccountHolder: String = "",
    val email: String = "",
    val phone: String = "",
    val isKleinunternehmer: Boolean = false,
    val defaultPaymentTermsMode: PaymentTermsMode = PaymentTermsMode.DUE_IN_DAYS,
    val defaultDueDays: String = "14",
    val grossPriceEntryEnabled: Boolean = true,
    val offerDefaultValidityDays: String = "30",
    val offerDefaultIntroText: String = "",
    val offerDefaultClosingText: String = "",
    val eInvoiceEnabled: Boolean = true,
    val startPage: StartPage = StartPage.HOME,
    val fontOption: FontOption = FontOption.STANDARD,
    val deviceSeriesLetter: Char = 'A',
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
)

/** §2.6: the business's own master data ("Betrieb") and this device's app-level settings ("App"). */
class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repository.getBusinessProfile()
            val settings = repository.getAppSettings()
            _uiState.update { state ->
                state.copy(
                    companyName = profile?.companyName.orEmpty(),
                    street = profile?.street.orEmpty(),
                    houseNumber = profile?.houseNumber.orEmpty(),
                    postalCode = profile?.postalCode.orEmpty(),
                    city = profile?.city.orEmpty(),
                    country = profile?.country ?: "DE",
                    taxNumber = profile?.taxNumber.orEmpty(),
                    vatId = profile?.vatId.orEmpty(),
                    iban = profile?.iban.orEmpty(),
                    bic = profile?.bic.orEmpty(),
                    bankAccountHolder = profile?.bankAccountHolder.orEmpty(),
                    email = profile?.email.orEmpty(),
                    phone = profile?.phone.orEmpty(),
                    isKleinunternehmer = profile?.isKleinunternehmer ?: false,
                    defaultPaymentTermsMode = profile?.defaultPaymentTermsMode ?: PaymentTermsMode.DUE_IN_DAYS,
                    defaultDueDays = profile?.defaultDueDays?.toString() ?: "14",
                    grossPriceEntryEnabled = profile?.grossPriceEntryEnabled ?: true,
                    offerDefaultValidityDays = profile?.offerDefaultValidityDays?.toString() ?: "30",
                    offerDefaultIntroText = profile?.offerDefaultIntroText.orEmpty(),
                    offerDefaultClosingText = profile?.offerDefaultClosingText.orEmpty(),
                    eInvoiceEnabled = profile?.eInvoiceEnabled ?: true,
                    startPage = settings?.startPage ?: StartPage.HOME,
                    fontOption = settings?.fontOption ?: FontOption.STANDARD,
                    deviceSeriesLetter = settings?.deviceSeriesLetter ?: 'A',
                    isLoading = false,
                )
            }
        }
    }

    fun onCompanyNameChange(value: String) = _uiState.update { it.copy(companyName = value) }
    fun onStreetChange(value: String) = _uiState.update { it.copy(street = value) }
    fun onHouseNumberChange(value: String) = _uiState.update { it.copy(houseNumber = value) }
    fun onPostalCodeChange(value: String) = _uiState.update { it.copy(postalCode = value) }
    fun onCityChange(value: String) = _uiState.update { it.copy(city = value) }
    fun onCountryChange(value: String) = _uiState.update { it.copy(country = value) }
    fun onTaxNumberChange(value: String) = _uiState.update { it.copy(taxNumber = value) }
    fun onVatIdChange(value: String) = _uiState.update { it.copy(vatId = value) }
    fun onIbanChange(value: String) = _uiState.update { it.copy(iban = value) }
    fun onBicChange(value: String) = _uiState.update { it.copy(bic = value) }
    fun onBankAccountHolderChange(value: String) = _uiState.update { it.copy(bankAccountHolder = value) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value) }
    fun onPhoneChange(value: String) = _uiState.update { it.copy(phone = value) }
    fun onIsKleinunternehmerChange(value: Boolean) = _uiState.update { it.copy(isKleinunternehmer = value) }
    fun onDefaultPaymentTermsModeChange(value: PaymentTermsMode) = _uiState.update { it.copy(defaultPaymentTermsMode = value) }
    fun onDefaultDueDaysChange(value: String) = _uiState.update { it.copy(defaultDueDays = value) }
    fun onGrossPriceEntryEnabledChange(value: Boolean) = _uiState.update { it.copy(grossPriceEntryEnabled = value) }
    fun onOfferDefaultValidityDaysChange(value: String) = _uiState.update { it.copy(offerDefaultValidityDays = value) }
    fun onOfferDefaultIntroTextChange(value: String) = _uiState.update { it.copy(offerDefaultIntroText = value) }
    fun onOfferDefaultClosingTextChange(value: String) = _uiState.update { it.copy(offerDefaultClosingText = value) }
    fun onEInvoiceEnabledChange(value: Boolean) = _uiState.update { it.copy(eInvoiceEnabled = value) }
    fun onStartPageChange(value: StartPage) = _uiState.update { it.copy(startPage = value) }
    fun onFontOptionChange(value: FontOption) = _uiState.update { it.copy(fontOption = value) }
    fun onDeviceSeriesLetterChange(value: Char) = _uiState.update { it.copy(deviceSeriesLetter = value) }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            val existingProfile = repository.getBusinessProfile()
            val profile = (existingProfile ?: BusinessProfile()).copy(
                companyName = state.companyName,
                street = state.street,
                houseNumber = state.houseNumber,
                postalCode = state.postalCode,
                city = state.city,
                country = state.country,
                taxNumber = state.taxNumber.trim().ifBlank { null },
                vatId = state.vatId.trim().ifBlank { null },
                iban = state.iban.trim().ifBlank { null },
                bic = state.bic.trim().ifBlank { null },
                bankAccountHolder = state.bankAccountHolder.trim().ifBlank { null },
                email = state.email.trim().ifBlank { null },
                phone = state.phone.trim().ifBlank { null },
                isKleinunternehmer = state.isKleinunternehmer,
                defaultPaymentTermsMode = state.defaultPaymentTermsMode,
                defaultDueDays = state.defaultDueDays.toIntOrNull() ?: 14,
                grossPriceEntryEnabled = state.grossPriceEntryEnabled,
                offerDefaultValidityDays = state.offerDefaultValidityDays.toIntOrNull() ?: 30,
                offerDefaultIntroText = state.offerDefaultIntroText,
                offerDefaultClosingText = state.offerDefaultClosingText,
                eInvoiceEnabled = state.eInvoiceEnabled,
            )
            try {
                repository.updateBusinessProfile(profile)
                val existingSettings = repository.getAppSettings() ?: AppSettings()
                repository.updateAppSettings(
                    existingSettings.copy(
                        startPage = state.startPage, fontOption = state.fontOption, deviceSeriesLetter = state.deviceSeriesLetter,
                    ),
                )
                _uiState.update { it.copy(isSaved = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }
}
