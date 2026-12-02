package de.hanseat.core.model

import de.hanseat.core.common.BigDecimalSerializer
import java.math.BigDecimal
import kotlinx.serialization.Serializable

/** §2.2 / §3: a user-manageable unit of measurement (e.g. "Ster", "kg", "Stück", "pauschal"). */
data class UnitOfMeasurement(
    val id: Long = 0,
    val name: String,
)

/** §2.2 / §3: a user-defined axis of product variation (e.g. "Holzart"). */
data class AttributeCategory(
    val id: Long = 0,
    val name: String,
    val valueType: AttributeValueType,
    val displayOrder: Int,
)

/** §2.2 / §3: one selectable value within a SINGLE_CHOICE AttributeCategory. */
data class AttributeOption(
    val id: Long = 0,
    val categoryId: Long,
    val label: String,
    val displayOrder: Int,
)

/**
 * The value a [Product] or [InvoiceLineItem] snapshot holds for one [AttributeCategory].
 * [OptionRef] stores the option's internal id, never its label, so renaming an option is safe
 * (§2.2: "store a product's attribute value as a reference to the option's internal identity,
 * never its label").
 */
@Serializable
sealed interface AttributeValue {
    @Serializable
    data class OptionRef(val optionId: Long) : AttributeValue

    @Serializable
    data class FreeText(val text: String) : AttributeValue

    @Serializable
    data class FreeNumber(@Serializable(with = BigDecimalSerializer::class) val value: BigDecimal) : AttributeValue
}

/**
 * §2.2 / §3: a reusable price-list entry. A product that belongs to a price-matrix grid has one
 * [AttributeValue] per axis category in [attributeValues]; a free-standing product (e.g. a flat
 * delivery fee) has an empty map.
 */
data class Product(
    val id: Long = 0,
    val name: String,
    val unitId: Long,
    val netPrice: BigDecimal,
    val taxRate: TaxRate,
    val attributeValues: Map<Long, AttributeValue> = emptyMap(),
)

/**
 * §2.2 / §3 (v3): groups 1-3 [AttributeCategory] axes into one price grid with a shared unit and
 * tax rate. An attribute category belongs to at most one price table.
 */
data class PriceTable(
    val id: Long = 0,
    val name: String,
    val unitId: Long,
    val taxRate: TaxRate,
    /** Ordered, 1-3 entries; the order defines row/column/card nesting in the grid UI. */
    val attributeCategoryIds: List<Long>,
)
