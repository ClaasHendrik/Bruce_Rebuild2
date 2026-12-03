package de.hanseat.app.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerHistoryRepository
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.model.CustomerHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerHistoryUiState(
    val customerName: String = "",
    val history: CustomerHistory? = null,
    val isLoading: Boolean = true,
)

/** §2.1: re-read fresh every time the screen is entered, same reasoning as the other dashboard-style aggregations. */
class CustomerHistoryViewModel(
    private val customerHistoryRepository: CustomerHistoryRepository,
    private val customerRepository: CustomerRepository,
    private val customerId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerHistoryUiState())
    val uiState: StateFlow<CustomerHistoryUiState> = _uiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val customer = customerRepository.getById(customerId)
            val history = customerHistoryRepository.forCustomer(customerId)
            _uiState.update { it.copy(customerName = customer?.name.orEmpty(), history = history, isLoading = false) }
        }
    }
}
