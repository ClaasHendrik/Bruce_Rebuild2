package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.Offer
import de.hanseat.core.model.OfferLineItem
import de.hanseat.core.model.OfferNotAcceptedException
import de.hanseat.core.model.OfferNotDecidableException
import de.hanseat.core.model.OfferNotDraftException
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.OfferWithLineItems
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.SeriesNumbering
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.10: the offer lifecycle (draft -> finished -> accepted/rejected, with an idempotent
 * conversion to an invoice draft once accepted). Mirrors [InvoiceRepository]'s shape: atomic
 * multi-table writes, and every state-changing operation re-reads the authoritative row first.
 */
class OfferRepository(
    private val db: HanseatDatabase,
    private val offerDao: OfferDao,
    private val lineItemDao: OfferLineItemDao,
    private val businessProfileDao: BusinessProfileDao,
    private val appSettingsDao: AppSettingsDao,
    private val invoiceDao: InvoiceDao,
    private val invoiceLineItemDao: InvoiceLineItemDao,
) {
    companion object {
        private const val SERIES_TAG = "AN"
    }

    fun observeAll(): Flow<List<Offer>> = offerDao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun getWithLineItems(offerId: Long): OfferWithLineItems? {
        val offer = offerDao.getById(offerId)?.toDomain() ?: return null
        val lines = lineItemDao.getForOffer(offerId).map { it.toDomain() }
        return OfferWithLineItems(offer, lines)
    }

    /** Atomic per the same §2.3.2 reasoning invoices use: header and lines together or not at all. */
    suspend fun saveDraft(offer: Offer, lineItems: List<OfferLineItem>): Long = db.withTransaction {
        val orderedLines = lineItems.mapIndexed { index, line -> line.copy(displayOrder = index) }
        if (offer.id == 0L) {
            val newId = offerDao.insert(offer.toEntity())
            lineItemDao.insertAll(orderedLines.map { it.copy(offerId = newId).toEntity() })
            newId
        } else {
            val existing = offerDao.getById(offer.id) ?: throw IllegalArgumentException("Offer ${offer.id} not found")
            if (existing.status != OfferStatus.DRAFT) throw OfferNotDraftException(offer.id)
            offerDao.update(offer.toEntity())
            lineItemDao.deleteAllForOffer(offer.id)
            lineItemDao.insertAll(orderedLines.map { it.copy(offerId = offer.id).toEntity() })
            offer.id
        }
    }

    suspend fun deleteDraft(offerId: Long) {
        val existing = offerDao.getById(offerId) ?: return
        if (existing.status != OfferStatus.DRAFT) throw OfferNotDraftException(offerId)
        offerDao.delete(existing)
    }

    /**
     * §2.10 / A.14 #61: assigns the AN-YYYY-NNN number and sets validity on [today]. A draft that
     * already carries its own intended `validUntil` (set by the user before finishing, as an
     * `offerDate` -> `validUntil` span) keeps that same span shifted onto the finish date, rather
     * than always applying the business-wide default from scratch — e.g. a draft dated 01.03,
     * valid until 31.03 (a 30-day span), finished on 05.03 becomes valid until 04.04, not
     * 05.03 + the default. Only a draft with no intended `validUntil` of its own falls back to
     * the business default.
     */
    suspend fun finish(offerId: Long, today: LocalDate = LocalDate.now()): Offer = db.withTransaction {
        val entity = offerDao.getById(offerId) ?: throw IllegalArgumentException("Offer $offerId not found")
        if (entity.status != OfferStatus.DRAFT) throw OfferNotDraftException(offerId)

        val business = businessProfileDao.get() ?: throw IllegalStateException("Business profile row missing")
        val appSettings = appSettingsDao.get() ?: throw IllegalStateException("App settings row missing")
        val year = today.year
        val candidates = offerDao.numbersForYearSeries(SeriesNumbering.queryPrefix(SERIES_TAG, year))
        val number = SeriesNumbering.nextNumber(SERIES_TAG, year, appSettings.deviceSeriesLetter, candidates)

        val validityDays = entity.validUntil?.let { ChronoUnit.DAYS.between(entity.offerDate, it) }
            ?: business.offerDefaultValidityDays.toLong()

        val finished = entity.copy(
            status = OfferStatus.FINISHED,
            number = number,
            offerDate = today,
            validUntil = today.plusDays(validityDays),
        )
        offerDao.update(finished)
        finished.toDomain()
    }

    /** §2.10: a terminal decision — only a finished offer can be accepted, and never un-accepted. */
    suspend fun accept(offerId: Long): Offer = decide(offerId, OfferStatus.ACCEPTED)

    /** §2.10: a terminal decision — only a finished offer can be rejected, and never un-rejected. */
    suspend fun reject(offerId: Long): Offer = decide(offerId, OfferStatus.REJECTED)

    private suspend fun decide(offerId: Long, newStatus: OfferStatus): Offer = db.withTransaction {
        val entity = offerDao.getById(offerId) ?: throw IllegalArgumentException("Offer $offerId not found")
        if (entity.status != OfferStatus.FINISHED) throw OfferNotDecidableException(offerId)
        val updated = entity.copy(status = newStatus)
        offerDao.update(updated)
        updated.toDomain()
    }

    /** §2.10: idempotent — converting an already-converted offer just returns that same invoice id. */
    suspend fun convertToInvoice(offerId: Long, today: LocalDate = LocalDate.now()): Long = db.withTransaction {
        val entity = offerDao.getById(offerId) ?: throw IllegalArgumentException("Offer $offerId not found")
        val existingInvoiceId = entity.convertedToInvoiceId

        if (existingInvoiceId != null) {
            existingInvoiceId
        } else {
            if (entity.status != OfferStatus.ACCEPTED) throw OfferNotAcceptedException(offerId)

            val business = businessProfileDao.get()
            val offerLines = lineItemDao.getForOffer(offerId)
            val draftInvoice = InvoiceEntity(
                customerId = entity.customerId,
                templateId = null,
                status = InvoiceStatus.DRAFT,
                number = null,
                invoiceDate = today,
                dateOfSupply = today,
                discountPercent = BigDecimal.ZERO,
                deliveryAddress = entity.deliveryAddress,
                paymentTermsMode = business?.defaultPaymentTermsMode ?: PaymentTermsMode.DUE_IN_DAYS,
                dueInDays = business?.defaultDueDays ?: 14,
                installmentPlan = null,
                internalNotes = entity.internalNotes,
                isKleinbetragsrechnung = false,
                frozenCustomer = null,
                frozenBusiness = null,
                cancelsInvoiceId = null,
                isRetroactiveImport = false,
                retroactiveOriginalNumber = null,
                retroactiveGrossTotal = null,
                retroactiveAttachmentPath = null,
                sourceOrderId = null,
                sourceOfferId = entity.id,
            )
            val invoiceId = invoiceDao.insert(draftInvoice)
            invoiceLineItemDao.insertAll(
                offerLines.mapIndexed { index, line -> line.toInvoiceLineItemEntity(invoiceId, index) },
            )
            offerDao.update(entity.copy(convertedToInvoiceId = invoiceId))
            invoiceId
        }
    }

    private fun OfferLineItemEntity.toInvoiceLineItemEntity(invoiceId: Long, index: Int) = InvoiceLineItemEntity(
        invoiceId = invoiceId,
        displayOrder = index,
        description = description,
        quantity = quantity,
        unitLabel = unitLabel,
        netUnitPrice = netUnitPrice,
        taxRate = taxRate,
        sourceProductId = sourceProductId,
        attributeValueSnapshot = attributeValueSnapshot,
    )
}
