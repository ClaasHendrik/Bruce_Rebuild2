package de.hanseat.app.practicedata

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.core.data.PracticeDataRepository
import de.hanseat.core.model.DomainException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeDataUiState(
    val isLocked: Boolean = false,
    val practiceCustomerCount: Int = 0,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val deletedCount: Int? = null,
)

/** §2.3.7: shows whether bulk-deleting practice data is still available, and performs it once. */
class PracticeDataViewModel(
    private val repository: PracticeDataRepository,
    private val exportLogWriter: ExportLogWriter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeDataUiState())
    val uiState: StateFlow<PracticeDataUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    private fun refresh() {
        viewModelScope.launch {
            val locked = repository.isDeletionLocked()
            val count = repository.countPracticeCustomers()
            _uiState.update { it.copy(isLocked = locked, practiceCustomerCount = count, isLoading = false) }
        }
    }

    fun wipeAllPracticeData() {
        viewModelScope.launch {
            try {
                val removed = repository.wipeAllPracticeData()
                exportLogWriter.append(action = "practice_data_deleted", detail = "$removed Kunden")
                _uiState.update { it.copy(deletedCount = removed, errorMessage = null) }
                refresh()
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }
}
