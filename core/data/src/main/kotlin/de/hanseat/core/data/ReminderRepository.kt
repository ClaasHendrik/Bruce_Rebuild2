package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.InvoiceNotFinalizedException
import de.hanseat.core.model.InvoiceNotOverdueException
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PaymentStatus
import de.hanseat.core.model.Reminder
import de.hanseat.core.model.ReminderLimitReachedException
import de.hanseat.core.model.ReminderStage
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.derivePaymentStatus
import de.hanseat.core.model.invoiceDueDate
import de.hanseat.core.model.openAmount
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.12: at most three dunning stages per invoice, created strictly in order
 * (Zahlungserinnerung -> 1. Mahnung -> 2. Mahnung), one at a time, and only for an invoice that
 * is currently overdue. [Reminder.fee] and [Reminder.openAmountAsPrinted] are frozen at the
 * moment of creation — a later partial payment must never retroactively change what an
 * already-printed letter shows (Appendix A.15 #69).
 */
class ReminderRepository(
    private val db: HanseatDatabase,
    private val reminderDao: ReminderDao,
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val paymentDao: PaymentDao,
) {
    fun observeForInvoice(invoiceId: Long): Flow<List<Reminder>> =
        reminderDao.observeForInvoice(invoiceId).map { it.map { e -> e.toDomain() } }

    suspend fun getForInvoice(invoiceId: Long): List<Reminder> = reminderDao.getForInvoice(invoiceId).map { it.toDomain() }

    suspend fun create(invoiceId: Long, fee: BigDecimal, newDeadline: LocalDate, today: LocalDate = LocalDate.now()): Reminder =
        db.withTransaction {
            val invoiceEntity = invoiceDao.getById(invoiceId) ?: throw IllegalArgumentException("Invoice $invoiceId not found")
            if (invoiceEntity.status != InvoiceStatus.FINALIZED) throw InvoiceNotFinalizedException(invoiceId)

            val existing = reminderDao.getForInvoice(invoiceId)
            val nextStage = when (existing.size) {
                0 -> ReminderStage.PAYMENT_REMINDER
                1 -> ReminderStage.FIRST_REMINDER
                2 -> ReminderStage.SECOND_REMINDER
                else -> throw ReminderLimitReachedException(invoiceId)
            }

            val invoice = invoiceEntity.toDomain()
            val lines = lineItemDao.getForInvoice(invoiceId).map { it.toDomain() }
            val totals = computeInvoiceTotals(lines, invoice.discountPercent)
            val paidSoFar = paymentDao.getForInvoice(invoiceId).sumOf { it.amount }
            val dueDate = invoiceDueDate(invoice)
            val status = derivePaymentStatus(totals.gross, paidSoFar, dueDate, today)
            if (status != PaymentStatus.OVERDUE) throw InvoiceNotOverdueException(invoiceId)

            val entity = ReminderEntity(
                invoiceId = invoiceId,
                stage = nextStage,
                createdAt = today,
                newDeadline = newDeadline,
                fee = fee,
                openAmountAsPrinted = openAmount(totals.gross, paidSoFar),
            )
            val id = reminderDao.insert(entity)
            entity.copy(id = id).toDomain()
        }

    suspend fun delete(reminder: Reminder) = reminderDao.delete(reminder.toEntity())
}
