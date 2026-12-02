package de.hanseat.app.invoices

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.DomainException
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun String.toBigDecimalOrZero(): BigDecimal = trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO

data class RetroactiveInvoiceEditUiState(
    val customerId: Long? = null,
    val availableCustomers: List<Customer> = emptyList(),
    val invoiceDateInput: String = LocalDate.now().toString(),
    val originalNumber: String = "",
    val grossTotalInput: String = "0.00",
    val attachmentFileName: String? = null,
    val markAsPaid: Boolean = false,
    val internalNotes: String = "",
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
) {
    val selectedCustomerName: String
        get() = availableCustomers.find { it.id == customerId }?.name.orEmpty()
}

/** §2.3.6: a one-shot form that records a pre-app invoice directly as a finalized historical entry. */
class RetroactiveInvoiceEditViewModel(
    private val invoiceRepository: InvoiceRepository,
    private val customerRepository: CustomerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RetroactiveInvoiceEditUiState())
    val uiState: StateFlow<RetroactiveInvoiceEditUiState> = _uiState.asStateFlow()

    private var attachmentBytes: ByteArray? = null

    init {
        viewModelScope.launch {
            customerRepository.observeAll().collect { customers -> _uiState.update { it.copy(availableCustomers = customers) } }
        }
    }

    fun onCustomerSelected(id: Long) = _uiState.update { it.copy(customerId = id) }
    fun onInvoiceDateInputChange(value: String) = _uiState.update { it.copy(invoiceDateInput = value) }
    fun onOriginalNumberChange(value: String) = _uiState.update { it.copy(originalNumber = value) }
    fun onGrossTotalInputChange(value: String) = _uiState.update { it.copy(grossTotalInput = value) }
    fun onMarkAsPaidChange(value: Boolean) = _uiState.update { it.copy(markAsPaid = value) }
    fun onInternalNotesChange(value: String) = _uiState.update { it.copy(internalNotes = value) }

    fun onAttachmentPicked(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                attachmentBytes = bytes
                _uiState.update { it.copy(attachmentFileName = displayName) }
            }
        }
    }

    fun save(context: Context) {
        viewModelScope.launch {
            val state = _uiState.value
            val invoiceDate = state.invoiceDateInput.toLocalDateOrNull()
            if (invoiceDate == null) {
                _uiState.update { it.copy(errorMessage = "Ungültiges Datum (Format JJJJ-MM-TT).") }
                return@launch
            }

            var attachmentPath: String? = null
            attachmentBytes?.let { bytes ->
                val dir = File(context.filesDir, "retroactive_attachments").apply { mkdirs() }
                val fileName = "retro_${System.currentTimeMillis()}_${state.attachmentFileName.orEmpty()}"
                File(dir, fileName).writeBytes(bytes)
                attachmentPath = fileName
            }

            try {
                invoiceRepository.createRetroactive(
                    customerId = state.customerId,
                    invoiceDate = invoiceDate,
                    originalNumber = state.originalNumber,
                    grossTotal = state.grossTotalInput.toBigDecimalOrZero(),
                    attachmentPath = attachmentPath,
                    internalNotes = state.internalNotes,
                    markAsPaid = state.markAsPaid,
                )
                _uiState.update { it.copy(isSaved = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }
}

private fun String.toLocalDateOrNull(): LocalDate? = try {
    LocalDate.parse(trim())
} catch (e: Exception) {
    null
}
