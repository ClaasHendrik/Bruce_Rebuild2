package de.hanseat.core.data

import de.hanseat.core.model.BackupManifest
import de.hanseat.core.model.BackupRestoreComparison
import de.hanseat.core.model.InvoiceStatus
import java.time.Instant

/**
 * §2.5: gathers the "key facts" that go into a backup's human-readable manifest, and lets a
 * restore screen compare them against a candidate backup before replacing anything. The actual
 * backup file (the raw database file plus attachments, encrypted or not) is assembled at the app
 * layer, where file and Keystore access live — see `BackupManager`.
 */
class BackupRepository(
    private val invoiceDao: InvoiceDao,
    private val customerDao: CustomerDao,
    private val businessProfileDao: BusinessProfileDao,
) {
    suspend fun currentManifest(now: Instant = Instant.now()): BackupManifest {
        val invoices = invoiceDao.getAll()
        val finalized = invoices.filter { it.status == InvoiceStatus.FINALIZED }
        val lastNumber = finalized.mapNotNull { it.number }.maxByOrNull { it }
        return BackupManifest(
            formatVersion = BackupManifest.CURRENT_FORMAT_VERSION,
            createdAtEpochSeconds = now.epochSecond,
            businessName = businessProfileDao.get()?.companyName.orEmpty(),
            customerCount = customerDao.getAll().size,
            finalizedInvoiceCount = finalized.size,
            draftInvoiceCount = invoices.count { it.status == InvoiceStatus.DRAFT },
            lastInvoiceNumber = lastNumber,
        )
    }

    suspend fun compareToCurrent(backupManifest: BackupManifest): BackupRestoreComparison {
        val current = currentManifest()
        return BackupRestoreComparison(
            currentFinalizedInvoiceCount = current.finalizedInvoiceCount,
            backupFinalizedInvoiceCount = backupManifest.finalizedInvoiceCount,
            currentCustomerCount = current.customerCount,
            backupCustomerCount = backupManifest.customerCount,
        )
    }
}
