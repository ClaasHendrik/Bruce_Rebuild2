package de.hanseat.core.data

import de.hanseat.core.model.CustomerHistory
import de.hanseat.core.model.CustomerInvoiceWithPayments
import de.hanseat.core.model.customerHistory
import java.time.LocalDate

/** §2.1: assembles one customer's invoice-and-payment history. A one-shot read, like the other dashboard-style aggregations in this app (see [HomeRepository]). */
class CustomerHistoryRepository(
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val paymentDao: PaymentDao,
) {
    suspend fun forCustomer(customerId: Long, today: LocalDate = LocalDate.now()): CustomerHistory {
        val entries = invoiceDao.getByCustomer(customerId).map { entity ->
            CustomerInvoiceWithPayments(
                invoice = entity.toDomain(),
                lineItems = lineItemDao.getForInvoice(entity.id).map { it.toDomain() },
                payments = paymentDao.getForInvoice(entity.id).map { it.toDomain() },
            )
        }
        return customerHistory(entries, today)
    }
}
