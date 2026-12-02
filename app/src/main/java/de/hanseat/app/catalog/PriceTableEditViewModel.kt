package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.AttributeCategoryRepository
import de.hanseat.core.data.PriceTableRepository
import de.hanseat.core.data.UnitRepository
import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.DomainException
import de.hanseat.core.model.PriceTable
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.UnitOfMeasurement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PriceTableEditUiState(
    val priceTableId: Long = 0,
    val name: String = "",
    val unitId: Long? = null,
    val availableUnits: List<UnitOfMeasurement> = emptyList(),
    val taxRate: TaxRate = TaxRate.STANDARD_19,
    val availableCategories: List<AttributeCategory> = emptyList(),
    val selectedCategoryIds: List<Long> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val selectedUnitName: String
        get() = availableUnits.find { it.id == unitId }?.name.orEmpty()
}

/** §2.2 (v3): groups 1-3 attribute-category axes under a shared unit/tax rate. */
class PriceTableEditViewModel(
    private val priceTableRepository: PriceTableRepository,
    private val unitRepository: UnitRepository,
    private val categoryRepository: AttributeCategoryRepository,
    priceTableId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PriceTableEditUiState(priceTableId = priceTableId))
    val uiState: StateFlow<PriceTableEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            unitRepository.observeAll().collect { units -> _uiState.update { it.copy(availableUnits = units) } }
        }
        viewModelScope.launch {
            categoryRepository.observeAll().collect { categories -> _uiState.update { it.copy(availableCategories = categories) } }
        }
        if (priceTableId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                val priceTable = priceTableRepository.getById(priceTableId)
                _uiState.update { state ->
                    if (priceTable == null) {
                        state.copy(isLoading = false)
                    } else {
                        state.copy(
                            name = priceTable.name,
                            unitId = priceTable.unitId,
                            taxRate = priceTable.taxRate,
                            selectedCategoryIds = priceTable.attributeCategoryIds,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onUnitSelected(unitId: Long) = _uiState.update { it.copy(unitId = unitId) }
    fun onTaxRateChange(value: TaxRate) = _uiState.update { it.copy(taxRate = value) }

    fun onCategoryToggled(categoryId: Long) = _uiState.update { state ->
        val selected = state.selectedCategoryIds
        val updated = if (categoryId in selected) {
            selected - categoryId
        } else if (selected.size < 3) {
            selected + categoryId
        } else {
            selected
        }
        state.copy(selectedCategoryIds = updated)
    }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            val unitId = state.unitId
            if (unitId == null) {
                _uiState.update { it.copy(errorMessage = "Bitte eine Einheit auswählen.") }
                return@launch
            }
            val priceTable = PriceTable(
                id = state.priceTableId, name = state.name, unitId = unitId, taxRate = state.taxRate,
                attributeCategoryIds = state.selectedCategoryIds,
            )
            try {
                if (state.priceTableId == 0L) {
                    val id = priceTableRepository.insert(priceTable)
                    _uiState.update { it.copy(priceTableId = id, isSaved = true, errorMessage = null) }
                } else {
                    priceTableRepository.update(priceTable)
                    _uiState.update { it.copy(isSaved = true, errorMessage = null) }
                }
            } catch (e: DomainException) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            val priceTable = priceTableRepository.getById(_uiState.value.priceTableId) ?: return@launch
            priceTableRepository.delete(priceTable)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }
}
