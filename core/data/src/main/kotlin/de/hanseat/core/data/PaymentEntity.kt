package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import de.hanseat.core.model.Payment
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "payments",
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
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val amount: BigDecimal,
    val date: LocalDate,
    val note: String?,
)

fun PaymentEntity.toDomain() = Payment(id, invoiceId, amount, date, note)
fun Payment.toEntity() = PaymentEntity(id, invoiceId, amount, date, note)

@Dao
interface PaymentDao {
    @Insert
    suspend fun insert(entity: PaymentEntity): Long

    /** Payments are never edited after entry, only added or removed (§2.3.4, §3). */
    @Delete
    suspend fun delete(entity: PaymentEntity)

    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY date ASC")
    suspend fun getForInvoice(invoiceId: Long): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId ORDER BY date ASC")
    fun observeForInvoice(invoiceId: Long): Flow<List<PaymentEntity>>

    /** §2.7: every payment received within a period, regardless of which invoice it's for. */
    @Query("SELECT * FROM payments WHERE date BETWEEN :from AND :to ORDER BY date ASC")
    suspend fun inRange(from: LocalDate, to: LocalDate): List<PaymentEntity>

    /** §2.18: one-shot read for the anonymised support copy — never used for ordinary production reads/edits. */
    @Query("SELECT * FROM payments")
    suspend fun getAll(): List<PaymentEntity>
}
