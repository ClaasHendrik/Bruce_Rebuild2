package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.InvalidRetroactiveInvoiceException
import de.hanseat.core.model.Invoice
import de.hanseat.core.model.InvoiceFinalizationException
import de.hanseat.core.model.InvoiceLineItem
import de.hanseat.core.model.InvoiceNotDraftException
import de.hanseat.core.model.InvoiceNotFinalizedException
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.InvoiceWithLineItems
import de.hanseat.core.model.Kleinbetragsrechnung
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.SeriesNumbering
import de.hanseat.core.model.computeInvoiceTotals
import de.hanseat.core.model.isPracticeDataCustomerName
import de.hanseat.core.model.toFrozenSnapshot
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.3: the invoice lifecycle (draft -> finalized -> cancelled). All multi-table writes run in
 * one transaction (§2.3.2: "saving a draft must be atomic"), and every state-changing operation
 * re-reads the authoritative row before acting, per §2.3.1's instruction that the immutability
 * check must hold against the stored record, not a UI-layer guess.
 */
class InvoiceRepository(
    private val db: HanseatDatabase,
    private val invoiceDao: InvoiceDao,
    private val lineItemDao: InvoiceLineItemDao,
    private val paymentDao: PaymentDao,
    private val customerDao: CustomerDao,
    private val businessProfileDao: BusinessProfileDao,
    private val appSettingsDao: AppSettingsDao,
    /** §2.5: null in every existing call site/test that doesn't care; see its own doc comment. */
    private val numberWatermarkStore: NumberSeriesWatermarkStore? = null,
) {
    fun observeAll(): Flow<List<Invoice>> = invoiceDao.observeAll().map { it.map { e -> e.toDomain() } }

    fun observeByCustomer(customerId: Long): Flow<List<Invoice>> =
        invoiceDao.observeByCustomer(customerId).map { it.map { e -> e.toDomain() } }

    fun observeInvoice(invoiceId: Long): Flow<Invoice?> = invoiceDao.observeById(invoiceId).map { it?.toDomain() }

    suspend fun getWithLineItems(invoiceId: Long): InvoiceWithLineItems? {
        val invoice = invoiceDao.getById(invoiceId)?.toDomain() ?: return null
        val lines = lineItemDao.getForInvoice(invoiceId).map { it.toDomain() }
        return InvoiceWithLineItems(invoice, lines)
    }

    /**
     * Atomic per §2.3.2: the header and every line item are written together or not at all. Only
     * the fields a caller is meant to edit this way are written — [Invoice.sourceOrderId] and
     * [Invoice.sourceOfferId] (and every other field saveDraft doesn't expose) always come from
     * the stored row, never from whatever a UI layer's reconstructed [invoice] happens to carry,
     * so editing a draft that came from a confirmed order or converted offer can never silently
     * sever that link.
     */
    suspend fun saveDraft(invoice: Invoice, lineItems: List<InvoiceLineItem>): Long = db.withTransaction {
        val orderedLines = lineItems.mapIndexed { index, line -> line.copy(displayOrder = index) }
        if (invoice.id == 0L) {
            val newId = invoiceDao.insert(invoice.toEntity())
            lineItemDao.insertAll(orderedLines.map { it.copy(invoiceId = newId).toEntity() })
            newId
        } else {
            val existing = invoiceDao.getById(invoice.id) ?: throw IllegalArgumentException("Invoice ${invoice.id} not found")
            if (existing.status != InvoiceStatus.DRAFT) throw InvoiceNotDraftException(invoice.id)
            val updated = existing.copy(
                customerId = invoice.customerId,
                invoiceDate = invoice.invoiceDate,
                dateOfSupply = invoice.dateOfSupply,
                discountPercent = invoice.discountPercent,
                deliveryAddress = invoice.deliveryAddress,
                paymentTermsMode = invoice.paymentTermsMode,
                dueInDays = invoice.dueInDays,
                installmentPlan = invoice.installmentPlan,
                internalNotes = invoice.internalNotes,
                isKleinbetragsrechnung = invoice.isKleinbetragsrechnung,
            )
            invoiceDao.update(updated)
            lineItemDao.deleteAllForInvoice(invoice.id)
            lineItemDao.insertAll(orderedLines.map { it.copy(invoiceId = invoice.id).toEntity() })
            invoice.id
        }
    }

    suspend fun deleteDraft(invoiceId: Long) {
        val existing = invoiceDao.getById(invoiceId) ?: return
        if (existing.status != InvoiceStatus.DRAFT) throw InvoiceNotDraftException(invoiceId)
        invoiceDao.delete(existing)
    }

    /** §2.3.3 / §4.1-4.3: the finalization checklist, numbering, frozen snapshots, and COD payment. */
    suspend fun finalize(invoiceId: Long, today: LocalDate = LocalDate.now()): Invoice = db.withTransaction {
        val entity = invoiceDao.getById(invoiceId) ?: throw IllegalArgumentException("Invoice $invoiceId not found")
        if (entity.status != InvoiceStatus.DRAFT) throw InvoiceNotDraftException(invoiceId)

        val missing = mutableListOf<String>()
        val business = businessProfileDao.get()
        if (business == null || business.companyName.isBlank() || business.street.isBlank() ||
            business.postalCode.isBlank() || business.city.isBlank()
        ) {
            missing += "the business's own name and complete address — enter it under Settings"
        }
        if (business != null && business.taxNumber.isNullOrBlank() && business.vatId.isNullOrBlank()) {
            missing += "the business's tax number or VAT ID — enter at least one under Settings"
        }
        val customerEntity = entity.customerId?.let { customerDao.getById(it) }
        // T9 / § 33 UStDV: a Kleinbetragsrechnung needs no recipient name/address at all.
        if (!entity.isKleinbetragsrechnung) {
            if (customerEntity == null) {
                missing += "a customer for this invoice"
            } else if (customerEntity.street.isBlank() || customerEntity.postalCode.isBlank() || customerEntity.city.isBlank()) {
                missing += "the customer's complete address"
            }
        }

        val lines = lineItemDao.getForInvoice(invoiceId).map { it.toDomain() }
        val totals = computeInvoiceTotals(lines, entity.discountPercent)
        if (entity.isKleinbetragsrechnung && !Kleinbetragsrechnung.isWithinLimit(totals.gross)) {
            missing += "a Kleinbetragsrechnung cannot exceed ${Kleinbetragsrechnung.GROSS_LIMIT}€ gross " +
                "(currently ${totals.gross}€) — uncheck it or reduce the amount"
        }
        if (missing.isNotEmpty()) throw InvoiceFinalizationException(missing)

        var customer = customerEntity
        if (customer != null && customer.customerNumber.isNullOrBlank()) {
            val maxExisting = customerDao.allCustomerNumbers().mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 10000
            customer = customer.copy(customerNumber = (maxExisting + 1).toString())
            customerDao.update(customer)
        }

        val appSettings = appSettingsDao.get() ?: throw IllegalStateException("App settings row missing")
        val year = today.year
        val seriesKey = SeriesNumbering.prefix(null, year, appSettings.deviceSeriesLetter)
        val candidates = invoiceDao.numbersForYearSeries(SeriesNumbering.queryPrefix(null, year))
        // §2.5: fold the persisted watermark in as just another "existing" candidate, so a
        // restored-from-backup database can never cause a lower number to be reissued.
        val watermark = numberWatermarkStore?.highWaterMark(seriesKey)
        val candidatesWithWatermark = if (watermark != null) candidates + (seriesKey + watermark.toString().padStart(3, '0')) else candidates
        val number = SeriesNumbering.nextNumber(null, year, appSettings.deviceSeriesLetter, candidatesWithWatermark)
        numberWatermarkStore?.advance(seriesKey, number.takeLastWhile { it.isDigit() }.toInt())

        val finalized = entity.copy(
            status = InvoiceStatus.FINALIZED,
            number = number,
            invoiceDate = today,
            frozenCustomer = customer?.toDomain()?.toFrozenSnapshot(),
            frozenBusiness = business!!.toDomain().toFrozenSnapshot(),
        )
        invoiceDao.update(finalized)

        if (finalized.paymentTermsMode == PaymentTermsMode.CASH_ON_DELIVERY) {
            paymentDao.insert(PaymentEntity(invoiceId = invoiceId, amount = totals.gross, date = today, note = "Bar bei Lieferung"))
        }

        // §2.3.7: the moment a real (non-practice) invoice is finalized, bulk-deleting practice
        // data is permanently disabled — a one-way lock, never re-enabled even if this invoice is
        // later cancelled or the customer deleted. No customer at all (a Kleinbetragsrechnung may
        // have none) counts as real, same as elsewhere in this app.
        val isPracticeInvoice = customer != null && isPracticeDataCustomerName(customer.name)
        if (!isPracticeInvoice && !appSettings.practiceDataDeletionPermanentlyDisabled) {
            appSettingsDao.update(appSettings.copy(practiceDataDeletionPermanentlyDisabled = true))
        }

        finalized.toDomain()
    }

    /** §2.3.5: a Storno is a new document in the same series, never a deletion. */
    suspend fun cancel(invoiceId: Long, today: LocalDate = LocalDate.now()): Invoice = db.withTransaction {
        val original = invoiceDao.getById(invoiceId) ?: throw IllegalArgumentException("Invoice $invoiceId not found")
        if (original.status != InvoiceStatus.FINALIZED) throw InvoiceNotFinalizedException(invoiceId)

        val appSettings = appSettingsDao.get() ?: throw IllegalStateException("App settings row missing")
        val year = today.year
        val candidates = invoiceDao.numbersForYearSeries(SeriesNumbering.queryPrefix(null, year))
        val stornoNumber = SeriesNumbering.nextNumber(null, year, appSettings.deviceSeriesLetter, candidates)

        val stornoEntity = original.copy(
            id = 0,
            status = InvoiceStatus.CANCELLED,
            number = stornoNumber,
            invoiceDate = today,
            cancelsInvoiceId = original.id,
            sourceOrderId = null,
            sourceOfferId = null,
        )
        val stornoId = invoiceDao.insert(stornoEntity)
        val originalLines = lineItemDao.getForInvoice(invoiceId)
        lineItemDao.insertAll(
            originalLines.map { it.copy(id = 0, invoiceId = stornoId, quantity = it.quantity.negate()) },
        )

        invoiceDao.update(original.copy(status = InvoiceStatus.CANCELLED))

        invoiceDao.getById(stornoId)!!.toDomain()
    }

    /** §2.3.5 / §2.3.6: a one-step way to produce a corrected replacement, minus number/status/payments. */
    suspend fun duplicateAsDraft(invoiceId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val source = invoiceDao.getById(invoiceId) ?: throw IllegalArgumentException("Invoice $invoiceId not found")
        val sourceLines = lineItemDao.getForInvoice(invoiceId)

        val draft = source.copy(
            id = 0,
            status = InvoiceStatus.DRAFT,
            number = null,
            invoiceDate = today,
            frozenCustomer = null,
            frozenBusiness = null,
            cancelsInvoiceId = null,
            isRetroactiveImport = false,
            retroactiveOriginalNumber = null,
            retroactiveGrossTotal = null,
            retroactiveAttachmentPath = null,
            sourceOrderId = null,
            sourceOfferId = null,
        )
        val newId = invoiceDao.insert(draft)
        lineItemDao.insertAll(sourceLines.map { it.copy(id = 0, invoiceId = newId) })
        newId
    }

    /**
     * §2.3.6: records a pre-app invoice directly as a finalized historical entry — no draft
     * stage, no series number of our own ([originalNumber] is the real-world reference instead),
     * and no frozen snapshots, since there's no live customer/business state from back then left
     * to freeze. [markAsPaid] auto-records a single full payment dated [invoiceDate], for the
     * common case of logging an invoice that was already settled.
     */
    suspend fun createRetroactive(
        customerId: Long?,
        invoiceDate: LocalDate,
        originalNumber: String,
        grossTotal: BigDecimal,
        attachmentPath: String?,
        internalNotes: String = "",
        markAsPaid: Boolean = false,
    ): Long = db.withTransaction {
        if (originalNumber.isBlank()) throw InvalidRetroactiveInvoiceException("the original invoice number is required")
        if (grossTotal <= BigDecimal.ZERO) throw InvalidRetroactiveInvoiceException("the gross total must be greater than zero")

        val entity = InvoiceEntity(
            customerId = customerId,
            templateId = null,
            status = InvoiceStatus.FINALIZED,
            number = null,
            invoiceDate = invoiceDate,
            dateOfSupply = invoiceDate,
            discountPercent = BigDecimal.ZERO,
            deliveryAddress = null,
            paymentTermsMode = PaymentTermsMode.IMMEDIATE,
            dueInDays = null,
            installmentPlan = null,
            internalNotes = internalNotes,
            isKleinbetragsrechnung = false,
            frozenCustomer = null,
            frozenBusiness = null,
            cancelsInvoiceId = null,
            isRetroactiveImport = true,
            retroactiveOriginalNumber = originalNumber,
            retroactiveGrossTotal = grossTotal,
            retroactiveAttachmentPath = attachmentPath,
            sourceOrderId = null,
            sourceOfferId = null,
        )
        val id = invoiceDao.insert(entity)
        if (markAsPaid) {
            paymentDao.insert(PaymentEntity(invoiceId = id, amount = grossTotal, date = invoiceDate, note = "Rückwirkend erfasst"))
        }
        id
    }

    /** Only ever removes a retroactive entry — never a real finalized invoice, even if the caller passes its id by mistake. */
    suspend fun deleteRetroactive(invoiceId: Long) {
        val existing = invoiceDao.getById(invoiceId) ?: return
        if (!existing.isRetroactiveImport) throw IllegalArgumentException("Invoice $invoiceId is not a retroactive entry")
        invoiceDao.delete(existing)
    }
}
