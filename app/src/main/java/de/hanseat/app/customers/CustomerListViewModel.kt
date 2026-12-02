package de.hanseat.app.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.model.Customer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** §2.1 / §2.9: searchable/browsable customer list, sorted alphabetically by name by default. */
class CustomerListViewModel(private val repository: CustomerRepository) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<CustomerListUiState> = combine(repository.observeAll(), searchQuery) { customers, query ->
        val filtered = if (query.isBlank()) {
            customers
        } else {
            customers.filter { customer ->
                customer.name.contains(query, ignoreCase = true) ||
                    customer.city.contains(query, ignoreCase = true) ||
                    (customer.customerNumber?.contains(query, ignoreCase = true) == true)
            }
        }
        CustomerListUiState(customers = filtered, searchQuery = query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CustomerListUiState())

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }
}

data class CustomerListUiState(
    val customers: List<Customer> = emptyList(),
    val searchQuery: String = "",
)
