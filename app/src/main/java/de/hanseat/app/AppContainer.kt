package de.hanseat.app

import android.content.Context
import androidx.room.Room
import de.hanseat.app.accountantexport.AccountantExportManager
import de.hanseat.app.backup.BackupManager
import de.hanseat.app.backup.BackupPasswordStore
import de.hanseat.app.backup.SharedPreferencesNumberSeriesWatermarkStore
import de.hanseat.app.backup.SupportCopyManager
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.core.data.AccountantExportRepository
import de.hanseat.core.data.AttributeCategoryRepository
import de.hanseat.core.data.BackupRepository
import de.hanseat.core.data.CustomerHistoryRepository
import de.hanseat.core.data.CustomerRepository
import de.hanseat.core.data.HanseatDatabase
import de.hanseat.core.data.DeliveryNoteRepository
import de.hanseat.core.data.HomeRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.data.InvoiceTemplateRepository
import de.hanseat.core.data.KleinunternehmerStatusRepository
import de.hanseat.core.data.ListPreferenceRepository
import de.hanseat.core.data.NumberSeriesWatermarkStore
import de.hanseat.core.data.OfferRepository
import de.hanseat.core.data.OrderRepository
import de.hanseat.core.data.PaymentRepository
import de.hanseat.core.data.PracticeDataRepository
import de.hanseat.core.data.PriceTableRepository
import de.hanseat.core.data.ProductRepository
import de.hanseat.core.data.ReceivedInvoiceRepository
import de.hanseat.core.data.ReminderRepository
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.data.UnitRepository
import java.io.File
import kotlinx.coroutines.runBlocking

/**
 * Hand-rolled dependency container (no Hilt yet — kept out while the AGP/Kotlin toolchain was
 * already in flux during initial scaffolding; revisit if manual wiring becomes painful).
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    private val database: HanseatDatabase = Room.databaseBuilder(
        appContext,
        HanseatDatabase::class.java,
        HanseatDatabase.DATABASE_NAME,
    ).build()

    val exportLogWriter: ExportLogWriter by lazy { ExportLogWriter(context.applicationContext) }

    val numberSeriesWatermarkStore: NumberSeriesWatermarkStore by lazy {
        SharedPreferencesNumberSeriesWatermarkStore(context.applicationContext)
    }

    val customerRepository: CustomerRepository by lazy { CustomerRepository(database.customerDao()) }

    val customerHistoryRepository: CustomerHistoryRepository by lazy {
        CustomerHistoryRepository(database.invoiceDao(), database.invoiceLineItemDao(), database.paymentDao())
    }

    val invoiceRepository: InvoiceRepository by lazy {
        InvoiceRepository(
            database, database.invoiceDao(), database.invoiceLineItemDao(), database.paymentDao(),
            database.customerDao(), database.businessProfileDao(), database.appSettingsDao(),
            numberSeriesWatermarkStore,
        )
    }

    val backupRepository: BackupRepository by lazy {
        BackupRepository(database.invoiceDao(), database.customerDao(), database.businessProfileDao())
    }

    val backupManager: BackupManager by lazy { BackupManager(appContext, this, exportLogWriter) }

    val backupPasswordStore: BackupPasswordStore by lazy { BackupPasswordStore(appContext) }

    val supportCopyManager: SupportCopyManager by lazy { SupportCopyManager(appContext, this, exportLogWriter) }

    val accountantExportRepository: AccountantExportRepository by lazy {
        AccountantExportRepository(
            database.invoiceDao(), database.invoiceLineItemDao(), database.paymentDao(), database.customerDao(),
            database.businessProfileDao(), receivedInvoiceRepository,
        )
    }

    val accountantExportManager: AccountantExportManager by lazy {
        AccountantExportManager(appContext, accountantExportRepository, invoiceRepository, invoiceTemplateRepository, exportLogWriter)
    }

    /** §2.5: the raw SQLite file a backup copies/restores — only `BackupManager` should touch this. */
    fun databaseFile(): File = appContext.getDatabasePath(HanseatDatabase.DATABASE_NAME)

    /** §2.5: forces pending WAL-journal writes into the main file so copying it yields a complete snapshot. */
    suspend fun checkpointDatabase() {
        database.openHelper.writableDatabase.execSQL("PRAGMA wal_checkpoint(FULL)")
    }

    /** §2.5: must be called before the database file is replaced by a restore. */
    fun closeDatabaseForRestore() = database.close()

    val paymentRepository: PaymentRepository by lazy { PaymentRepository(database.paymentDao()) }

    val reminderRepository: ReminderRepository by lazy {
        ReminderRepository(database, database.reminderDao(), database.invoiceDao(), database.invoiceLineItemDao(), database.paymentDao())
    }

    val receivedInvoiceRepository: ReceivedInvoiceRepository by lazy { ReceivedInvoiceRepository(database.receivedInvoiceDao()) }

    val invoiceTemplateRepository: InvoiceTemplateRepository by lazy { InvoiceTemplateRepository(database.invoiceTemplateDao()) }

    val unitRepository: UnitRepository by lazy { UnitRepository(database.unitDao()) }

    val attributeCategoryRepository: AttributeCategoryRepository by lazy {
        AttributeCategoryRepository(database.attributeCategoryDao(), database.attributeOptionDao(), database.priceTableDao())
    }

    val productRepository: ProductRepository by lazy { ProductRepository(database.productDao()) }

    val priceTableRepository: PriceTableRepository by lazy { PriceTableRepository(database.priceTableDao()) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(database.businessProfileDao(), database.appSettingsDao()) }

    val listPreferenceRepository: ListPreferenceRepository by lazy { ListPreferenceRepository(database.listPreferenceDao()) }

    val kleinunternehmerStatusRepository: KleinunternehmerStatusRepository by lazy {
        KleinunternehmerStatusRepository(database.invoiceDao(), database.invoiceLineItemDao(), database.customerDao())
    }

    val homeRepository: HomeRepository by lazy {
        HomeRepository(
            database.invoiceDao(), database.invoiceLineItemDao(), database.paymentDao(), database.customerDao(),
            database.offerDao(), database.orderDao(), database.reminderDao(), database.businessProfileDao(),
            database.appSettingsDao(),
        )
    }

    val practiceDataRepository: PracticeDataRepository by lazy {
        PracticeDataRepository(
            database, database.customerDao(), database.invoiceDao(), database.invoiceLineItemDao(), database.offerDao(),
            database.orderDao(), database.deliveryNoteDao(), database.appSettingsDao(),
        )
    }

    val offerRepository: OfferRepository by lazy {
        OfferRepository(
            database, database.offerDao(), database.offerLineItemDao(), database.businessProfileDao(),
            database.appSettingsDao(), database.invoiceDao(), database.invoiceLineItemDao(),
        )
    }

    val orderRepository: OrderRepository by lazy {
        OrderRepository(
            database, database.orderDao(), database.orderLineItemDao(), database.businessProfileDao(),
            database.invoiceDao(), database.invoiceLineItemDao(),
        )
    }

    val deliveryNoteRepository: DeliveryNoteRepository by lazy {
        DeliveryNoteRepository(database, database.deliveryNoteDao(), database.deliveryNoteLineItemDao(), database.orderLineItemDao())
    }

    init {
        // The business-profile and app-settings tables are always exactly one row (§2.6); the
        // finalization checklist in InvoiceRepository reads them unconditionally, so that row
        // must exist before any invoice can be finalized.
        runBlocking {
            database.businessProfileDao().ensureRowExists()
            database.appSettingsDao().ensureRowExists()
        }
    }
}
