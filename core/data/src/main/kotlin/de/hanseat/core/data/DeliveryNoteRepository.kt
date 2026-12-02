package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.DeliveryNote
import de.hanseat.core.model.DeliveryNoteLineItem
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.11: a Lieferschein is created from an order's current lines, minus prices (§2.11's own
 * rule — a delivery note never shows one), and numbered `LS-<order id>`: unique and stable per
 * order, but explicitly not required to be gap-free the way invoice/offer numbers are.
 */
class DeliveryNoteRepository(
    private val db: HanseatDatabase,
    private val deliveryNoteDao: DeliveryNoteDao,
    private val lineItemDao: DeliveryNoteLineItemDao,
    private val orderLineItemDao: OrderLineItemDao,
) {
    fun observeForOrder(orderId: Long): Flow<List<DeliveryNote>> =
        deliveryNoteDao.observeForOrder(orderId).map { it.map { e -> e.toDomain() } }

    suspend fun getWithLineItems(deliveryNoteId: Long): Pair<DeliveryNote, List<DeliveryNoteLineItem>>? {
        val note = deliveryNoteDao.getById(deliveryNoteId)?.toDomain() ?: return null
        val lines = lineItemDao.getForDeliveryNote(deliveryNoteId).map { it.toDomain() }
        return note to lines
    }

    /** Idempotent: `LS-<order id>` is unique by construction, so a repeat call returns the same note. */
    suspend fun create(orderId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val existing = deliveryNoteDao.getForOrder(orderId).firstOrNull()
        if (existing != null) {
            existing.id
        } else {
            val orderLines = orderLineItemDao.getForOrder(orderId)
            val noteId = deliveryNoteDao.insert(
                DeliveryNoteEntity(orderId = orderId, number = "LS-$orderId", createdAt = today, recipientSignatureImagePath = null),
            )
            lineItemDao.insertAll(
                orderLines.mapIndexed { index, line ->
                    DeliveryNoteLineItemEntity(
                        deliveryNoteId = noteId,
                        displayOrder = index,
                        description = line.description,
                        quantity = line.quantity,
                        unitLabel = line.unitLabel,
                        notes = "",
                    )
                },
            )
            noteId
        }
    }
}
