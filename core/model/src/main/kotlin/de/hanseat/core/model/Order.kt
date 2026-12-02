package de.hanseat.core.model

import de.hanseat.core.common.BigDecimalSerializer
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** §2.11: displayed order status, derived from which stage dates are set — never stored. */
enum class OrderDisplayStatus { OPEN, CONFIRMED, ON_THE_WAY, DELIVERED, CANCELLED }

/**
 * §2.11 / §3: three independent stage dates (any subset may be set at once) plus cancellation.
 * No number series. [invoiceId] is set on first confirmation and never changed afterward, even
 * if the order's line items change later (that only produces [changeNoteLineItemsSnapshot]).
 */
data class Order(
    val id: Long = 0,
    val customerId: Long,
    val orderDate: LocalDate = LocalDate.now(),
    val deliveryAddress: Address? = null,
    val notes: String = "",
    val confirmedAt: LocalDate? = null,
    val onTheWayAt: LocalDate? = null,
    val deliveredAt: LocalDate? = null,
    val cancelledAt: LocalDate? = null,
    val invoiceId: Long? = null,
    /** Snapshot of line items as they were when [invoiceId] was created; drives the change note. */
    val changeNoteLineItemsSnapshot: List<OrderLineItem>? = null,
)

/**
 * Mirrors [InvoiceLineItem]'s shape: an order's lines seed the auto-created draft invoice
 * directly. Serializable because [Order.changeNoteLineItemsSnapshot] is stored as a JSON blob.
 */
@Serializable
data class OrderLineItem(
    val id: Long = 0,
    val orderId: Long,
    val displayOrder: Int,
    val description: String,
    @Serializable(with = BigDecimalSerializer::class) val quantity: BigDecimal,
    val unitLabel: String,
    @Serializable(with = BigDecimalSerializer::class) val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val sourceProductId: Long? = null,
    val attributeValueSnapshot: Map<Long, AttributeValue> = emptyMap(),
)

data class OrderWithLineItems(
    val order: Order,
    val lineItems: List<OrderLineItem>,
)

fun deriveOrderDisplayStatus(order: Order): OrderDisplayStatus = when {
    order.cancelledAt != null -> OrderDisplayStatus.CANCELLED
    order.deliveredAt != null -> OrderDisplayStatus.DELIVERED
    order.onTheWayAt != null -> OrderDisplayStatus.ON_THE_WAY
    order.confirmedAt != null -> OrderDisplayStatus.CONFIRMED
    else -> OrderDisplayStatus.OPEN
}
