package de.hanseat.core.data

import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.AttributeCategoryInUseException
import de.hanseat.core.model.AttributeOption
import de.hanseat.core.model.AttributeOptionInUseException
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.InvalidPriceTableException
import de.hanseat.core.model.PriceTable
import de.hanseat.core.model.Product
import de.hanseat.core.model.UnitInUseException
import de.hanseat.core.model.UnitOfMeasurement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** §2.2: a unit of measurement; refused to delete while any product still uses it. */
class UnitRepository(private val dao: UnitDao) {
    fun observeAll(): Flow<List<UnitOfMeasurement>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun insert(unit: UnitOfMeasurement): Long = dao.insert(unit.toEntity())
    suspend fun update(unit: UnitOfMeasurement) = dao.update(unit.toEntity())

    suspend fun delete(unit: UnitOfMeasurement) {
        val count = dao.countProductsUsingUnit(unit.id)
        if (count > 0) throw UnitInUseException(count)
        dao.delete(unit.toEntity())
    }
}

/**
 * §2.2: attribute categories and their options. An option can't be deleted while any product's
 * attribute-value map still references its internal id (never its label — see [AttributeValue]'s
 * own doc comment); a category can't be deleted while any of its options is still referenced by a
 * product, or while it's one of a [PriceTable]'s axes.
 */
class AttributeCategoryRepository(
    private val categoryDao: AttributeCategoryDao,
    private val optionDao: AttributeOptionDao,
    private val priceTableDao: PriceTableDao,
) {
    fun observeAll(): Flow<List<AttributeCategory>> = categoryDao.observeAll().map { it.map { e -> e.toDomain() } }

    fun observeOptions(categoryId: Long): Flow<List<AttributeOption>> =
        optionDao.observeByCategory(categoryId).map { it.map { e -> e.toDomain() } }

    suspend fun getOptions(categoryId: Long): List<AttributeOption> = optionDao.getByCategory(categoryId).map { it.toDomain() }

    suspend fun insertCategory(category: AttributeCategory): Long = categoryDao.insert(category.toEntity())
    suspend fun updateCategory(category: AttributeCategory) = categoryDao.update(category.toEntity())

    suspend fun deleteCategory(category: AttributeCategory) {
        val options = optionDao.getByCategory(category.id)
        val referencedCount = options.sumOf { countProductsReferencing(it.id) }
        if (referencedCount > 0) {
            throw AttributeCategoryInUseException("$referencedCount product(s) reference one of its options")
        }
        val usedInPriceTable = priceTableDao.getAll().any { category.id in it.attributeCategoryIds }
        if (usedInPriceTable) {
            throw AttributeCategoryInUseException("it is one of a price table's axes")
        }
        categoryDao.delete(category.toEntity())
    }

    suspend fun insertOption(option: AttributeOption): Long = optionDao.insert(option.toEntity())
    suspend fun updateOption(option: AttributeOption) = optionDao.update(option.toEntity())

    suspend fun deleteOption(option: AttributeOption) {
        val count = countProductsReferencing(option.id)
        if (count > 0) throw AttributeOptionInUseException(count)
        optionDao.delete(option.toEntity())
    }

    /** Two LIKE passes (comma- and brace-terminated) so e.g. option id 1 never matches option id 17. */
    private suspend fun countProductsReferencing(optionId: Long): Int =
        optionDao.countProductsReferencingOptionIdFragment("\"optionId\":$optionId,") +
            optionDao.countProductsReferencingOptionIdFragment("\"optionId\":$optionId}")
}

/** §2.2: a reusable price-list entry. Deleting one is never restricted — every reference to it elsewhere is informational-only (§2.3.2) and set-null on delete. */
class ProductRepository(private val dao: ProductDao) {
    fun observeAll(): Flow<List<Product>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun getById(id: Long): Product? = dao.getById(id)?.toDomain()

    suspend fun insert(product: Product): Long = dao.insert(product.toEntity())
    suspend fun update(product: Product) = dao.update(product.toEntity())
    suspend fun delete(product: Product) = dao.delete(product.toEntity())
}

/** §2.2 (v3): groups 1-3 attribute-category axes under a shared unit/tax rate; each category belongs to at most one price table. */
class PriceTableRepository(private val dao: PriceTableDao) {
    fun observeAll(): Flow<List<PriceTable>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun getById(id: Long): PriceTable? = dao.getAll().find { it.id == id }?.toDomain()

    suspend fun insert(priceTable: PriceTable): Long {
        validate(priceTable)
        return dao.insert(priceTable.toEntity())
    }

    suspend fun update(priceTable: PriceTable) {
        validate(priceTable)
        dao.update(priceTable.toEntity())
    }

    suspend fun delete(priceTable: PriceTable) = dao.delete(priceTable.toEntity())

    private suspend fun validate(priceTable: PriceTable) {
        if (priceTable.attributeCategoryIds.isEmpty() || priceTable.attributeCategoryIds.size > 3) {
            throw InvalidPriceTableException("must have between 1 and 3 attribute categories")
        }
        val takenByOthers = dao.getAll()
            .filter { it.id != priceTable.id }
            .flatMap { it.attributeCategoryIds }
            .toSet()
        val conflict = priceTable.attributeCategoryIds.firstOrNull { it in takenByOthers }
        if (conflict != null) {
            throw InvalidPriceTableException("category $conflict already belongs to another price table")
        }
    }
}
