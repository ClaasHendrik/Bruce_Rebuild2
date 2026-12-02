package de.hanseat.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.TaxRate
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProductDaoTest {
    private lateinit var db: HanseatDatabase

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), HanseatDatabase::class.java)
            .build()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun `a product's attribute-value map round-trips through its JSON column exactly`() = runTest {
        val unitId = db.unitDao().insert(UnitEntity(name = "Ster"))
        val categoryId = db.attributeCategoryDao().insert(
            AttributeCategoryEntity(name = "Holzart", valueType = de.hanseat.core.model.AttributeValueType.SINGLE_CHOICE, displayOrder = 0),
        )
        val optionId = db.attributeOptionDao().insert(AttributeOptionEntity(categoryId = categoryId, label = "Buche", displayOrder = 0))

        val product = ProductEntity(
            name = "Brennholz Buche",
            unitId = unitId,
            // A half-cent value on purpose: §4.12 requires exact decimal arithmetic, never a
            // binary float, so this must survive the JSON round-trip bit-for-bit.
            netPrice = BigDecimal("89.995"),
            taxRate = TaxRate.REDUCED_7,
            attributeValues = mapOf(
                categoryId to AttributeValue.OptionRef(optionId),
            ),
        )
        val productId = db.productDao().insert(product)

        val loaded = db.productDao().getById(productId)!!

        assertEquals(BigDecimal("89.995"), loaded.netPrice)
        assertEquals(mapOf(categoryId to AttributeValue.OptionRef(optionId)), loaded.attributeValues)
    }

    @Test
    fun `free-number attribute values preserve exact decimal precision`() = runTest {
        val unitId = db.unitDao().insert(UnitEntity(name = "kg"))
        val categoryId = db.attributeCategoryDao().insert(
            AttributeCategoryEntity(name = "Gewicht", valueType = de.hanseat.core.model.AttributeValueType.FREE_NUMBER, displayOrder = 0),
        )

        val product = ProductEntity(
            name = "Sonderposten",
            unitId = unitId,
            netPrice = BigDecimal("10.00"),
            taxRate = TaxRate.STANDARD_19,
            attributeValues = mapOf(categoryId to AttributeValue.FreeNumber(BigDecimal("2.750"))),
        )
        val productId = db.productDao().insert(product)

        val loaded = db.productDao().getById(productId)!!

        val value = loaded.attributeValues.getValue(categoryId) as AttributeValue.FreeNumber
        assertEquals(BigDecimal("2.750"), value.value)
    }
}
