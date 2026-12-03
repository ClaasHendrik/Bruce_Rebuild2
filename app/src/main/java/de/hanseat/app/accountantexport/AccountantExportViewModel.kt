package de.hanseat.app.accountantexport

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

data class AccountantExportUiState(
    val fromInput: String = LocalDate.now().withDayOfYear(1).toString(),
    val toInput: String = LocalDate.now().toString(),
    val isWorking: Boolean = false,
    val errorMessage: String? = null,
    val readyToShare: Pair<Uri, String>? = null,
)

/** §2.7: picks a date range, builds the export ZIP, and hands it to the system share sheet. */
class AccountantExportViewModel(private val manager: AccountantExportManager) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountantExportUiState())
    val uiState: StateFlow<AccountantExportUiState> = _uiState.asStateFlow()

    private val fileNameDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun onFromChange(value: String) = _uiState.update { it.copy(fromInput = value) }
    fun onToChange(value: String) = _uiState.update { it.copy(toInput = value) }

    fun export() {
        val state = _uiState.value
        val from = state.fromInput.toLocalDateOrNull()
        val to = state.toInput.toLocalDateOrNull()
        if (from == null || to == null) {
            _uiState.update { it.copy(errorMessage = "Ungültiges Datum (Format JJJJ-MM-TT).") }
            return
        }
        if (from.isAfter(to)) {
            _uiState.update { it.copy(errorMessage = "Der Beginn muss vor dem Ende liegen.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            try {
                val bytes = manager.buildZip(from, to)
                val fileName = "Hanseat-Export_${from.format(fileNameDateFormatter)}_${to.format(fileNameDateFormatter)}.zip"
                val uri = manager.shareZip(bytes, fileName)
                _uiState.update { it.copy(isWorking = false, readyToShare = uri to fileName) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isWorking = false, errorMessage = "Export fehlgeschlagen: ${e.message}") }
            }
        }
    }

    fun shareHandled() = _uiState.update { it.copy(readyToShare = null) }

    private fun String.toLocalDateOrNull(): LocalDate? = try {
        LocalDate.parse(this)
    } catch (e: DateTimeParseException) {
        null
    }
}
