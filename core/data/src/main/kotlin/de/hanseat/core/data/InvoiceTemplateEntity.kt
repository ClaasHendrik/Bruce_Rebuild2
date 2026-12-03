package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.FieldPosition
import de.hanseat.core.model.InvoiceTemplate
import de.hanseat.core.model.TemplateField
import de.hanseat.core.model.TemplateLayoutMode
import de.hanseat.core.model.TemplateTableColumn
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "invoice_templates")
data class InvoiceTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val layoutMode: TemplateLayoutMode,
    val referencePhotoPath: String?,
    val fieldPositions: Map<TemplateField, FieldPosition>,
    val tableAnchor: FieldPosition?,
    val tableRowHeightMm: Double,
    val tableColumns: Map<TemplateTableColumn, de.hanseat.core.model.TableColumnPosition>,
)

fun InvoiceTemplateEntity.toDomain() = InvoiceTemplate(
    id, name, layoutMode, referencePhotoPath, fieldPositions, tableAnchor, tableRowHeightMm, tableColumns,
)

fun InvoiceTemplate.toEntity() = InvoiceTemplateEntity(
    id, name, layoutMode, referencePhotoPath, fieldPositions, tableAnchor, tableRowHeightMm, tableColumns,
)

@Dao
interface InvoiceTemplateDao {
    @Insert
    suspend fun insert(entity: InvoiceTemplateEntity): Long

    @Update
    suspend fun update(entity: InvoiceTemplateEntity)

    @Delete
    suspend fun delete(entity: InvoiceTemplateEntity)

    @Query("SELECT * FROM invoice_templates ORDER BY name ASC")
    fun observeAll(): Flow<List<InvoiceTemplateEntity>>

    @Query("SELECT * FROM invoice_templates WHERE id = :id")
    suspend fun getById(id: Long): InvoiceTemplateEntity?

    @Query("SELECT * FROM invoice_templates ORDER BY id ASC LIMIT 1")
    suspend fun getFirst(): InvoiceTemplateEntity?

    /** §2.18: one-shot read for the anonymised support copy. */
    @Query("SELECT * FROM invoice_templates")
    suspend fun getAll(): List<InvoiceTemplateEntity>
}
