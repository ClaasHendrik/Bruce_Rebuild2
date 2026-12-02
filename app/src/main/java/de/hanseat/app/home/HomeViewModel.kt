package de.hanseat.app.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.HomeReport
import de.hanseat.core.data.HomeRepository
import de.hanseat.core.data.KleinunternehmerStatusReport
import de.hanseat.core.data.KleinunternehmerStatusRepository
import de.hanseat.core.data.PracticeDataRepository
import de.hanseat.core.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val report: HomeReport? = null,
    val kleinunternehmerReport: KleinunternehmerStatusReport? = null,
    val showKleinunternehmerCard: Boolean = false,
    val isLoading: Boolean = true,
)

/** §2.8: the Home dashboard, re-read fresh every time the screen is entered. */
class HomeViewModel(
    private val homeRepository: HomeRepository,
    private val kleinunternehmerStatusRepository: KleinunternehmerStatusRepository,
    private val practiceDataRepository: PracticeDataRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val report = homeRepository.report()
            val showCard = settingsRepository.getBusinessProfile()?.isKleinunternehmer == true
            val kleinunternehmerReport = if (showCard) kleinunternehmerStatusRepository.report() else null
            _uiState.update {
                it.copy(
                    report = report,
                    kleinunternehmerReport = kleinunternehmerReport,
                    showKleinunternehmerCard = showCard,
                    isLoading = false,
                )
            }
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            practiceDataRepository.loadSampleData()
            refresh()
        }
    }
}
