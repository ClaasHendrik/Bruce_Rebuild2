package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.AttributeCategoryRepository
import de.hanseat.core.data.ProductRepository
import de.hanseat.core.data.UnitRepository
import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.AttributeOption
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.Product
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.UnitOfMeasurement
import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun String.toBigDecimalOrZero(): BigDecimal = trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO

data class ProductEditUiState(
    val productId: Long = 0,
    val name: String = "",
    val unitId: Long? = null,
    val availableUnits: List<UnitOfMeasurement> = emptyList(),
    val netPriceInput: String = "0.00",
    val taxRate: TaxRate = TaxRate.STANDARD_19,
    val availableCategories: List<AttributeCategory> = emptyList(),
    val optionsByCategory: Map<Long, List<AttributeOption>> = emptyMap(),
    /** categoryId -> selected optionId (SINGLE_CHOICE), free text, or free-number text, keyed by category. */
    val selectedOptionIds: Map<Long, Long> = emptyMap(),
    val freeTextValues: Map<Long, String> = emptyMap(),
    val freeNumberValues: Map<Long, String> = emptyMap(),
    val isLoading: Boolean = true,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val selectedUnitName: String
        get() = availableUnits.find { it.id == unitId }?.name.orEmpty()
}

/** §2.2: create/edit a product, including its 0-3 attribute values. */
class ProductEditViewModel(
    private val productRepository: ProductRepository,
    private val unitRepository: UnitRepository,
    private val categoryRepository: AttributeCategoryRepository,
    productId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProductEditUiState(productId = productId))
    val uiState: StateFlow<ProductEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            unitRepository.observeAll().collect { units -> _uiState.update { it.copy(availableUnits = units) } }
        }
        viewModelScope.launch {
            categoryRepository.observeAll().collect { categories ->
                _uiState.update { it.copy(availableCategories = categories) }
                categories.filter { it.valueType == AttributeValueType.SINGLE_CHOICE }.forEach { category ->
                    val options = categoryRepository.getOptions(category.id)
                    _uiState.update { it.copy(optionsByCategory = it.optionsByCategory + (category.id to options)) }
                }
            }
        }
        if (productId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                val product = productRepository.getById(productId)
                _uiState.update { state ->
                    if (product == null) {
                        state.copy(isLoading = false)
                    } else {
                        val selectedOptionIds = product.attributeValues.mapNotNull { (categoryId, value) ->
                            if (value is AttributeValue.OptionRef) categoryId to value.optionId else null
                        }.toMap()
                        val freeTextValues = product.attributeValues.mapNotNull { (categoryId, value) ->
                            if (value is AttributeValue.FreeText) categoryId to value.text else null
                        }.toMap()
                        val freeNumberValues = product.attributeValues.mapNotNull { (categoryId, value) ->
                            if (value is AttributeValue.FreeNumber) categoryId to value.value.toPlainString() else null
                        }.toMap()
                        state.copy(
                            name = product.name,
                            unitId = product.unitId,
                            netPriceInput = product.netPrice.toPlainString(),
                            taxRate = product.taxRate,
                            selectedOptionIds = selectedOptionIds,
                            freeTextValues = freeTextValues,
                            freeNumberValues = freeNumberValues,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onUnitSelected(unitId: Long) = _uiState.update { it.copy(unitId = unitId) }
    fun onNetPriceInputChange(value: String) = _uiState.update { it.copy(netPriceInput = value) }
    fun onTaxRateChange(value: TaxRate) = _uiState.update { it.copy(taxRate = value) }

    fun onOptionSelected(categoryId: Long, optionId: Long) = _uiState.update { it.copy(selectedOptionIds = it.selectedOptionIds + (categoryId to optionId)) }
    fun onFreeTextChange(categoryId: Long, value: String) = _uiState.update { it.copy(freeTextValues = it.freeTextValues + (categoryId to value)) }
    fun onFreeNumberChange(categoryId: Long, value: String) = _uiState.update { it.copy(freeNumberValues = it.freeNumberValues + (categoryId to value)) }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            val unitId = state.unitId ?: return@launch

            val attributeValues = buildMap {
                state.availableCategories.forEach { category ->
                    when (category.valueType) {
                        AttributeValueType.SINGLE_CHOICE -> state.selectedOptionIds[category.id]?.let { put(category.id, AttributeValue.OptionRef(it)) }
                        AttributeValueType.FREE_TEXT -> state.freeTextValues[category.id]?.takeIf { it.isNotBlank() }?.let { put(category.id, AttributeValue.FreeText(it)) }
                        AttributeValueType.FREE_NUMBER -> state.freeNumberValues[category.id]?.toGermanBigDecimalOrNull()?.let { put(category.id, AttributeValue.FreeNumber(it)) }
                    }
                }
            }

            val product = Product(
                id = state.productId,
                name = state.name,
                unitId = unitId,
                netPrice = state.netPriceInput.toBigDecimalOrZero(),
                taxRate = state.taxRate,
                attributeValues = attributeValues,
            )
            if (state.productId == 0L) {
                val id = productRepository.insert(product)
                _uiState.update { it.copy(productId = id, isSaved = true) }
            } else {
                productRepository.update(product)
                _uiState.update { it.copy(isSaved = true) }
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            val product = productRepository.getById(_uiState.value.productId) ?: return@launch
            productRepository.delete(product)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }
}

private fun String.toGermanBigDecimalOrNull(): BigDecimal? = trim().replace(',', '.').toBigDecimalOrNull()
