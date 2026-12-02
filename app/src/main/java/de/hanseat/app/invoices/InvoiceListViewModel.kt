package de.hanseat.app.invoices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.data.ListPreferenceRepository
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.ListPreference
import de.hanseat.core.ui.list.SortOption
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val LIST_ID = "invoices"
private const val DEFAULT_SORT_FIELD = "date"

val INVOICE_SORT_OPTIONS = listOf(
    SortOption("date", "Datum"),
    SortOption("number", "Nummer"),
    SortOption("customer", "Kunde"),
    SortOption("status", "Status"),
)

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
    val searchQuery: String = "",
    val sortField: String = DEFAULT_SORT_FIELD,
    val sortAscending: Boolean = false,
)

/** §2.3 / §2.9: all invoices, searchable and sortable, remembering its sort/filter choice across visits. */
class InvoiceListViewModel(
    invoiceRepository: InvoiceRepository,
    customerRepository: CustomerRepository,
    private val listPreferenceRepository: ListPreferenceRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortField = MutableStateFlow(DEFAULT_SORT_FIELD)
    private val sortAscending = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            listPreferenceRepository.get(LIST_ID)?.let { saved ->
                searchQuery.value = saved.filter.orEmpty()
                sortField.value = saved.sortField
                sortAscending.value = saved.sortAscending
            }
        }
    }

    val uiState: StateFlow<InvoiceListUiState> = combine(
        invoiceRepository.observeAll(),
        customerRepository.observeAll(),
        searchQuery,
        sortField,
        sortAscending,
    ) { invoices, customers, query, field, ascending ->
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
        val filtered = if (query.isBlank()) {
            rows
        } else {
            rows.filter { row ->
                row.customerName.contains(query, ignoreCase = true) ||
                    (row.number?.contains(query, ignoreCase = true) == true) ||
                    (row.retroactiveOriginalNumber?.contains(query, ignoreCase = true) == true)
            }
        }
        val comparator = when (field) {
            "number" -> compareBy<InvoiceListRow> { it.number ?: it.retroactiveOriginalNumber.orEmpty() }
            "customer" -> compareBy { it.customerName }
            "status" -> compareBy { it.status.ordinal }
            else -> compareBy { it.invoiceDate }
        }
        val sorted = if (ascending) filtered.sortedWith(comparator) else filtered.sortedWith(comparator.reversed())
        InvoiceListUiState(invoices = sorted, searchQuery = query, sortField = field, sortAscending = ascending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InvoiceListUiState())

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        persist()
    }

    fun onSortFieldChange(field: String) {
        sortField.value = field
        persist()
    }

    fun onToggleSortDirection() {
        sortAscending.value = !sortAscending.value
        persist()
    }

    private fun persist() {
        viewModelScope.launch {
            listPreferenceRepository.save(
                ListPreference(
                    listId = LIST_ID,
                    sortField = sortField.value,
                    sortAscending = sortAscending.value,
                    filter = searchQuery.value.ifBlank { null },
                ),
            )
        }
    }
}
