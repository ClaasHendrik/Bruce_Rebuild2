package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.PracticeDataDeletionLockedException
import de.hanseat.core.model.isPracticeDataCustomerName

/**
 * §2.3.7: bulk-deletes every customer whose name carries the reserved practice-data prefix,
 * along with everything that belongs to them — permanently refused once a real invoice has been
 * finalized (see [InvoiceRepository.finalize]'s one-way lock). Deletes in the order each table's
 * foreign keys require: a customer's delivery notes first (no cascade from their order), then
 * their orders/offers/invoices (each cascades its own line items/payments/reminders), and only
 * then the customer itself, which `invoices.customerId`'s RESTRICT would otherwise block.
 */
class PracticeDataRepository(
    private val db: HanseatDatabase,
    private val customerDao: CustomerDao,
    private val invoiceDao: InvoiceDao,
    private val offerDao: OfferDao,
    private val orderDao: OrderDao,
    private val deliveryNoteDao: DeliveryNoteDao,
    private val appSettingsDao: AppSettingsDao,
) {
    suspend fun isDeletionLocked(): Boolean = appSettingsDao.get()?.practiceDataDeletionPermanentlyDisabled ?: false

    suspend fun countPracticeCustomers(): Int = customerDao.getAll().count { isPracticeDataCustomerName(it.name) }

    /** Returns the number of practice customers removed. */
    suspend fun wipeAllPracticeData(): Int = db.withTransaction {
        if (isDeletionLocked()) throw PracticeDataDeletionLockedException()

        val practiceCustomers = customerDao.getAll().filter { isPracticeDataCustomerName(it.name) }
        practiceCustomers.forEach { customer ->
            orderDao.idsForCustomer(customer.id).forEach { orderId -> deliveryNoteDao.deleteAllForOrder(orderId) }
            orderDao.deleteAllForCustomer(customer.id)
            offerDao.deleteAllForCustomer(customer.id)
            invoiceDao.deleteAllForCustomer(customer.id)
            customerDao.deleteById(customer.id)
        }
        practiceCustomers.size
    }
}
