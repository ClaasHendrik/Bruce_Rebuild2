package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.AttributeCategoryRepository
import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.DomainException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AttributeCategoriesUiState(
    val categories: List<AttributeCategory> = emptyList(),
    val newCategoryName: String = "",
    val newCategoryValueType: AttributeValueType = AttributeValueType.SINGLE_CHOICE,
    val errorMessage: String? = null,
)

/** §2.2: a category's own value type never changes once lines/products reference it, so it's fixed at creation. */
class AttributeCategoriesViewModel(private val repository: AttributeCategoryRepository) : ViewModel() {

    private val newCategoryName = MutableStateFlow("")
    private val newCategoryValueType = MutableStateFlow(AttributeValueType.SINGLE_CHOICE)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AttributeCategoriesUiState> = combine(
        repository.observeAll(), newCategoryName, newCategoryValueType, errorMessage,
    ) { categories, name, valueType, error ->
        AttributeCategoriesUiState(categories = categories, newCategoryName = name, newCategoryValueType = valueType, errorMessage = error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AttributeCategoriesUiState())

    fun onNewCategoryNameChange(value: String) {
        newCategoryName.value = value
    }

    fun onNewCategoryValueTypeChange(value: AttributeValueType) {
        newCategoryValueType.value = value
    }

    fun addCategory() {
        val name = newCategoryName.value.trim()
        if (name.isBlank()) return
        viewModelScope.launch {
            val displayOrder = uiState.value.categories.size
            repository.insertCategory(AttributeCategory(name = name, valueType = newCategoryValueType.value, displayOrder = displayOrder))
            newCategoryName.value = ""
            errorMessage.value = null
        }
    }

    fun delete(category: AttributeCategory) {
        viewModelScope.launch {
            try {
                repository.deleteCategory(category)
                errorMessage.value = null
            } catch (e: DomainException) {
                errorMessage.value = e.message
            }
        }
    }
}
