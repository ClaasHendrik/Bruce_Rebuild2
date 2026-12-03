package de.hanseat.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreComparisonTest {

    @Test
    fun `restoring an older backup with fewer finalized invoices warns that they would be lost`() {
        val comparison = BackupRestoreComparison(
            currentFinalizedInvoiceCount = 10, backupFinalizedInvoiceCount = 7,
            currentCustomerCount = 5, backupCustomerCount = 5,
        )
        assertTrue(comparison.wouldLoseFinalizedInvoices)
    }

    @Test
    fun `restoring a backup with at least as many finalized invoices does not warn`() {
        val comparison = BackupRestoreComparison(
            currentFinalizedInvoiceCount = 7, backupFinalizedInvoiceCount = 7,
            currentCustomerCount = 5, backupCustomerCount = 5,
        )
        assertFalse(comparison.wouldLoseFinalizedInvoices)
    }
}
