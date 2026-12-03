package de.hanseat.app.received

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.core.data.ReceivedInvoiceRepository
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.PdfEmbeddedXmlExtractor
import de.hanseat.core.model.ReceivedInvoice
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReceivedInvoiceListUiState(
    val invoices: List<ReceivedInvoice> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * §2.14: imports a received e-invoice from a content Uri (picked manually, or handed in by
 * MainActivity from an incoming "open with"/share Intent) — writes a copy of the bytes into this
 * app's private storage (the original file is the source of truth, per [ReceivedInvoice]'s own
 * doc comment) and persists the parsed list row.
 */
class ReceivedInvoiceListViewModel(
    private val repository: ReceivedInvoiceRepository,
    private val exportLogWriter: ExportLogWriter,
) : ViewModel() {

    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ReceivedInvoiceListUiState> = combine(repository.observeAll(), errorMessage) { invoices, error ->
        ReceivedInvoiceListUiState(invoices = invoices, errorMessage = error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReceivedInvoiceListUiState())

    fun importFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Datei konnte nicht geöffnet werden")
                val extension = if (PdfEmbeddedXmlExtractor.isPdf(bytes)) "pdf" else "xml"
                val fileName = "e_invoice_${System.currentTimeMillis()}.$extension"
                val dir = File(context.filesDir, "e_invoices").apply { mkdirs() }
                File(dir, fileName).writeBytes(bytes)
                repository.import(bytes, fileName)
                exportLogWriter.append(action = "received_invoice_added", detail = fileName, fileBytes = bytes)
                errorMessage.value = null
            } catch (e: DomainException) {
                errorMessage.value = e.message
            } catch (e: Exception) {
                errorMessage.value = "Datei konnte nicht gelesen werden: ${e.message}"
            }
        }
    }

    fun setPaid(receivedInvoice: ReceivedInvoice, isPaid: Boolean) {
        viewModelScope.launch { repository.setPaid(receivedInvoice, isPaid) }
    }

    fun delete(receivedInvoice: ReceivedInvoice) {
        viewModelScope.launch {
            repository.delete(receivedInvoice)
            exportLogWriter.append(
                action = "received_invoice_deleted",
                detail = "${receivedInvoice.sellerName} · ${receivedInvoice.number}",
            )
        }
    }
}
