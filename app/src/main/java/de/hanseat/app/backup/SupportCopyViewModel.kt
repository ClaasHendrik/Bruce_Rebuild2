package de.hanseat.app.backup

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

data class SupportCopyUiState(
    val isWorking: Boolean = false,
    val errorMessage: String? = null,
    val readyToShare: Pair<Uri, String>? = null,
)

/** §2.18: builds and shares the anonymised support copy. */
class SupportCopyViewModel(private val manager: SupportCopyManager) : ViewModel() {

    private val _uiState = MutableStateFlow(SupportCopyUiState())
    val uiState: StateFlow<SupportCopyUiState> = _uiState.asStateFlow()

    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun build() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            try {
                val bytes = manager.buildZip()
                val fileName = "Hanseat-Support-Kopie_${LocalDate.now().format(fileNameFormatter)}.zip"
                val uri = manager.shareZip(bytes, fileName)
                _uiState.update { it.copy(isWorking = false, readyToShare = uri to fileName) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isWorking = false, errorMessage = "Erstellen fehlgeschlagen: ${e.message}") }
            }
        }
    }

    fun shareHandled() = _uiState.update { it.copy(readyToShare = null) }
}
