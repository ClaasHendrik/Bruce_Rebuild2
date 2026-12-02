package de.hanseat.core.data

import de.hanseat.core.model.Payment
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** §2.3.4: payments are only ever added or removed, never edited in place. */
class PaymentRepository(private val paymentDao: PaymentDao) {

    suspend fun record(invoiceId: Long, amount: BigDecimal, date: LocalDate, note: String?): Long =
        paymentDao.insert(PaymentEntity(invoiceId = invoiceId, amount = amount, date = date, note = note))

    suspend fun remove(payment: Payment) = paymentDao.delete(payment.toEntity())

    suspend fun getForInvoice(invoiceId: Long): List<Payment> = paymentDao.getForInvoice(invoiceId).map { it.toDomain() }

    fun observeForInvoice(invoiceId: Long): Flow<List<Payment>> =
        paymentDao.observeForInvoice(invoiceId).map { entities -> entities.map { it.toDomain() } }
}
