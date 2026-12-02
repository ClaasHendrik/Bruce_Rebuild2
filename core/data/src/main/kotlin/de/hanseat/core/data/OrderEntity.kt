package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.Address
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.Order
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("customerId"), Index("invoiceId")],
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val orderDate: LocalDate,
    @Embedded(prefix = "delivery_") val deliveryAddress: Address?,
    val notes: String,
    val confirmedAt: LocalDate?,
    val onTheWayAt: LocalDate?,
    val deliveredAt: LocalDate?,
    val cancelledAt: LocalDate?,
    val invoiceId: Long?,
    val changeNoteLineItemsSnapshot: List<OrderLineItem>?,
)

fun OrderEntity.toDomain() = Order(
    id, customerId, orderDate, deliveryAddress, notes, confirmedAt, onTheWayAt, deliveredAt,
    cancelledAt, invoiceId, changeNoteLineItemsSnapshot,
)

fun Order.toEntity() = OrderEntity(
    id, customerId, orderDate, deliveryAddress, notes, confirmedAt, onTheWayAt, deliveredAt,
    cancelledAt, invoiceId, changeNoteLineItemsSnapshot,
)

@Entity(
    tableName = "order_line_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceProductId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("orderId"), Index("sourceProductId")],
)
data class OrderLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val sourceProductId: Long?,
    val attributeValueSnapshot: Map<Long, AttributeValue>,
)

fun OrderLineItemEntity.toDomain() = OrderLineItem(
    id, orderId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

fun OrderLineItem.toEntity() = OrderLineItemEntity(
    id, orderId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

@Dao
interface OrderDao {
    @Insert
    suspend fun insert(entity: OrderEntity): Long

    @Update
    suspend fun update(entity: OrderEntity)

    @Delete
    suspend fun delete(entity: OrderEntity)

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getById(id: Long): OrderEntity?

    @Query("SELECT * FROM orders ORDER BY orderDate DESC")
    fun observeAll(): Flow<List<OrderEntity>>

    /** §2.8: one-shot read for the Home dashboard's snapshot report. */
    @Query("SELECT * FROM orders")
    suspend fun getAll(): List<OrderEntity>

    @Query("SELECT id FROM orders WHERE customerId = :customerId")
    suspend fun idsForCustomer(customerId: Long): List<Long>

    /** §2.3.7: cascades to the order's own line items; its delivery notes must be deleted first (no cascade there). */
    @Query("DELETE FROM orders WHERE customerId = :customerId")
    suspend fun deleteAllForCustomer(customerId: Long)
}

@Dao
interface OrderLineItemDao {
    @Insert
    suspend fun insertAll(entities: List<OrderLineItemEntity>)

    @Update
    suspend fun updateAll(entities: List<OrderLineItemEntity>)

    @Query("DELETE FROM order_line_items WHERE orderId = :orderId")
    suspend fun deleteAllForOrder(orderId: Long)

    @Query("SELECT * FROM order_line_items WHERE orderId = :orderId ORDER BY displayOrder ASC")
    suspend fun getForOrder(orderId: Long): List<OrderLineItemEntity>
}
