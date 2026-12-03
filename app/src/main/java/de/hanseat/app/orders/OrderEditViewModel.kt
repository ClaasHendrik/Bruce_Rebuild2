package de.hanseat.app.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.app.pdf.InvoicePdfRenderer
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.DeliveryNoteRepository
import de.hanseat.core.data.OrderRepository
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.Customer
import de.hanseat.core.model.DeliveryNotePdfLayout
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderDisplayStatus
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.deriveOrderDisplayStatus
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun String.toBigDecimalOrZero(): BigDecimal = trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO

data class OrderLineItemInput(
    val id: Long = 0,
    val description: String = "",
    val quantity: String = "1",
    val unitLabel: String = "Stück",
    val netUnitPrice: String = "0.00",
    val taxRate: TaxRate = TaxRate.STANDARD_19,
)

private fun OrderLineItemInput.toDomainOrNull(index: Int): OrderLineItem? {
    if (description.isBlank()) return null
    return OrderLineItem(
        id = id,
        orderId = 0,
        displayOrder = index,
        description = description,
        quantity = quantity.toBigDecimalOrZero(),
        unitLabel = unitLabel.ifBlank { "Stück" },
        netUnitPrice = netUnitPrice.toBigDecimalOrZero(),
        taxRate = taxRate,
    )
}

private fun OrderLineItem.toInput() = OrderLineItemInput(
    id = id,
    description = description,
    quantity = quantity.toPlainString(),
    unitLabel = unitLabel,
    netUnitPrice = netUnitPrice.toPlainString(),
    taxRate = taxRate,
)

data class OrderEditUiState(
    val orderId: Long = 0,
    val customerId: Long? = null,
    val availableCustomers: List<Customer> = emptyList(),
    val orderDate: LocalDate = LocalDate.now(),
    val notes: String = "",
    val lineItems: List<OrderLineItemInput> = listOf(OrderLineItemInput()),
    val confirmedAt: LocalDate? = null,
    val onTheWayAt: LocalDate? = null,
    val deliveredAt: LocalDate? = null,
    val cancelledAt: LocalDate? = null,
    val invoiceId: Long? = null,
    val hasChangedSinceInvoiceCreation: Boolean = false,
    val deliveryNoteId: Long? = null,
    val navigateToInvoiceId: Long? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val exportedDeliveryNotePdfForSharing: ByteArray? = null,
    val exportedDeliveryNotePdfForPrinting: ByteArray? = null,
) {
    val displayStatus: OrderDisplayStatus
        get() = deriveOrderDisplayStatus(
            Order(customerId = customerId ?: 0, confirmedAt = confirmedAt, onTheWayAt = onTheWayAt, deliveredAt = deliveredAt, cancelledAt = cancelledAt),
        )

    val selectedCustomerName: String
        get() = availableCustomers.find { it.id == customerId }?.name.orEmpty()
}

/** §2.11: edit an order's header/lines at any stage, drive the three stage dates, and create its delivery note. */
class OrderEditViewModel(
    private val orderRepository: OrderRepository,
    private val customerRepository: CustomerRepository,
    private val deliveryNoteRepository: DeliveryNoteRepository,
    private val settingsRepository: SettingsRepository,
    orderId: Long,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderEditUiState(orderId = orderId))
    val uiState: StateFlow<OrderEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            customerRepository.observeAll().collect { customers ->
                _uiState.update { it.copy(availableCustomers = customers) }
            }
        }
        if (orderId == 0L) {
            _uiState.update { it.copy(isLoading = false) }
        } else {
            viewModelScope.launch {
                deliveryNoteRepository.observeForOrder(orderId).collect { notes ->
                    _uiState.update { it.copy(deliveryNoteId = notes.firstOrNull()?.id) }
                }
            }
            reload(orderId)
        }
    }

    private fun reload(orderId: Long) {
        viewModelScope.launch {
            val loaded = orderRepository.getWithLineItems(orderId)
            val changed = orderRepository.changedLineItemsSinceInvoiceCreation(orderId)
            _uiState.update { state ->
                if (loaded == null) {
                    state.copy(isLoading = false)
                } else {
                    state.copy(
                        customerId = loaded.order.customerId,
                        orderDate = loaded.order.orderDate,
                        notes = loaded.order.notes,
                        lineItems = loaded.lineItems.sortedBy { it.displayOrder }.map { it.toInput() }
                            .ifEmpty { listOf(OrderLineItemInput()) },
                        confirmedAt = loaded.order.confirmedAt,
                        onTheWayAt = loaded.order.onTheWayAt,
                        deliveredAt = loaded.order.deliveredAt,
                        cancelledAt = loaded.order.cancelledAt,
                        invoiceId = loaded.order.invoiceId,
                        hasChangedSinceInvoiceCreation = changed,
                        isLoading = false,
                    )
                }
            }
        }
    }

    fun onCustomerSelected(id: Long) = _uiState.update { it.copy(customerId = id) }
    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

    fun addLineItem() = _uiState.update { it.copy(lineItems = it.lineItems + OrderLineItemInput()) }

    fun removeLineItem(index: Int) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList().apply { removeAt(index) }
        state.copy(lineItems = updated.ifEmpty { listOf(OrderLineItemInput()) })
    }

    fun updateLineItem(index: Int, transform: (OrderLineItemInput) -> OrderLineItemInput) = _uiState.update { state ->
        val updated = state.lineItems.toMutableList()
        updated[index] = transform(updated[index])
        state.copy(lineItems = updated)
    }

    fun save() {
        viewModelScope.launch {
            val state = _uiState.value
            val customerId = state.customerId
            if (customerId == null) {
                _uiState.update { it.copy(errorMessage = "Bitte zuerst einen Kunden auswählen.") }
                return@launch
            }
            val order = Order(id = state.orderId, customerId = customerId, orderDate = state.orderDate, notes = state.notes)
            val lines = state.lineItems.mapIndexedNotNull { index, input -> input.toDomainOrNull(index) }
            val id = orderRepository.save(order, lines)
            _uiState.update { it.copy(orderId = id, isSaved = true, errorMessage = null) }
            reload(id)
        }
    }

    fun confirm() {
        viewModelScope.launch {
            orderRepository.confirm(_uiState.value.orderId)
            reload(_uiState.value.orderId)
        }
    }

    fun markOnTheWay() {
        viewModelScope.launch {
            orderRepository.markOnTheWay(_uiState.value.orderId)
            reload(_uiState.value.orderId)
        }
    }

    fun markDelivered() {
        viewModelScope.launch {
            orderRepository.markDelivered(_uiState.value.orderId)
            reload(_uiState.value.orderId)
        }
    }

    fun cancel() {
        viewModelScope.launch {
            orderRepository.cancel(_uiState.value.orderId)
            reload(_uiState.value.orderId)
        }
    }

    fun createDeliveryNote() {
        viewModelScope.launch {
            val noteId = deliveryNoteRepository.create(_uiState.value.orderId)
            _uiState.update { it.copy(deliveryNoteId = noteId) }
        }
    }

    fun openInvoice() {
        _uiState.update { it.copy(navigateToInvoiceId = it.invoiceId) }
    }

    /** T11: re-fetches the authoritative stored delivery note, same reasoning as the invoice/offer exports. */
    private suspend fun generateDeliveryNotePdf(): ByteArray? {
        val noteId = _uiState.value.deliveryNoteId ?: return null
        val (note, lines) = deliveryNoteRepository.getWithLineItems(noteId) ?: return null
        val order = orderRepository.getWithLineItems(_uiState.value.orderId)?.order ?: return null
        val customer = customerRepository.getById(order.customerId) ?: return null
        val business = settingsRepository.getBusinessProfile() ?: return null
        val pages = DeliveryNotePdfLayout.layOut(note, lines, order.deliveryAddress, customer, business)
        return InvoicePdfRenderer.render(pages)
    }

    fun exportDeliveryNotePdfForSharing() {
        viewModelScope.launch {
            val bytes = generateDeliveryNotePdf() ?: return@launch
            _uiState.update { it.copy(exportedDeliveryNotePdfForSharing = bytes, errorMessage = null) }
        }
    }

    fun deliveryNotePdfShareHandled() = _uiState.update { it.copy(exportedDeliveryNotePdfForSharing = null) }

    fun exportDeliveryNotePdfForPrinting() {
        viewModelScope.launch {
            val bytes = generateDeliveryNotePdf() ?: return@launch
            _uiState.update { it.copy(exportedDeliveryNotePdfForPrinting = bytes, errorMessage = null) }
        }
    }

    fun deliveryNotePdfPrintHandled() = _uiState.update { it.copy(exportedDeliveryNotePdfForPrinting = null) }
}
