package de.hanseat.core.data

import android.database.sqlite.SQLiteConstraintException
import de.hanseat.core.common.Validation
import de.hanseat.core.model.Customer
import de.hanseat.core.model.CustomerHasInvoicesException
import de.hanseat.core.model.DuplicateCustomerNumberException
import de.hanseat.core.model.InvalidPostalCodeException
import de.hanseat.core.model.InvalidVatIdException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.1: customer CRUD plus the two data-layer safeguards the spec calls out explicitly —
 * duplicate customer numbers and deleting a customer that still has invoices — and the T10
 * anonymisation action.
 */
class CustomerRepository(private val dao: CustomerDao) {

    suspend fun insert(customer: Customer): Long {
        validateHard(customer)
        return dao.insert(customer.toEntity())
    }

    suspend fun update(customer: Customer) {
        validateHard(customer, excludeId = customer.id)
        dao.update(customer.toEntity())
    }

    /**
     * The real safeguard is the foreign-key constraint on `invoices.customerId` (§3); this just
     * turns the resulting [SQLiteConstraintException] into a domain exception with a clear count,
     * instead of letting a platform exception escape to the UI.
     */
    suspend fun delete(customer: Customer) {
        try {
            dao.delete(customer.toEntity())
        } catch (e: SQLiteConstraintException) {
            throw CustomerHasInvoicesException(dao.countInvoicesForCustomer(customer.id))
        }
    }

    /** §2.3.7 / T10: clears exactly email, phone and notes — nothing else, per the spec's own wording. */
    suspend fun anonymize(customer: Customer) {
        dao.update(customer.copy(email = null, phone = null, notes = "").toEntity())
    }

    suspend fun getById(id: Long): Customer? = dao.getById(id)?.toDomain()

    fun observeById(id: Long): Flow<Customer?> = dao.observeById(id).map { it?.toDomain() }

    fun observeAll(): Flow<List<Customer>> = dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun countInvoices(customerId: Long): Int = dao.countInvoicesForCustomer(customerId)

    private suspend fun validateHard(customer: Customer, excludeId: Long = 0) {
        if (customer.postalCode.isNotBlank() && !Validation.isValidPostalCodeFormat(customer.postalCode, customer.country)) {
            throw InvalidPostalCodeException(customer.postalCode, customer.country)
        }
        customer.vatId?.takeIf { it.isNotBlank() }?.let {
            if (!Validation.isValidVatIdFormat(it)) throw InvalidVatIdException(it)
        }
        customer.customerNumber?.takeIf { it.isNotBlank() }?.let {
            if (dao.countWithCustomerNumber(it, excludeId) > 0) throw DuplicateCustomerNumberException(it)
        }
    }
}
