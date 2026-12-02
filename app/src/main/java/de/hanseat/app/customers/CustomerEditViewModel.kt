package de.hanseat.app.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.common.Validation
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.DomainException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerEditUiState(
    val customerId: Long = 0,
    val name: String = "",
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "DE",
    val email: String = "",
    val phone: String = "",
    val vatId: String = "",
    val customerNumber: String = "",
    val notes: String = "",
    val taxStatus: CustomerTaxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE_INDIVIDUAL,
    val isLoading: Boolean = true,
    val invoiceCount: Int = 0,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
)

/** §2.1: create/edit a customer, plus delete (refused while invoices exist) and T10 anonymise. */
class CustomerEditViewModel(private val repository: CustomerRepository, customerId: Long) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerEditUiState(customerId = customerId))
    val uiState: StateFlow<CustomerEditUiState> = _uiState.asStateFlow()

    init {
        if (customerId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                val customer = repository.getById(customerId)
                val invoiceCount = repository.countInvoices(customerId)
                _uiState.update { state ->
                    if (customer == null) {
                        state.copy(isLoading = false)
                    } else {
                        state.copy(
                            name = customer.name,
                            street = customer.street,
                            houseNumber = customer.houseNumber,
                            postalCode = customer.postalCode,
                            city = customer.city,
                            country = customer.country,
                            email = customer.email.orEmpty(),
                            phone = customer.phone.orEmpty(),
                            vatId = customer.vatId.orEmpty(),
                            customerNumber = customer.customerNumber.orEmpty(),
                            notes = customer.notes,
                            taxStatus = customer.taxStatus,
                            invoiceCount = invoiceCount,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onStreetChange(value: String) = _uiState.update { it.copy(street = value) }
    fun onHouseNumberChange(value: String) = _uiState.update { it.copy(houseNumber = value) }
    fun onPostalCodeChange(value: String) = _uiState.update { it.copy(postalCode = value) }
    fun onCityChange(value: String) = _uiState.update { it.copy(city = value) }
    fun onCountryChange(value: String) = _uiState.update { it.copy(country = value) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value) }
    fun onPhoneChange(value: String) = _uiState.update { it.copy(phone = value) }
    fun onVatIdChange(value: String) = _uiState.update { it.copy(vatId = value) }
    fun onCustomerNumberChange(value: String) = _uiState.update { it.copy(customerNumber = value) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }
    fun onTaxStatusChange(value: CustomerTaxStatus) = _uiState.update { it.copy(taxStatus = value) }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            val customer = Customer(
                id = state.customerId,
                name = state.name,
                street = state.street,
                houseNumber = state.houseNumber,
                postalCode = state.postalCode,
                city = state.city,
                country = state.country,
                email = state.email.trim().ifBlank { null },
                phone = state.phone.trim().ifBlank { null }?.let(Validation::normalizeGermanPhoneToInternational),
                vatId = state.vatId.trim().ifBlank { null },
                taxStatus = state.taxStatus,
                notes = state.notes,
                customerNumber = state.customerNumber.trim().ifBlank { null },
            )
            try {
                if (state.customerId == 0L) {
                    val newId = repository.insert(customer)
                    _uiState.update { it.copy(customerId = newId, isSaved = true, errorMessage = null) }
                } else {
                    repository.update(customer)
                    _uiState.update { it.copy(isSaved = true, errorMessage = null) }
                }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            val customer = repository.getById(_uiState.value.customerId) ?: return@launch
            try {
                repository.delete(customer)
                _uiState.update { it.copy(isDeleted = true, errorMessage = null) }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun anonymize() {
        viewModelScope.launch {
            val customer = repository.getById(_uiState.value.customerId) ?: return@launch
            repository.anonymize(customer)
            _uiState.update { it.copy(email = "", phone = "", notes = "") }
        }
    }
}
