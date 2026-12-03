package de.hanseat.core.data

import androidx.room.withTransaction

/**
 * §2.18: scrubs a (throwaway) copy of the database in place, using [Anonymization]'s field-level
 * rules. The app layer is responsible for ever handing this a COPY, never the live database — see
 * `SupportCopyManager`, which checkpoints and copies the live `.db` file first, opens the copy as
 * its own [HanseatDatabase] instance, calls [anonymizeInPlace] on it, then runs `VACUUM` with
 * `secure_delete` on it before zipping it up.
 */
class AnonymizedExportRepository(private val db: HanseatDatabase) {
    suspend fun anonymizeInPlace() = db.withTransaction {
        val customerDao = db.customerDao()
        customerDao.getAll().sortedBy { it.id }.forEachIndexed { index, customer ->
            customerDao.update(Anonymization.customer(customer, index + 1))
        }

        val invoiceDao = db.invoiceDao()
        invoiceDao.getAll().forEach { invoiceDao.update(Anonymization.invoice(it)) }

        val offerDao = db.offerDao()
        offerDao.getAll().forEach { offerDao.update(Anonymization.offer(it)) }

        val orderDao = db.orderDao()
        orderDao.getAll().forEach { orderDao.update(Anonymization.order(it)) }

        // Payments are otherwise never edited after entry (§2.3.4) — for this one-off, disposable
        // copy, scrubbing a note means delete-and-reinsert rather than adding a production update path.
        val paymentDao = db.paymentDao()
        val payments = paymentDao.getAll()
        payments.forEach { paymentDao.delete(it) }
        payments.forEach { paymentDao.insert(Anonymization.payment(it)) }

        db.businessProfileDao().get()?.let { db.businessProfileDao().update(Anonymization.businessProfile(it)) }
        db.appSettingsDao().get()?.let { db.appSettingsDao().update(Anonymization.appSettings(it)) }

        val templateDao = db.invoiceTemplateDao()
        templateDao.getAll().forEach { templateDao.update(Anonymization.invoiceTemplate(it)) }

        // Third-party data (another business's own invoices to this user) the spec's scrubbing
        // rules don't cover — excluded entirely rather than left raw.
        db.receivedInvoiceDao().deleteAll()
    }
}
