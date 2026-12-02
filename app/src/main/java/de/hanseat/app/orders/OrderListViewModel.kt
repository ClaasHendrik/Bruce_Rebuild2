package de.hanseat.app.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.OrderRepository
import de.hanseat.core.model.OrderDisplayStatus
import de.hanseat.core.model.deriveOrderDisplayStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OrderListRow(
    val id: Long,
    val status: OrderDisplayStatus,
    val orderDate: LocalDate,
    val customerName: String,
)

data class OrderListUiState(
    val orders: List<OrderListRow> = emptyList(),
)

/** §2.11 / §2.9: all orders, newest first, with the customer name resolved and status derived. */
class OrderListViewModel(
    orderRepository: OrderRepository,
    customerRepository: CustomerRepository,
) : ViewModel() {

    val uiState: StateFlow<OrderListUiState> = combine(
        orderRepository.observeAll(),
        customerRepository.observeAll(),
    ) { orders, customers ->
        val customersById = customers.associateBy { it.id }
        val rows = orders.map { order ->
            OrderListRow(
                id = order.id,
                status = deriveOrderDisplayStatus(order),
                orderDate = order.orderDate,
                customerName = customersById[order.customerId]?.name ?: "Unbekannt",
            )
        }
        OrderListUiState(orders = rows)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OrderListUiState())
}
