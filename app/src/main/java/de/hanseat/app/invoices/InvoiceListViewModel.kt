package de.hanseat.app.invoices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.model.InvoiceStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InvoiceListRow(
    val id: Long,
    val number: String?,
    val status: InvoiceStatus,
    val invoiceDate: LocalDate,
    val customerName: String,
    val isRetroactiveImport: Boolean,
    val retroactiveOriginalNumber: String?,
)

data class InvoiceListUiState(
    val invoices: List<InvoiceListRow> = emptyList(),
)

/** §2.3 / §2.9: all invoices, newest first, with the customer name resolved for drafts too. */
class InvoiceListViewModel(
    invoiceRepository: InvoiceRepository,
    customerRepository: CustomerRepository,
) : ViewModel() {

    val uiState: StateFlow<InvoiceListUiState> = combine(
        invoiceRepository.observeAll(),
        customerRepository.observeAll(),
    ) { invoices, customers ->
        val customersById = customers.associateBy { it.id }
        val rows = invoices.map { invoice ->
            InvoiceListRow(
                id = invoice.id,
                number = invoice.number,
                status = invoice.status,
                invoiceDate = invoice.invoiceDate,
                customerName = invoice.frozenCustomer?.name
                    ?: invoice.customerId?.let { customersById[it]?.name }
                    ?: "Kein Kunde",
                isRetroactiveImport = invoice.isRetroactiveImport,
                retroactiveOriginalNumber = invoice.retroactiveOriginalNumber,
            )
        }
        InvoiceListUiState(invoices = rows)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InvoiceListUiState())
}
