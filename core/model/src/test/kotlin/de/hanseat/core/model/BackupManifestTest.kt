package de.hanseat.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManifestTest {

    @Test
    fun `a manifest round-trips through JSON`() {
        val manifest = BackupManifest(
            formatVersion = BackupManifest.CURRENT_FORMAT_VERSION,
            createdAtEpochSeconds = 1_800_000_000L,
            businessName = "Test GmbH",
            customerCount = 3,
            finalizedInvoiceCount = 12,
            draftInvoiceCount = 2,
            lastInvoiceNumber = "2027-012",
        )

        val reloaded = BackupManifest.fromJson(manifest.toJson())
        assertEquals(manifest, reloaded)
    }

    @Test
    fun `a manifest with no issued invoices yet has a null last invoice number`() {
        val manifest = BackupManifest(
            formatVersion = BackupManifest.CURRENT_FORMAT_VERSION, createdAtEpochSeconds = 0L,
            businessName = "", customerCount = 0, finalizedInvoiceCount = 0, draftInvoiceCount = 0,
            lastInvoiceNumber = null,
        )
        val reloaded = BackupManifest.fromJson(manifest.toJson())
        assertEquals(null, reloaded.lastInvoiceNumber)
    }
}
