package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import de.hanseat.core.model.DeliveryNote
import de.hanseat.core.model.DeliveryNoteLineItem
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "delivery_notes",
    foreignKeys = [
        ForeignKey(entity = OrderEntity::class, parentColumns = ["id"], childColumns = ["orderId"]),
    ],
    indices = [Index("orderId"), Index(value = ["number"], unique = true)],
)
data class DeliveryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val number: String,
    val createdAt: LocalDate,
    val recipientSignatureImagePath: String?,
)

fun DeliveryNoteEntity.toDomain() = DeliveryNote(id, orderId, number, createdAt, recipientSignatureImagePath)
fun DeliveryNote.toEntity() = DeliveryNoteEntity(id, orderId, number, createdAt, recipientSignatureImagePath)

@Entity(
    tableName = "delivery_note_line_items",
    foreignKeys = [
        ForeignKey(
            entity = DeliveryNoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["deliveryNoteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("deliveryNoteId")],
)
data class DeliveryNoteLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deliveryNoteId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val notes: String,
)

fun DeliveryNoteLineItemEntity.toDomain() =
    DeliveryNoteLineItem(id, deliveryNoteId, displayOrder, description, quantity, unitLabel, notes)

fun DeliveryNoteLineItem.toEntity() =
    DeliveryNoteLineItemEntity(id, deliveryNoteId, displayOrder, description, quantity, unitLabel, notes)

@Dao
interface DeliveryNoteDao {
    @Insert
    suspend fun insert(entity: DeliveryNoteEntity): Long

    @Delete
    suspend fun delete(entity: DeliveryNoteEntity)

    @Query("SELECT * FROM delivery_notes WHERE orderId = :orderId")
    fun observeForOrder(orderId: Long): Flow<List<DeliveryNoteEntity>>

    @Query("SELECT * FROM delivery_notes WHERE id = :id")
    suspend fun getById(id: Long): DeliveryNoteEntity?

    @Query("SELECT * FROM delivery_notes WHERE orderId = :orderId")
    suspend fun getForOrder(orderId: Long): List<DeliveryNoteEntity>

    /** §2.3.7: cascades to the note's own line items; must run before the owning order is deleted. */
    @Query("DELETE FROM delivery_notes WHERE orderId = :orderId")
    suspend fun deleteAllForOrder(orderId: Long)
}

@Dao
interface DeliveryNoteLineItemDao {
    @Insert
    suspend fun insertAll(entities: List<DeliveryNoteLineItemEntity>)

    @Query("SELECT * FROM delivery_note_line_items WHERE deliveryNoteId = :deliveryNoteId ORDER BY displayOrder ASC")
    suspend fun getForDeliveryNote(deliveryNoteId: Long): List<DeliveryNoteLineItemEntity>
}
