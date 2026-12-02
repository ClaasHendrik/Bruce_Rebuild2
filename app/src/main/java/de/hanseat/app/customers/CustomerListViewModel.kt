package de.hanseat.app.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.ListPreferenceRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.ListPreference
import de.hanseat.core.ui.list.SortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val LIST_ID = "customers"
private const val DEFAULT_SORT_FIELD = "name"

val CUSTOMER_SORT_OPTIONS = listOf(
    SortOption("name", "Name"),
    SortOption("city", "Ort"),
    SortOption("customerNumber", "Kundennr."),
)

data class CustomerListUiState(
    val customers: List<Customer> = emptyList(),
    val searchQuery: String = "",
    val sortField: String = DEFAULT_SORT_FIELD,
    val sortAscending: Boolean = true,
)

/** §2.1 / §2.9: searchable/sortable customer list, remembering its sort/filter choice across visits. */
class CustomerListViewModel(
    private val repository: CustomerRepository,
    private val listPreferenceRepository: ListPreferenceRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val sortField = MutableStateFlow(DEFAULT_SORT_FIELD)
    private val sortAscending = MutableStateFlow(true)

    init {
        viewModelScope.launch {
            listPreferenceRepository.get(LIST_ID)?.let { saved ->
                searchQuery.value = saved.filter.orEmpty()
                sortField.value = saved.sortField
                sortAscending.value = saved.sortAscending
            }
        }
    }

    val uiState: StateFlow<CustomerListUiState> = combine(
        repository.observeAll(), searchQuery, sortField, sortAscending,
    ) { customers, query, field, ascending ->
        val filtered = if (query.isBlank()) {
            customers
        } else {
            customers.filter { customer ->
                customer.name.contains(query, ignoreCase = true) ||
                    customer.city.contains(query, ignoreCase = true) ||
                    (customer.customerNumber?.contains(query, ignoreCase = true) == true)
            }
        }
        val comparator = when (field) {
            "city" -> compareBy<Customer> { it.city }
            "customerNumber" -> compareBy { it.customerNumber.orEmpty() }
            else -> compareBy { it.name }
        }
        val sorted = if (ascending) filtered.sortedWith(comparator) else filtered.sortedWith(comparator.reversed())
        CustomerListUiState(customers = sorted, searchQuery = query, sortField = field, sortAscending = ascending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CustomerListUiState())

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
