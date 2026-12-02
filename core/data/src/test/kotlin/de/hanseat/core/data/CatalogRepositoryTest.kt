package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.AttributeCategory
import de.hanseat.core.model.AttributeCategoryInUseException
import de.hanseat.core.model.AttributeOption
import de.hanseat.core.model.AttributeOptionInUseException
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.InvalidPriceTableException
import de.hanseat.core.model.PriceTable
import de.hanseat.core.model.Product
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.UnitInUseException
import de.hanseat.core.model.UnitOfMeasurement
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CatalogRepositoryTest {
    private lateinit var db: HanseatDatabase
    private lateinit var unitRepo: UnitRepository
    private lateinit var categoryRepo: AttributeCategoryRepository
    private lateinit var productRepo: ProductRepository
    private lateinit var priceTableRepo: PriceTableRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java).build()
        unitRepo = UnitRepository(db.unitDao())
        categoryRepo = AttributeCategoryRepository(db.attributeCategoryDao(), db.attributeOptionDao(), db.priceTableDao())
        productRepo = ProductRepository(db.productDao())
        priceTableRepo = PriceTableRepository(db.priceTableDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deleting a unit still used by a product is refused`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        productRepo.insert(Product(name = "Brennholz", unitId = unitId, netPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7))

        assertThrows(UnitInUseException::class.java) {
            runBlocking { unitRepo.delete(UnitOfMeasurement(id = unitId, name = "Ster")) }
        }
    }

    @Test
    fun `deleting an unused unit succeeds`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Stück"))
        unitRepo.delete(UnitOfMeasurement(id = unitId, name = "Stück"))
    }

    @Test
    fun `deleting an option still referenced by a product is refused`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val categoryId = categoryRepo.insertCategory(AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0))
        val optionId = categoryRepo.insertOption(AttributeOption(categoryId = categoryId, label = "Buche", displayOrder = 0))
        productRepo.insert(
            Product(
                name = "Brennholz Buche", unitId = unitId, netPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7,
                attributeValues = mapOf(categoryId to AttributeValue.OptionRef(optionId)),
            ),
        )

        assertThrows(AttributeOptionInUseException::class.java) {
            runBlocking { categoryRepo.deleteOption(AttributeOption(id = optionId, categoryId = categoryId, label = "Buche", displayOrder = 0)) }
        }
    }

    @Test
    fun `deleting an option whose id is a numeric prefix of another option's id is not confused with it`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val categoryId = categoryRepo.insertCategory(AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0))
        // Insert ten options so a real option id of "1" exists alongside "10", "11", etc., and the
        // product only ever references the id-10..19 one — id 1 itself must stay deletable.
        val optionIds = (1..19).map { categoryRepo.insertOption(AttributeOption(categoryId = categoryId, label = "Option $it", displayOrder = it)) }
        val referencedOptionId = optionIds.first { it.toString().startsWith("1") && it.toString().length == 2 }
        productRepo.insert(
            Product(
                name = "Brennholz", unitId = unitId, netPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7,
                attributeValues = mapOf(categoryId to AttributeValue.OptionRef(referencedOptionId)),
            ),
        )
        val unrelatedOptionId = optionIds.first()

        // The unrelated option (id 1) must still be deletable even though "1" is a numeric prefix
        // of the referenced id (e.g. 10-19) — this is exactly the collision the two-pass LIKE
        // (comma- and brace-terminated) check exists to avoid.
        categoryRepo.deleteOption(AttributeOption(id = unrelatedOptionId, categoryId = categoryId, label = "x", displayOrder = 0))
        assertThrows(AttributeOptionInUseException::class.java) {
            runBlocking {
                categoryRepo.deleteOption(AttributeOption(id = referencedOptionId, categoryId = categoryId, label = "x", displayOrder = 0))
            }
        }
    }

    @Test
    fun `deleting a category whose option is used by a product is refused`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val category = AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0)
        val categoryId = categoryRepo.insertCategory(category)
        val optionId = categoryRepo.insertOption(AttributeOption(categoryId = categoryId, label = "Buche", displayOrder = 0))
        productRepo.insert(
            Product(
                name = "Brennholz", unitId = unitId, netPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7,
                attributeValues = mapOf(categoryId to AttributeValue.OptionRef(optionId)),
            ),
        )

        assertThrows(AttributeCategoryInUseException::class.java) {
            runBlocking { categoryRepo.deleteCategory(category.copy(id = categoryId)) }
        }
    }

    @Test
    fun `deleting a category used as a price table axis is refused`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val category = AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0)
        val categoryId = categoryRepo.insertCategory(category)
        priceTableRepo.insert(PriceTable(name = "Brennholzpreise", unitId = unitId, taxRate = TaxRate.REDUCED_7, attributeCategoryIds = listOf(categoryId)))

        assertThrows(AttributeCategoryInUseException::class.java) {
            runBlocking { categoryRepo.deleteCategory(category.copy(id = categoryId)) }
        }
    }

    @Test
    fun `a price table needs between 1 and 3 categories`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        assertThrows(InvalidPriceTableException::class.java) {
            runBlocking { priceTableRepo.insert(PriceTable(name = "Leer", unitId = unitId, taxRate = TaxRate.STANDARD_19, attributeCategoryIds = emptyList())) }
        }

        val fourCategoryIds = (1..4).map {
            categoryRepo.insertCategory(AttributeCategory(name = "Achse $it", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = it))
        }
        assertThrows(InvalidPriceTableException::class.java) {
            runBlocking {
                priceTableRepo.insert(PriceTable(name = "Zu viele Achsen", unitId = unitId, taxRate = TaxRate.STANDARD_19, attributeCategoryIds = fourCategoryIds))
            }
        }
    }

    @Test
    fun `a category cannot belong to two price tables at once`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val categoryId = categoryRepo.insertCategory(AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0))
        priceTableRepo.insert(PriceTable(name = "Erste Tabelle", unitId = unitId, taxRate = TaxRate.REDUCED_7, attributeCategoryIds = listOf(categoryId)))

        assertThrows(InvalidPriceTableException::class.java) {
            runBlocking {
                priceTableRepo.insert(PriceTable(name = "Zweite Tabelle", unitId = unitId, taxRate = TaxRate.STANDARD_19, attributeCategoryIds = listOf(categoryId)))
            }
        }
    }

    @Test
    fun `updating a price table does not conflict with itself`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val categoryId = categoryRepo.insertCategory(AttributeCategory(name = "Holzart", valueType = AttributeValueType.SINGLE_CHOICE, displayOrder = 0))
        val id = priceTableRepo.insert(PriceTable(name = "Tabelle", unitId = unitId, taxRate = TaxRate.REDUCED_7, attributeCategoryIds = listOf(categoryId)))

        priceTableRepo.update(PriceTable(id = id, name = "Umbenannt", unitId = unitId, taxRate = TaxRate.REDUCED_7, attributeCategoryIds = listOf(categoryId)))
    }

    @Test
    fun `deleting a product is never restricted`() = runTest {
        val unitId = unitRepo.insert(UnitOfMeasurement(name = "Ster"))
        val productId = productRepo.insert(Product(name = "Brennholz", unitId = unitId, netPrice = BigDecimal("50.00"), taxRate = TaxRate.REDUCED_7))
        val product = productRepo.getById(productId)!!

        productRepo.delete(product)
        assertTrue(productRepo.getById(productId) == null)
    }
}
