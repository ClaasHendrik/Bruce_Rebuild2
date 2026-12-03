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
import de.hanseat.core.model.FrozenBusinessSnapshot
import de.hanseat.core.model.FrozenCustomerSnapshot
import de.hanseat.core.model.InstallmentPlan
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "invoices",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = InvoiceTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("customerId"), Index("templateId"), Index(value = ["number"], unique = true)],
)
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long?,
    val templateId: Long?,
    val status: InvoiceStatus,
    val number: String?,
    val invoiceDate: LocalDate,
    val dateOfSupply: LocalDate,
    val discountPercent: BigDecimal,
    @Embedded(prefix = "delivery_") val deliveryAddress: Address?,
    val paymentTermsMode: PaymentTermsMode,
    val dueInDays: Int?,
    val installmentPlan: InstallmentPlan?,
    val internalNotes: String,
    val isKleinbetragsrechnung: Boolean,
    @Embedded(prefix = "frozen_customer_") val frozenCustomer: FrozenCustomerSnapshot?,
    @Embedded(prefix = "frozen_business_") val frozenBusiness: FrozenBusinessSnapshot?,
    val cancelsInvoiceId: Long?,
    val isRetroactiveImport: Boolean,
    val retroactiveOriginalNumber: String?,
    val retroactiveGrossTotal: BigDecimal?,
    val retroactiveAttachmentPath: String?,
    val sourceOrderId: Long?,
    val sourceOfferId: Long?,
)

fun InvoiceEntity.toDomain() = Invoice(
    id = id,
    customerId = customerId,
    templateId = templateId,
    status = status,
    number = number,
    invoiceDate = invoiceDate,
    dateOfSupply = dateOfSupply,
    discountPercent = discountPercent,
    deliveryAddress = deliveryAddress,
    paymentTermsMode = paymentTermsMode,
    dueInDays = dueInDays,
    installmentPlan = installmentPlan,
    internalNotes = internalNotes,
    isKleinbetragsrechnung = isKleinbetragsrechnung,
    frozenCustomer = frozenCustomer,
    frozenBusiness = frozenBusiness,
    cancelsInvoiceId = cancelsInvoiceId,
    isRetroactiveImport = isRetroactiveImport,
    retroactiveOriginalNumber = retroactiveOriginalNumber,
    retroactiveGrossTotal = retroactiveGrossTotal,
    retroactiveAttachmentPath = retroactiveAttachmentPath,
    sourceOrderId = sourceOrderId,
    sourceOfferId = sourceOfferId,
)

fun Invoice.toEntity() = InvoiceEntity(
    id = id,
    customerId = customerId,
    templateId = templateId,
    status = status,
    number = number,
    invoiceDate = invoiceDate,
    dateOfSupply = dateOfSupply,
    discountPercent = discountPercent,
    deliveryAddress = deliveryAddress,
    paymentTermsMode = paymentTermsMode,
    dueInDays = dueInDays,
    installmentPlan = installmentPlan,
    internalNotes = internalNotes,
    isKleinbetragsrechnung = isKleinbetragsrechnung,
    frozenCustomer = frozenCustomer,
    frozenBusiness = frozenBusiness,
    cancelsInvoiceId = cancelsInvoiceId,
    isRetroactiveImport = isRetroactiveImport,
    retroactiveOriginalNumber = retroactiveOriginalNumber,
    retroactiveGrossTotal = retroactiveGrossTotal,
    retroactiveAttachmentPath = retroactiveAttachmentPath,
    sourceOrderId = sourceOrderId,
    sourceOfferId = sourceOfferId,
)

@Entity(
    tableName = "invoice_line_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceProductId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("invoiceId"), Index("sourceProductId")],
)
data class InvoiceLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val sourceProductId: Long?,
    val attributeValueSnapshot: Map<Long, AttributeValue>,
)

fun InvoiceLineItemEntity.toDomain() = InvoiceLineItem(
    id, invoiceId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

fun InvoiceLineItem.toEntity() = InvoiceLineItemEntity(
    id, invoiceId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

@Dao
interface InvoiceDao {
    @Insert
    suspend fun insert(entity: InvoiceEntity): Long

    /**
     * The caller must re-check [InvoiceEntity.status] against the freshly-read row before
     * calling this for anything but a draft — Room/SQLite itself won't refuse the write (§2.3.1,
     * §4.2): that re-check is the repository's job, done against this same authoritative table.
     */
    @Update
    suspend fun update(entity: InvoiceEntity)

    @Delete
    suspend fun delete(entity: InvoiceEntity)

    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun getById(id: Long): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE id = :id")
    fun observeById(id: Long): Flow<InvoiceEntity?>

    @Query("SELECT * FROM invoices ORDER BY invoiceDate DESC")
    fun observeAll(): Flow<List<InvoiceEntity>>

    /** §2.8: one-shot read for the Home dashboard's snapshot report. */
    @Query("SELECT * FROM invoices")
    suspend fun getAll(): List<InvoiceEntity>

    @Query("SELECT * FROM invoices WHERE customerId = :customerId ORDER BY invoiceDate DESC")
    fun observeByCustomer(customerId: Long): Flow<List<InvoiceEntity>>

    /** §2.1: one-shot read for the per-customer history view. */
    @Query("SELECT * FROM invoices WHERE customerId = :customerId ORDER BY invoiceDate DESC")
    suspend fun getByCustomer(customerId: Long): List<InvoiceEntity>

    /** Every issued number for one calendar year's series prefix, to derive the next one (§4.1). */
    @Query("SELECT number FROM invoices WHERE number LIKE :yearSeriesPrefix || '%' AND number IS NOT NULL")
    suspend fun numbersForYearSeries(yearSeriesPrefix: String): List<String>

    /** §2.3.7: cascades to line items/payments/reminders; the customer itself is deleted separately. */
    @Query("DELETE FROM invoices WHERE customerId = :customerId")
    suspend fun deleteAllForCustomer(customerId: Long)

    /** §2.16: every finalized invoice issued within [from, to], in issuance order, for the turnover counter. */
    @Query("SELECT * FROM invoices WHERE status = 'FINALIZED' AND invoiceDate BETWEEN :from AND :to ORDER BY invoiceDate ASC, id ASC")
    suspend fun finalizedInRange(from: LocalDate, to: LocalDate): List<InvoiceEntity>

    /**
     * §2.7: finalized or cancelled invoices issued within [from, to] — drafts are always
     * excluded, but a Stornorechnung and the original it cancels are both included (both end up
     * status CANCELLED), so their negated-quantity totals offset each other correctly.
     */
    @Query("SELECT * FROM invoices WHERE status IN ('FINALIZED', 'CANCELLED') AND invoiceDate BETWEEN :from AND :to ORDER BY invoiceDate ASC, number ASC")
    suspend fun forAccountantExport(from: LocalDate, to: LocalDate): List<InvoiceEntity>
}

@Dao
interface InvoiceLineItemDao {
    @Insert
    suspend fun insertAll(entities: List<InvoiceLineItemEntity>)

    @Update
    suspend fun updateAll(entities: List<InvoiceLineItemEntity>)

    @Query("DELETE FROM invoice_line_items WHERE invoiceId = :invoiceId")
    suspend fun deleteAllForInvoice(invoiceId: Long)

    @Query("SELECT * FROM invoice_line_items WHERE invoiceId = :invoiceId ORDER BY displayOrder ASC")
    suspend fun getForInvoice(invoiceId: Long): List<InvoiceLineItemEntity>

    @Query("SELECT * FROM invoice_line_items WHERE invoiceId = :invoiceId ORDER BY displayOrder ASC")
    fun observeForInvoice(invoiceId: Long): Flow<List<InvoiceLineItemEntity>>
}
