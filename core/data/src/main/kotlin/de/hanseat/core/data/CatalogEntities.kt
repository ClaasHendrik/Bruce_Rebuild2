package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.AttributeOption
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.PriceTable
import de.hanseat.core.model.Product
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.UnitOfMeasurement
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "units")
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

fun UnitEntity.toDomain() = UnitOfMeasurement(id, name)
fun UnitOfMeasurement.toEntity() = UnitEntity(id, name)

@Entity(tableName = "attribute_categories")
data class AttributeCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val valueType: AttributeValueType,
    val displayOrder: Int,
)

fun AttributeCategoryEntity.toDomain() = AttributeCategory(id, name, valueType, displayOrder)
fun AttributeCategory.toEntity() = AttributeCategoryEntity(id, name, valueType, displayOrder)

@Entity(
    tableName = "attribute_options",
    foreignKeys = [
        ForeignKey(
            entity = AttributeCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [androidx.room.Index("categoryId")],
)
data class AttributeOptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val label: String,
    val displayOrder: Int,
)

fun AttributeOptionEntity.toDomain() = AttributeOption(id, categoryId, label, displayOrder)
fun AttributeOption.toEntity() = AttributeOptionEntity(id, categoryId, label, displayOrder)

@Entity(
    tableName = "price_tables",
    foreignKeys = [
        ForeignKey(entity = UnitEntity::class, parentColumns = ["id"], childColumns = ["unitId"]),
    ],
    indices = [androidx.room.Index("unitId")],
)
data class PriceTableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitId: Long,
    val taxRate: TaxRate,
    val attributeCategoryIds: List<Long>,
)

fun PriceTableEntity.toDomain() = PriceTable(id, name, unitId, taxRate, attributeCategoryIds)
fun PriceTable.toEntity() = PriceTableEntity(id, name, unitId, taxRate, attributeCategoryIds)

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(entity = UnitEntity::class, parentColumns = ["id"], childColumns = ["unitId"]),
    ],
    indices = [androidx.room.Index("unitId")],
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitId: Long,
    val netPrice: BigDecimal,
    val taxRate: TaxRate,
    val attributeValues: Map<Long, AttributeValue>,
)

fun ProductEntity.toDomain() = Product(id, name, unitId, netPrice, taxRate, attributeValues)
fun Product.toEntity() = ProductEntity(id, name, unitId, netPrice, taxRate, attributeValues)

@Dao
interface UnitDao {
    @Insert
    suspend fun insert(entity: UnitEntity): Long

    @Update
    suspend fun update(entity: UnitEntity)

    @Delete
    suspend fun delete(entity: UnitEntity)

    @Query("SELECT * FROM units ORDER BY name ASC")
    fun observeAll(): Flow<List<UnitEntity>>

    @Query("SELECT COUNT(*) FROM products WHERE unitId = :unitId")
    suspend fun countProductsUsingUnit(unitId: Long): Int
}

@Dao
interface AttributeCategoryDao {
    @Insert
    suspend fun insert(entity: AttributeCategoryEntity): Long

    @Update
    suspend fun update(entity: AttributeCategoryEntity)

    @Delete
    suspend fun delete(entity: AttributeCategoryEntity)

    @Query("SELECT * FROM attribute_categories ORDER BY displayOrder ASC")
    fun observeAll(): Flow<List<AttributeCategoryEntity>>

    @Query("SELECT * FROM attribute_categories WHERE id = :id")
    suspend fun getById(id: Long): AttributeCategoryEntity?
}

@Dao
interface AttributeOptionDao {
    @Insert
    suspend fun insert(entity: AttributeOptionEntity): Long

    @Update
    suspend fun update(entity: AttributeOptionEntity)

    @Delete
    suspend fun delete(entity: AttributeOptionEntity)

    @Query("SELECT * FROM attribute_options WHERE categoryId = :categoryId ORDER BY displayOrder ASC")
    fun observeByCategory(categoryId: Long): Flow<List<AttributeOptionEntity>>

    @Query("SELECT * FROM attribute_options WHERE categoryId = :categoryId ORDER BY displayOrder ASC")
    suspend fun getByCategory(categoryId: Long): List<AttributeOptionEntity>

    /** Usage count across products whose `attributeValues` JSON mentions this option id (§2.2). */
    @Query("SELECT COUNT(*) FROM products WHERE attributeValues LIKE '%' || :optionIdFragment || '%'")
    suspend fun countProductsReferencingOptionIdFragment(optionIdFragment: String): Int
}

@Dao
interface PriceTableDao {
    @Insert
    suspend fun insert(entity: PriceTableEntity): Long

    @Update
    suspend fun update(entity: PriceTableEntity)

    @Delete
    suspend fun delete(entity: PriceTableEntity)

    @Query("SELECT * FROM price_tables ORDER BY name ASC")
    fun observeAll(): Flow<List<PriceTableEntity>>

    @Query("SELECT * FROM price_tables")
    suspend fun getAll(): List<PriceTableEntity>
}

@Dao
interface ProductDao {
    @Insert
    suspend fun insert(entity: ProductEntity): Long

    @Update
    suspend fun update(entity: ProductEntity)

    @Delete
    suspend fun delete(entity: ProductEntity)

    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): ProductEntity?
}
