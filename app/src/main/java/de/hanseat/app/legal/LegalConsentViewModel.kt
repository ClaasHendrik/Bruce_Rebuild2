package de.hanseat.app.legal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.LegalTexts
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LegalConsentUiState(
    val checkedConfirmations: Set<Int> = emptySet(),
    val isConfirmed: Boolean = false,
) {
    val allChecked: Boolean get() = checkedConfirmations.size == LegalTexts.ALL_CONFIRMATIONS.size
}

/**
 * §2.19: "three confirmations must be ticked before the app can be used ... the consent date and
 * version are stored." [HanseatNavHost] (or whatever gates app entry) checks
 * [de.hanseat.core.model.AppSettings.legalTextsConsentedVersion] against [LegalTexts.CURRENT_VERSION]
 * and shows this screen first whenever they don't match — including the very first start, where
 * the stored version is null.
 */
class LegalConsentViewModel(private val repository: SettingsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LegalConsentUiState())
    val uiState: StateFlow<LegalConsentUiState> = _uiState.asStateFlow()

    fun onConfirmationToggled(index: Int, checked: Boolean) {
        _uiState.update {
            it.copy(checkedConfirmations = if (checked) it.checkedConfirmations + index else it.checkedConfirmations - index)
        }
    }

    fun confirm() {
        if (!_uiState.value.allChecked) return
        viewModelScope.launch {
            val settings = repository.getAppSettings() ?: AppSettings()
            repository.updateAppSettings(
                settings.copy(
                    legalTextsConsentedVersion = LegalTexts.CURRENT_VERSION,
                    legalTextsConsentedAtEpochSeconds = Instant.now().epochSecond,
                ),
            )
            _uiState.update { it.copy(isConfirmed = true) }
        }
    }
}
