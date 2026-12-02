package de.hanseat.core.data

import androidx.room.TypeConverter
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.AttributeValue
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.EInvoiceSyntax
import de.hanseat.core.model.FieldPosition
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.InstallmentPlan
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.OrderLineItem
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.ReminderStage
import de.hanseat.core.model.StartPage
import de.hanseat.core.model.TableColumnPosition
import de.hanseat.core.model.TemplateField
import de.hanseat.core.model.TemplateLayoutMode
import de.hanseat.core.model.TemplateTableColumn
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Room type converters. Plain enums store as their name; everything that §3 calls out as "not a
 * real database relationship" (attribute-value maps, template field positions, an order's
 * change-note snapshot, an installment plan) stores as a JSON string via kotlinx.serialization.
 */
class Converters {
    // --- Primitives ---

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun toLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.let(::BigDecimal)

    // --- Enums (stored by name) ---

    @TypeConverter
    fun fromInvoiceStatus(value: InvoiceStatus): String = value.name

    @TypeConverter
    fun toInvoiceStatus(value: String): InvoiceStatus = InvoiceStatus.valueOf(value)

    @TypeConverter
    fun fromPaymentTermsMode(value: PaymentTermsMode): String = value.name

    @TypeConverter
    fun toPaymentTermsMode(value: String): PaymentTermsMode = PaymentTermsMode.valueOf(value)

    @TypeConverter
    fun fromCustomerTaxStatus(value: CustomerTaxStatus): String = value.name

    @TypeConverter
    fun toCustomerTaxStatus(value: String): CustomerTaxStatus = CustomerTaxStatus.valueOf(value)

    @TypeConverter
    fun fromAttributeValueType(value: AttributeValueType): String = value.name

    @TypeConverter
    fun toAttributeValueType(value: String): AttributeValueType = AttributeValueType.valueOf(value)

    @TypeConverter
    fun fromOfferStatus(value: OfferStatus): String = value.name

    @TypeConverter
    fun toOfferStatus(value: String): OfferStatus = OfferStatus.valueOf(value)

    @TypeConverter
    fun fromReminderStage(value: ReminderStage): String = value.name

    @TypeConverter
    fun toReminderStage(value: String): ReminderStage = ReminderStage.valueOf(value)

    @TypeConverter
    fun fromEInvoiceSyntax(value: EInvoiceSyntax): String = value.name

    @TypeConverter
    fun toEInvoiceSyntax(value: String): EInvoiceSyntax = EInvoiceSyntax.valueOf(value)

    @TypeConverter
    fun fromTemplateLayoutMode(value: TemplateLayoutMode): String = value.name

    @TypeConverter
    fun toTemplateLayoutMode(value: String): TemplateLayoutMode = TemplateLayoutMode.valueOf(value)

    @TypeConverter
    fun fromStartPage(value: StartPage): String = value.name

    @TypeConverter
    fun toStartPage(value: String): StartPage = StartPage.valueOf(value)

    @TypeConverter
    fun fromFontOption(value: FontOption): String = value.name

    @TypeConverter
    fun toFontOption(value: String): FontOption = FontOption.valueOf(value)

    // --- JSON-serialized fields ---

    private val attributeValueMapSerializer = MapSerializer(Long.serializer(), AttributeValue.serializer())

    @TypeConverter
    fun fromAttributeValueMap(value: Map<Long, AttributeValue>): String =
        Json.encodeToString(attributeValueMapSerializer, value)

    @TypeConverter
    fun toAttributeValueMap(value: String): Map<Long, AttributeValue> =
        Json.decodeFromString(attributeValueMapSerializer, value)

    private val longListSerializer = ListSerializer(Long.serializer())

    @TypeConverter
    fun fromLongList(value: List<Long>): String = Json.encodeToString(longListSerializer, value)

    @TypeConverter
    fun toLongList(value: String): List<Long> = Json.decodeFromString(longListSerializer, value)

    private val fieldPositionMapSerializer = MapSerializer(TemplateField.serializer(), FieldPosition.serializer())

    @TypeConverter
    fun fromFieldPositionMap(value: Map<TemplateField, FieldPosition>): String =
        Json.encodeToString(fieldPositionMapSerializer, value)

    @TypeConverter
    fun toFieldPositionMap(value: String): Map<TemplateField, FieldPosition> =
        Json.decodeFromString(fieldPositionMapSerializer, value)

    private val tableColumnMapSerializer =
        MapSerializer(TemplateTableColumn.serializer(), TableColumnPosition.serializer())

    @TypeConverter
    fun fromTableColumnMap(value: Map<TemplateTableColumn, TableColumnPosition>): String =
        Json.encodeToString(tableColumnMapSerializer, value)

    @TypeConverter
    fun toTableColumnMap(value: String): Map<TemplateTableColumn, TableColumnPosition> =
        Json.decodeFromString(tableColumnMapSerializer, value)

    @TypeConverter
    fun fromFieldPosition(value: FieldPosition?): String? =
        value?.let { Json.encodeToString(FieldPosition.serializer(), it) }

    @TypeConverter
    fun toFieldPosition(value: String?): FieldPosition? =
        value?.let { Json.decodeFromString(FieldPosition.serializer(), it) }

    private val orderLineItemListSerializer = ListSerializer(OrderLineItem.serializer())

    @TypeConverter
    fun fromOrderLineItemList(value: List<OrderLineItem>?): String? =
        value?.let { Json.encodeToString(orderLineItemListSerializer, it) }

    @TypeConverter
    fun toOrderLineItemList(value: String?): List<OrderLineItem>? =
        value?.let { Json.decodeFromString(orderLineItemListSerializer, it) }

    @TypeConverter
    fun fromInstallmentPlan(value: InstallmentPlan?): String? =
        value?.let { Json.encodeToString(InstallmentPlan.serializer(), it) }

    @TypeConverter
    fun toInstallmentPlan(value: String?): InstallmentPlan? =
        value?.let { Json.decodeFromString(InstallmentPlan.serializer(), it) }
}
