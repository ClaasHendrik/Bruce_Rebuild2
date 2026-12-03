package de.hanseat.app.accountantexport

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.app.pdf.InvoicePdfRenderer
import de.hanseat.core.data.AccountantExportRepository
import de.hanseat.core.data.InvoiceRepository
import de.hanseat.core.data.InvoiceTemplateRepository
import de.hanseat.core.model.AccountantExportCsv
import de.hanseat.core.model.InvoicePdfLayout
import de.hanseat.core.model.SafeZip
import de.hanseat.core.model.computeInvoiceTotals
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * §2.7: assembles the accountant/tax-advisor export ZIP for a chosen period. The CSV text and
 * what-to-include decisions come from [AccountantExportRepository]/[AccountantExportCsv] (both
 * pure/tested); this class does the Android-only parts — rendering each included invoice's PDF
 * (reusing the same [InvoicePdfLayout]/[InvoicePdfRenderer] pair the invoice screen uses) and
 * copying stored attachment/received-invoice files, same as `PdfFileSharing`/`BackupManager`.
 */
class AccountantExportManager(
    private val context: Context,
    private val exportRepository: AccountantExportRepository,
    private val invoiceRepository: InvoiceRepository,
    private val templateRepository: InvoiceTemplateRepository,
    private val exportLogWriter: ExportLogWriter,
) {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    suspend fun buildZip(from: LocalDate, to: LocalDate): ByteArray {
        val data = exportRepository.gather(from, to)
        val template = templateRepository.getOrCreateDefault()

        val entries = mutableMapOf<String, ByteArray>()
        entries["Rechnungen.csv"] = AccountantExportCsv.rechnungenCsv(data.invoiceRows).toByteArray(Charsets.UTF_8)
        entries["Positionen.csv"] = AccountantExportCsv.positionenCsv(data.lineItemRows).toByteArray(Charsets.UTF_8)
        entries["Zahlungen.csv"] = AccountantExportCsv.zahlungenCsv(data.paymentRows).toByteArray(Charsets.UTF_8)
        entries["Zusammenfassung.csv"] = AccountantExportCsv.zusammenfassungCsv(data.summary).toByteArray(Charsets.UTF_8)
        entries["Eingangsrechnungen.csv"] = AccountantExportCsv.eingangsrechnungenCsv(data.receivedInvoiceRows).toByteArray(Charsets.UTF_8)
        entries["Liesmich.txt"] = AccountantExportCsv.liesmichText(from, to).toByteArray(Charsets.UTF_8)

        data.pdfTargets.forEach { target ->
            if (target.isRetroactiveImport) {
                target.retroactiveAttachmentPath?.let { path ->
                    val file = File(context.filesDir, "retroactive_attachments/$path")
                    if (file.exists()) entries["PDF/Importiert/${target.displayNumber}_${file.name}"] = file.readBytes()
                }
            } else {
                val loaded = invoiceRepository.getWithLineItems(target.invoiceId)
                if (loaded != null) {
                    val totals = computeInvoiceTotals(loaded.lineItems, loaded.invoice.discountPercent)
                    val pages = InvoicePdfLayout.layOut(loaded.invoice, loaded.lineItems, totals, template)
                    entries["PDF/${target.displayNumber}.pdf"] = InvoicePdfRenderer.render(pages)
                }
            }
        }

        data.receivedInvoiceRows.forEach { row ->
            val file = File(context.filesDir, "e_invoices/${row.fileName}")
            if (file.exists()) entries["Eingangsrechnungen/${row.fileName}"] = file.readBytes()
        }

        val zipBytes = SafeZip.createZip(entries)
        exportLogWriter.append(
            action = "accountant_export_created",
            detail = "Zeitraum ${from.format(dateFormatter)}–${to.format(dateFormatter)}",
            fileBytes = zipBytes,
        )
        return zipBytes
    }

    fun shareZip(bytes: ByteArray, fileName: String): Uri {
        val dir = File(context.cacheDir, "accountant_exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
