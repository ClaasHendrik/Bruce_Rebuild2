package de.hanseat.app.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.ProductRepository
import de.hanseat.core.data.UnitRepository
import de.hanseat.core.model.Product
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProductListRow(val id: Long, val name: String, val priceLabel: String)

data class ProductListUiState(val products: List<ProductListRow> = emptyList())

/** §2.2: all catalogue products, with their unit name resolved for display. */
class ProductListViewModel(productRepository: ProductRepository, unitRepository: UnitRepository) : ViewModel() {

    val uiState: StateFlow<ProductListUiState> = combine(
        productRepository.observeAll(), unitRepository.observeAll(),
    ) { products: List<Product>, units ->
        val unitsById = units.associateBy { it.id }
        ProductListUiState(
            products = products.map { product ->
                val unitName = unitsById[product.unitId]?.name.orEmpty()
                ProductListRow(product.id, product.name, "${product.netPrice} € / $unitName")
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProductListUiState())
}
