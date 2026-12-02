package de.hanseat.core.data

import de.hanseat.core.model.EInvoiceParser
import de.hanseat.core.model.ReceivedInvoice
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * §2.14: receiving is parsing plus bookkeeping — the actual file bytes at [ReceivedInvoice.sourceFileName]
 * are written by the app layer (which has an Android `Context` to write into private storage;
 * core:data deliberately doesn't), this repository only parses an e-invoice's metadata and
 * persists the resulting list row.
 */
class ReceivedInvoiceRepository(private val dao: ReceivedInvoiceDao) {

    fun observeAll(): Flow<List<ReceivedInvoice>> = dao.observeAll().map { it.map { e -> e.toDomain() } }

    suspend fun inRange(from: LocalDate, to: LocalDate): List<ReceivedInvoice> = dao.inRange(from, to).map { it.toDomain() }

    /** §A.17 #85: a duplicate (same seller, number and date) returns the already-stored invoice instead. */
    suspend fun import(xmlBytes: ByteArray, sourceFileName: String): ReceivedInvoice {
        val parsed = EInvoiceParser.parse(xmlBytes)
        val existing = dao.findDuplicate(parsed.sellerName, parsed.number, parsed.issueDate)
        if (existing != null) return existing.toDomain()

        val entity = ReceivedInvoiceEntity(
            sellerName = parsed.sellerName,
            number = parsed.number,
            issueDate = parsed.issueDate,
            dueDate = parsed.dueDate,
            total = parsed.total,
            currency = parsed.currency,
            syntax = parsed.syntax,
            sourceFileName = sourceFileName,
            isCreditNote = parsed.isCreditNote,
            isPaid = false,
        )
        val id = dao.insert(entity)
        return entity.copy(id = id).toDomain()
    }

    suspend fun setPaid(receivedInvoice: ReceivedInvoice, isPaid: Boolean) =
        dao.update(receivedInvoice.copy(isPaid = isPaid).toEntity())

    suspend fun delete(receivedInvoice: ReceivedInvoice) = dao.delete(receivedInvoice.toEntity())
}
