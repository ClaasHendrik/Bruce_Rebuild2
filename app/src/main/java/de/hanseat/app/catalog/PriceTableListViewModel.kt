package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.PriceTableRepository
import de.hanseat.core.model.PriceTable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class PriceTableListUiState(val priceTables: List<PriceTable> = emptyList())

class PriceTableListViewModel(repository: PriceTableRepository) : ViewModel() {
    val uiState: StateFlow<PriceTableListUiState> = repository.observeAll()
        .map { PriceTableListUiState(priceTables = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PriceTableListUiState())
}
