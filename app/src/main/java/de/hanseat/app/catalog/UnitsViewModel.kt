package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.UnitRepository
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.UnitOfMeasurement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UnitsUiState(
    val units: List<UnitOfMeasurement> = emptyList(),
    val newUnitName: String = "",
    val errorMessage: String? = null,
)

/** §2.2: units of measurement — a flat, user-managed list. */
class UnitsViewModel(private val repository: UnitRepository) : ViewModel() {

    private val newUnitName = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<UnitsUiState> = combine(repository.observeAll(), newUnitName, errorMessage) { units, name, error ->
        UnitsUiState(units = units, newUnitName = name, errorMessage = error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UnitsUiState())

    fun onNewUnitNameChange(value: String) {
        newUnitName.value = value
    }

    fun addUnit() {
        val name = newUnitName.value.trim()
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.insert(UnitOfMeasurement(name = name))
            newUnitName.value = ""
            errorMessage.value = null
        }
    }

    fun delete(unit: UnitOfMeasurement) {
        viewModelScope.launch {
            try {
                repository.delete(unit)
                errorMessage.value = null
            } catch (e: DomainException) {
                errorMessage.value = e.message
            }
        }
    }
}
