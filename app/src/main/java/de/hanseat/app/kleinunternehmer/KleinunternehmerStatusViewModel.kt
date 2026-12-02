package de.hanseat.app.kleinunternehmer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.KleinunternehmerStatusReport
import de.hanseat.core.data.KleinunternehmerStatusRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KleinunternehmerStatusUiState(
    val report: KleinunternehmerStatusReport? = null,
    val isLoading: Boolean = true,
)

/** §2.16: shows net turnover against §19 UStG's two thresholds. */
class KleinunternehmerStatusViewModel(private val repository: KleinunternehmerStatusRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(KleinunternehmerStatusUiState())
    val uiState: StateFlow<KleinunternehmerStatusUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val report = repository.report()
            _uiState.update { it.copy(report = report, isLoading = false) }
        }
    }
}
