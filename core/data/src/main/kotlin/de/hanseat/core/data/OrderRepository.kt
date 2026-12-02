package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.OrderWithLineItems
import de.hanseat.core.model.PaymentTermsMode
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.11: an order has no draft/final split — its header and line items stay editable at any
 * stage. The three stage dates (confirmed/on the way/delivered) and cancellation are each set at
 * most once: repeating an action that already happened is a no-op, not an error, so a double tap
 * can never silently overwrite the real stage date. [Order.invoiceId] and
 * [Order.changeNoteLineItemsSnapshot] are both frozen at the moment of first confirmation, so a
 * later edit to the order's lines is detectable as a diff against that snapshot (§2.11).
 */
class OrderRepository(
    private val db: HanseatDatabase,
    private val orderDao: OrderDao,
    private val lineItemDao: OrderLineItemDao,
    private val businessProfileDao: BusinessProfileDao,
    private val invoiceDao: InvoiceDao,
    private val invoiceLineItemDao: InvoiceLineItemDao,
) {
    fun observeAll(): Flow<List<Order>> = orderDao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun getWithLineItems(orderId: Long): OrderWithLineItems? {
        val order = orderDao.getById(orderId)?.toDomain() ?: return null
        val lines = lineItemDao.getForOrder(orderId).map { it.toDomain() }
        return OrderWithLineItems(order, lines)
    }

    /**
     * Atomic header+lines upsert; allowed at any stage, per §2.11's own note on this. Only the
     * fields a caller is meant to edit this way are written — the stage dates, [Order.invoiceId]
     * and [Order.changeNoteLineItemsSnapshot] always come from the stored row, never from
     * whatever a UI layer's [order] happens to carry, so a lines-only edit can never accidentally
     * wipe confirmation state back to its defaults.
     */
    suspend fun save(order: Order, lineItems: List<OrderLineItem>): Long = db.withTransaction {
        val orderedLines = lineItems.mapIndexed { index, line -> line.copy(displayOrder = index) }
        if (order.id == 0L) {
            val newId = orderDao.insert(order.toEntity())
            lineItemDao.insertAll(orderedLines.map { it.copy(orderId = newId).toEntity() })
            newId
        } else {
            val existing = orderDao.getById(order.id) ?: throw IllegalArgumentException("Order ${order.id} not found")
            val updated = existing.copy(
                customerId = order.customerId,
                orderDate = order.orderDate,
                deliveryAddress = order.deliveryAddress,
                notes = order.notes,
            )
            orderDao.update(updated)
            lineItemDao.deleteAllForOrder(order.id)
            lineItemDao.insertAll(orderedLines.map { it.copy(orderId = order.id).toEntity() })
            order.id
        }
    }

    suspend fun delete(orderId: Long) {
        orderDao.getById(orderId)?.let { orderDao.delete(it) }
    }

    /**
     * §2.11: the first confirmation creates the order's draft invoice and freezes a snapshot of
     * the order's current lines as the baseline a later line-item edit is diffed against.
     * Confirming again is a no-op — [Order.invoiceId] never changes once set.
     */
    suspend fun confirm(orderId: Long, today: LocalDate = LocalDate.now()): Order = db.withTransaction {
        val entity = orderDao.getById(orderId) ?: throw IllegalArgumentException("Order $orderId not found")
        if (entity.confirmedAt != null) return@withTransaction entity.toDomain()

        val orderLines = lineItemDao.getForOrder(orderId)
        val business = businessProfileDao.get()
        val draftInvoice = InvoiceEntity(
            customerId = entity.customerId,
            templateId = null,
            status = InvoiceStatus.DRAFT,
            number = null,
            invoiceDate = today,
            dateOfSupply = today,
            discountPercent = BigDecimal.ZERO,
            deliveryAddress = entity.deliveryAddress,
            paymentTermsMode = business?.defaultPaymentTermsMode ?: PaymentTermsMode.DUE_IN_DAYS,
            dueInDays = business?.defaultDueDays ?: 14,
            installmentPlan = null,
            internalNotes = entity.notes,
            isKleinbetragsrechnung = false,
            frozenCustomer = null,
            frozenBusiness = null,
            cancelsInvoiceId = null,
            isRetroactiveImport = false,
            retroactiveOriginalNumber = null,
            retroactiveGrossTotal = null,
            retroactiveAttachmentPath = null,
            sourceOrderId = entity.id,
            sourceOfferId = null,
        )
        val invoiceId = invoiceDao.insert(draftInvoice)
        invoiceLineItemDao.insertAll(
            orderLines.mapIndexed { index, line ->
                InvoiceLineItemEntity(
                    invoiceId = invoiceId,
                    displayOrder = index,
                    description = line.description,
                    quantity = line.quantity,
                    unitLabel = line.unitLabel,
                    netUnitPrice = line.netUnitPrice,
                    taxRate = line.taxRate,
                    sourceProductId = line.sourceProductId,
                    attributeValueSnapshot = line.attributeValueSnapshot,
                )
            },
        )

        val confirmed = entity.copy(
            confirmedAt = today,
            invoiceId = invoiceId,
            changeNoteLineItemsSnapshot = orderLines.map { it.toDomain() },
        )
        orderDao.update(confirmed)
        confirmed.toDomain()
    }

    suspend fun markOnTheWay(orderId: Long, today: LocalDate = LocalDate.now()): Order =
        setStageDateOnce(orderId) { it.copy(onTheWayAt = it.onTheWayAt ?: today) }

    suspend fun markDelivered(orderId: Long, today: LocalDate = LocalDate.now()): Order =
        setStageDateOnce(orderId) { it.copy(deliveredAt = it.deliveredAt ?: today) }

    suspend fun cancel(orderId: Long, today: LocalDate = LocalDate.now()): Order =
        setStageDateOnce(orderId) { it.copy(cancelledAt = it.cancelledAt ?: today) }

    private suspend fun setStageDateOnce(orderId: Long, transform: (OrderEntity) -> OrderEntity): Order = db.withTransaction {
        val entity = orderDao.getById(orderId) ?: throw IllegalArgumentException("Order $orderId not found")
        val updated = transform(entity)
        orderDao.update(updated)
        updated.toDomain()
    }

    /** The diff an edited order's lines show against what its invoice was created from (§2.11). */
    suspend fun changedLineItemsSinceInvoiceCreation(orderId: Long): Boolean {
        val entity = orderDao.getById(orderId) ?: return false
        val snapshot = entity.changeNoteLineItemsSnapshot ?: return false
        val current = lineItemDao.getForOrder(orderId).map { it.toDomain() }
        return current.map { it.copy(id = 0, orderId = 0) } != snapshot.map { it.copy(id = 0, orderId = 0) }
    }
}
