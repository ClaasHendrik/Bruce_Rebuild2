package de.hanseat.core.model

/**
 * §2.5: "before replacing anything, show the user what's in the backup ... versus what's
 * currently on the device, and warn clearly if the device currently holds more finalized
 * invoices than the backup does (which would be lost)."
 */
data class BackupRestoreComparison(
    val currentFinalizedInvoiceCount: Int,
    val backupFinalizedInvoiceCount: Int,
    val currentCustomerCount: Int,
    val backupCustomerCount: Int,
) {
    val wouldLoseFinalizedInvoices: Boolean get() = currentFinalizedInvoiceCount > backupFinalizedInvoiceCount
}
