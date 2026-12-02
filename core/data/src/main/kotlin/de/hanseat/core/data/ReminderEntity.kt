package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import de.hanseat.core.model.Reminder
import de.hanseat.core.model.ReminderStage
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("invoiceId")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val stage: ReminderStage,
    val createdAt: LocalDate,
    val newDeadline: LocalDate,
    val fee: BigDecimal,
    val openAmountAsPrinted: BigDecimal,
)

fun ReminderEntity.toDomain() = Reminder(id, invoiceId, stage, createdAt, newDeadline, fee, openAmountAsPrinted)
fun Reminder.toEntity() = ReminderEntity(id, invoiceId, stage, createdAt, newDeadline, fee, openAmountAsPrinted)

@Dao
interface ReminderDao {
    @Insert
    suspend fun insert(entity: ReminderEntity): Long

    @Delete
    suspend fun delete(entity: ReminderEntity)

    @Query("SELECT * FROM reminders WHERE invoiceId = :invoiceId ORDER BY createdAt ASC")
    suspend fun getForInvoice(invoiceId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE invoiceId = :invoiceId ORDER BY createdAt ASC")
    fun observeForInvoice(invoiceId: Long): Flow<List<ReminderEntity>>
}
