package de.hanseat.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * §3 / §6: the on-device schema. SQLite via Room is this single-device, offline-first app's
 * persistence layer. [exportSchema] is on so future version bumps get a real migration, tested
 * with Room's `MigrationTestHelper` against the exported schema JSON (§6 "data durability over
 * time") rather than relying on destructive fallback.
 */
@Database(
    entities = [
        CustomerEntity::class,
        UnitEntity::class,
        AttributeCategoryEntity::class,
        AttributeOptionEntity::class,
        PriceTableEntity::class,
        ProductEntity::class,
        BusinessProfileEntity::class,
        AppSettingsEntity::class,
        InvoiceTemplateEntity::class,
        InvoiceEntity::class,
        InvoiceLineItemEntity::class,
        PaymentEntity::class,
        OfferEntity::class,
        OfferLineItemEntity::class,
        OrderEntity::class,
        OrderLineItemEntity::class,
        DeliveryNoteEntity::class,
        DeliveryNoteLineItemEntity::class,
        ReminderEntity::class,
        ReceivedInvoiceEntity::class,
        ListPreferenceEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class HanseatDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun unitDao(): UnitDao
    abstract fun attributeCategoryDao(): AttributeCategoryDao
    abstract fun attributeOptionDao(): AttributeOptionDao
    abstract fun priceTableDao(): PriceTableDao
    abstract fun productDao(): ProductDao
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun invoiceTemplateDao(): InvoiceTemplateDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun invoiceLineItemDao(): InvoiceLineItemDao
    abstract fun paymentDao(): PaymentDao
    abstract fun offerDao(): OfferDao
    abstract fun offerLineItemDao(): OfferLineItemDao
    abstract fun orderDao(): OrderDao
    abstract fun orderLineItemDao(): OrderLineItemDao
    abstract fun deliveryNoteDao(): DeliveryNoteDao
    abstract fun deliveryNoteLineItemDao(): DeliveryNoteLineItemDao
    abstract fun reminderDao(): ReminderDao
    abstract fun receivedInvoiceDao(): ReceivedInvoiceDao
    abstract fun listPreferenceDao(): ListPreferenceDao

    companion object {
        const val DATABASE_NAME = "hanseat.db"
    }
}
