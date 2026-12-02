package de.hanseat.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import de.hanseat.core.model.Customer
import de.hanseat.core.model.CustomerTaxStatus
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val street: String,
    val houseNumber: String,
    val postalCode: String,
    val city: String,
    val country: String,
    val email: String?,
    val phone: String?,
    val vatId: String?,
    val taxStatus: CustomerTaxStatus,
    val notes: String,
    val customerNumber: String?,
    val buyerReference: String?,
)

fun CustomerEntity.toDomain(): Customer = Customer(
    id = id,
    name = name,
    street = street,
    houseNumber = houseNumber,
    postalCode = postalCode,
    city = city,
    country = country,
    email = email,
    phone = phone,
    vatId = vatId,
    taxStatus = taxStatus,
    notes = notes,
    customerNumber = customerNumber,
    buyerReference = buyerReference,
)

fun Customer.toEntity(): CustomerEntity = CustomerEntity(
    id = id,
    name = name,
    street = street,
    houseNumber = houseNumber,
    postalCode = postalCode,
    city = city,
    country = country,
    email = email,
    phone = phone,
    vatId = vatId,
    taxStatus = taxStatus,
    notes = notes,
    customerNumber = customerNumber,
    buyerReference = buyerReference,
)

@Dao
interface CustomerDao {
    @Insert
    suspend fun insert(entity: CustomerEntity): Long

    @Update
    suspend fun update(entity: CustomerEntity)

    /**
     * Deleting a customer that still has any invoice referencing it must fail — the real
     * safeguard is the foreign-key constraint on `invoices.customerId` (see [HanseatDatabase]),
     * not this call site; a repository catches the resulting `SQLiteConstraintException` to
     * show a clear message (§3's integrity rule, §2.1).
     */
    @Delete
    suspend fun delete(entity: CustomerEntity)

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT COUNT(*) FROM invoices WHERE customerId = :customerId")
    suspend fun countInvoicesForCustomer(customerId: Long): Int

    @Query("SELECT COUNT(*) FROM customers WHERE customerNumber = :customerNumber AND id != :excludeId")
    suspend fun countWithCustomerNumber(customerNumber: String, excludeId: Long): Int

    @Query("SELECT * FROM customers WHERE id = :customerId")
    fun observeById(customerId: Long): Flow<CustomerEntity?>

    /** §4.5: used to suggest the next customer number (starting at 10001) when one is missing. */
    @Query("SELECT customerNumber FROM customers WHERE customerNumber IS NOT NULL")
    suspend fun allCustomerNumbers(): List<String>

    /** §2.3.7: a one-shot full list for finding which customers match the practice-data name prefix. */
    @Query("SELECT * FROM customers")
    suspend fun getAll(): List<CustomerEntity>

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteById(customerId: Long)
}

