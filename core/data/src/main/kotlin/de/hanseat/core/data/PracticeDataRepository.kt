package de.hanseat.core.data

import androidx.room.withTransaction
import de.hanseat.core.model.CustomerTaxStatus
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PRACTICE_DATA_NAME_PREFIX
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.PracticeDataDeletionLockedException
import de.hanseat.core.model.TaxRate
import de.hanseat.core.model.isPracticeDataCustomerName
import java.math.BigDecimal
import java.time.LocalDate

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
    private val invoiceLineItemDao: InvoiceLineItemDao,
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

    /**
     * §2.8 / §2.18: "'Beispieldaten laden' adds three TEST customers and two draft invoices, so
     * a new user can try every function" — all under the reserved prefix so they wipe exactly
     * like any other practice data later. Drafts only, never finalized: finalizing requires the
     * business's own address (§2.3.3), which an empty install hasn't filled in yet.
     */
    suspend fun loadSampleData(today: LocalDate = LocalDate.now()): Unit = db.withTransaction {
        val businessCustomerId = customerDao.insert(
            CustomerEntity(
                name = "${PRACTICE_DATA_NAME_PREFIX}Beispielkunde GmbH", street = "Musterstraße", houseNumber = "12",
                postalCode = "20095", city = "Hamburg", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
            ),
        )
        val privateCustomerId = customerDao.insert(
            CustomerEntity(
                name = "${PRACTICE_DATA_NAME_PREFIX}Anna Beispiel", street = "Beispielweg", houseNumber = "4",
                postalCode = "10115", city = "Berlin", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_PRIVATE_INDIVIDUAL, notes = "", customerNumber = null, buyerReference = null,
            ),
        )
        customerDao.insert(
            CustomerEntity(
                name = "${PRACTICE_DATA_NAME_PREFIX}Beispiel & Söhne KG", street = "Teststraße", houseNumber = "7",
                postalCode = "80331", city = "München", country = "DE", email = null, phone = null, vatId = null,
                taxStatus = CustomerTaxStatus.DOMESTIC_BUSINESS, notes = "", customerNumber = null, buyerReference = null,
            ),
        )

        insertSampleDraftInvoice(
            customerId = businessCustomerId, today = today,
            description = "Beispiel-Leistung", netUnitPrice = BigDecimal("100.00"),
        )
        insertSampleDraftInvoice(
            customerId = privateCustomerId, today = today,
            description = "Beispiel-Material", netUnitPrice = BigDecimal("42.50"),
        )
    }

    private suspend fun insertSampleDraftInvoice(customerId: Long, today: LocalDate, description: String, netUnitPrice: BigDecimal) {
        val invoiceId = invoiceDao.insert(
            InvoiceEntity(
                customerId = customerId, templateId = null, status = InvoiceStatus.DRAFT, number = null,
                invoiceDate = today, dateOfSupply = today, discountPercent = BigDecimal.ZERO, deliveryAddress = null,
                paymentTermsMode = PaymentTermsMode.DUE_IN_DAYS, dueInDays = 14, installmentPlan = null,
                internalNotes = "Beispiel-Entwurf — zum Ausprobieren", isKleinbetragsrechnung = false,
                frozenCustomer = null, frozenBusiness = null, cancelsInvoiceId = null, isRetroactiveImport = false,
                retroactiveOriginalNumber = null, retroactiveGrossTotal = null, retroactiveAttachmentPath = null,
                sourceOrderId = null, sourceOfferId = null,
            ),
        )
        invoiceLineItemDao.insertAll(
            listOf(
                InvoiceLineItemEntity(
                    invoiceId = invoiceId, displayOrder = 0, description = description, quantity = BigDecimal.ONE,
                    unitLabel = "pauschal", netUnitPrice = netUnitPrice, taxRate = TaxRate.STANDARD_19,
                    sourceProductId = null, attributeValueSnapshot = emptyMap(),
                ),
            ),
        )
    }
}
