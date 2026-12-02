package de.hanseat.app.exportlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.model.ExportLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExportLogUiState(
    val entries: List<ExportLog.Entry> = emptyList(),
    val verification: ExportLog.VerificationResult? = null,
    val isLoading: Boolean = true,
)

/** §2.15: the hidden "Export-Protokoll (für Notfälle)" viewer — read-only, verify-on-open. */
class ExportLogViewModel(private val writer: ExportLogWriter) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportLogUiState())
    val uiState: StateFlow<ExportLogUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val lines = writer.readLines()
            val entries = lines.mapNotNull { ExportLog.parse(it) }
            val verification = writer.verify()
            _uiState.update { it.copy(entries = entries, verification = verification, isLoading = false) }
        }
    }

    fun shareAsTextFile() = writer.shareAsTextFile()
}
