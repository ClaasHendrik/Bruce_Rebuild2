package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.EInvoiceSyntax
import de.hanseat.core.model.ReceivedInvoice
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "received_invoices",
    indices = [Index(value = ["sellerName", "number", "issueDate"], unique = true)],
)
data class ReceivedInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sellerName: String,
    val number: String,
    val issueDate: LocalDate,
    val dueDate: LocalDate?,
    val total: BigDecimal,
    val currency: String,
    val syntax: EInvoiceSyntax,
    val sourceFileName: String,
    val isCreditNote: Boolean,
    val isPaid: Boolean,
)

fun ReceivedInvoiceEntity.toDomain() = ReceivedInvoice(
    id, sellerName, number, issueDate, dueDate, total, currency, syntax, sourceFileName, isCreditNote, isPaid,
)

fun ReceivedInvoice.toEntity() = ReceivedInvoiceEntity(
    id, sellerName, number, issueDate, dueDate, total, currency, syntax, sourceFileName, isCreditNote, isPaid,
)

@Dao
interface ReceivedInvoiceDao {
    @Insert
    suspend fun insert(entity: ReceivedInvoiceEntity): Long

    @Update
    suspend fun update(entity: ReceivedInvoiceEntity)

    @Delete
    suspend fun delete(entity: ReceivedInvoiceEntity)

    /** §A.17 #85: a duplicate (same seller, number and date) opens the stored invoice instead. */
    @Query("SELECT * FROM received_invoices WHERE sellerName = :sellerName AND number = :number AND issueDate = :issueDate")
    suspend fun findDuplicate(sellerName: String, number: String, issueDate: LocalDate): ReceivedInvoiceEntity?

    @Query("SELECT * FROM received_invoices ORDER BY issueDate DESC")
    fun observeAll(): Flow<List<ReceivedInvoiceEntity>>

    @Query("SELECT * FROM received_invoices WHERE issueDate BETWEEN :from AND :to")
    suspend fun inRange(from: LocalDate, to: LocalDate): List<ReceivedInvoiceEntity>

    /** §2.18: the anonymised support copy excludes received invoices entirely (third-party data the spec's scrubbing rules don't cover). */
    @Query("DELETE FROM received_invoices")
    suspend fun deleteAll()
}
