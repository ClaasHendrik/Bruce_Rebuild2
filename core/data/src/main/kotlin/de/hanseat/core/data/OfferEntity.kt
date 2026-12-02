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
import de.hanseat.core.model.Offer
import de.hanseat.core.model.OfferLineItem
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "offers",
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
            childColumns = ["convertedToInvoiceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("customerId"), Index(value = ["number"], unique = true), Index("convertedToInvoiceId")],
)
data class OfferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    @Embedded(prefix = "delivery_") val deliveryAddress: Address?,
    val status: OfferStatus,
    val number: String?,
    val offerDate: LocalDate,
    val validUntil: LocalDate?,
    val introText: String,
    val closingText: String,
    val internalNotes: String,
    val convertedToInvoiceId: Long?,
)

fun OfferEntity.toDomain() = Offer(
    id, customerId, deliveryAddress, status, number, offerDate, validUntil, introText, closingText,
    internalNotes, convertedToInvoiceId,
)

fun Offer.toEntity() = OfferEntity(
    id, customerId, deliveryAddress, status, number, offerDate, validUntil, introText, closingText,
    internalNotes, convertedToInvoiceId,
)

@Entity(
    tableName = "offer_line_items",
    foreignKeys = [
        ForeignKey(
            entity = OfferEntity::class,
            parentColumns = ["id"],
            childColumns = ["offerId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceProductId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("offerId"), Index("sourceProductId")],
)
data class OfferLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val offerId: Long,
    val displayOrder: Int,
    val description: String,
    val quantity: BigDecimal,
    val unitLabel: String,
    val netUnitPrice: BigDecimal,
    val taxRate: TaxRate,
    val sourceProductId: Long?,
    val attributeValueSnapshot: Map<Long, AttributeValue>,
)

fun OfferLineItemEntity.toDomain() = OfferLineItem(
    id, offerId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

fun OfferLineItem.toEntity() = OfferLineItemEntity(
    id, offerId, displayOrder, description, quantity, unitLabel, netUnitPrice, taxRate,
    sourceProductId, attributeValueSnapshot,
)

@Dao
interface OfferDao {
    @Insert
    suspend fun insert(entity: OfferEntity): Long

    @Update
    suspend fun update(entity: OfferEntity)

    @Delete
    suspend fun delete(entity: OfferEntity)

    @Query("SELECT * FROM offers WHERE id = :id")
    suspend fun getById(id: Long): OfferEntity?

    @Query("SELECT * FROM offers ORDER BY offerDate DESC")
    fun observeAll(): Flow<List<OfferEntity>>

    /** §2.8: one-shot read for the Home dashboard's snapshot report. */
    @Query("SELECT * FROM offers")
    suspend fun getAll(): List<OfferEntity>

    @Query("SELECT number FROM offers WHERE number LIKE :yearSeriesPrefix || '%' AND number IS NOT NULL")
    suspend fun numbersForYearSeries(yearSeriesPrefix: String): List<String>

    /** §2.3.7: cascades to the offer's own line items. */
    @Query("DELETE FROM offers WHERE customerId = :customerId")
    suspend fun deleteAllForCustomer(customerId: Long)
}

@Dao
interface OfferLineItemDao {
    @Insert
    suspend fun insertAll(entities: List<OfferLineItemEntity>)

    @Update
    suspend fun updateAll(entities: List<OfferLineItemEntity>)

    @Query("DELETE FROM offer_line_items WHERE offerId = :offerId")
    suspend fun deleteAllForOffer(offerId: Long)

    @Query("SELECT * FROM offer_line_items WHERE offerId = :offerId ORDER BY displayOrder ASC")
    suspend fun getForOffer(offerId: Long): List<OfferLineItemEntity>
}
