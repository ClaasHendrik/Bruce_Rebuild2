package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.AttributeCategoryRepository
import de.hanseat.core.model.AttributeOption
import de.hanseat.core.model.DomainException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AttributeOptionsUiState(
    val options: List<AttributeOption> = emptyList(),
    val newOptionLabel: String = "",
    val errorMessage: String? = null,
)

/** §2.2: the selectable values within one SINGLE_CHOICE category. */
class AttributeOptionsViewModel(private val repository: AttributeCategoryRepository, private val categoryId: Long) : ViewModel() {

    private val newOptionLabel = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AttributeOptionsUiState> = combine(
        repository.observeOptions(categoryId), newOptionLabel, errorMessage,
    ) { options, label, error ->
        AttributeOptionsUiState(options = options, newOptionLabel = label, errorMessage = error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AttributeOptionsUiState())

    fun onNewOptionLabelChange(value: String) {
        newOptionLabel.value = value
    }

    fun addOption() {
        val label = newOptionLabel.value.trim()
        if (label.isBlank()) return
        viewModelScope.launch {
            val displayOrder = uiState.value.options.size
            repository.insertOption(AttributeOption(categoryId = categoryId, label = label, displayOrder = displayOrder))
            newOptionLabel.value = ""
            errorMessage.value = null
        }
    }

    fun delete(option: AttributeOption) {
        viewModelScope.launch {
            try {
                repository.deleteOption(option)
                errorMessage.value = null
            } catch (e: DomainException) {
                errorMessage.value = e.message
            }
        }
    }
}
