package de.hanseat.app.invoices

import android.content.Context
import android.content.Intent
import android.print.PrintManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.app.pdf.PdfFileSharing
import de.hanseat.app.pdf.PdfPrintDocumentAdapter
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.model.PaymentStatus
import de.hanseat.core.model.ReminderStage
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.TaxRate

private fun statusLabel(status: InvoiceStatus): String = when (status) {
    InvoiceStatus.DRAFT -> "Entwurf"
    InvoiceStatus.FINALIZED -> "Abgeschlossen"
    InvoiceStatus.CANCELLED -> "Storniert"
}

private fun paymentTermsLabel(mode: PaymentTermsMode): String = when (mode) {
    PaymentTermsMode.DUE_IN_DAYS -> "Fällig in X Tagen"
    PaymentTermsMode.IMMEDIATE -> "Sofort fällig"
    PaymentTermsMode.ON_RECEIPT -> "Zahlbar bei Erhalt"
    PaymentTermsMode.CASH_ON_DELIVERY -> "Bar bei Lieferung"
}

private fun paymentStatusLabel(status: PaymentStatus): String = when (status) {
    PaymentStatus.OPEN -> "Offen"
    PaymentStatus.PARTIALLY_PAID -> "Teilweise bezahlt"
    PaymentStatus.FULLY_PAID -> "Vollständig bezahlt"
    PaymentStatus.OVERDUE -> "Überfällig"
}

private fun reminderStageLabel(stage: ReminderStage): String = when (stage) {
    ReminderStage.PAYMENT_REMINDER -> "Zahlungserinnerung"
    ReminderStage.FIRST_REMINDER -> "1. Mahnung"
    ReminderStage.SECOND_REMINDER -> "2. Mahnung"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditScreen(invoiceId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: InvoiceEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                InvoiceEditViewModel(
                    container.invoiceRepository, container.customerRepository, container.paymentRepository,
                    container.reminderRepository, container.invoiceTemplateRepository, container.settingsRepository, invoiceId,
                )
            }
        },
    )
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(uiState.isSaved, uiState.isDeleted, uiState.isCancelled) {
        if (uiState.isSaved || uiState.isDeleted || uiState.isCancelled) onDone()
    }
    LaunchedEffect(uiState.duplicatedDraftId) {
        uiState.duplicatedDraftId?.let { onOpenInvoice(it) }
    }
    LaunchedEffect(uiState.exportedEInvoiceXml) {
        uiState.exportedEInvoiceXml?.let { xml ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/xml"
                putExtra(Intent.EXTRA_TEXT, xml)
                putExtra(Intent.EXTRA_SUBJECT, "${uiState.number}.xml")
            }
            context.startActivity(Intent.createChooser(sendIntent, "E-Rechnung senden"))
            container.exportLogWriter.append(
                action = "e_invoice_export", detail = "Rechnung ${uiState.number}",
                fileBytes = xml.toByteArray(Charsets.UTF_8),
            )
            viewModel.eInvoiceExportHandled()
        }
    }
    LaunchedEffect(uiState.exportedPdfForSharing) {
        uiState.exportedPdfForSharing?.let { bytes ->
            val label = uiState.number ?: "Rechnungsentwurf"
            val uri = PdfFileSharing.writeToCache(context, bytes, "$label.pdf")
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Rechnung senden"))
            container.exportLogWriter.append(action = "pdf_share", detail = "Rechnung $label", fileBytes = bytes)
            viewModel.pdfShareHandled()
        }
    }
    LaunchedEffect(uiState.exportedPdfForPrinting) {
        uiState.exportedPdfForPrinting?.let { bytes ->
            val label = uiState.number ?: "Rechnungsentwurf"
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            printManager.print(label, PdfPrintDocumentAdapter(bytes, label), null)
            container.exportLogWriter.append(action = "pdf_print", detail = "Rechnung $label", fileBytes = bytes)
            viewModel.pdfPrintHandled()
        }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(uiState.number ?: if (invoiceId == 0L) "Neue Rechnung" else "Entwurf") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold

        if (uiState.isRetroactiveImport) {
            RetroactiveInvoiceDetail(uiState, innerPadding, viewModel)
            return@Scaffold
        }

        val editable = uiState.status == InvoiceStatus.DRAFT

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Status: ${statusLabel(uiState.status)}", style = MaterialTheme.typography.labelLarge) }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = uiState.isKleinbetragsrechnung,
                        onCheckedChange = viewModel::onIsKleinbetragsrechnungChange,
                        enabled = editable,
                    )
                    Text("Kleinbetragsrechnung (≤ 250 € brutto, kein Empfänger nötig)")
                }
            }

            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (editable) expanded = it }) {
                    OutlinedTextField(
                        value = uiState.selectedCustomerName,
                        onValueChange = {},
                        readOnly = true,
                        enabled = editable,
                        label = { Text(if (uiState.isKleinbetragsrechnung) "Kunde (optional)" else "Kunde") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        uiState.availableCustomers.forEach { customer ->
                            DropdownMenuItem(
                                text = { Text(customer.name) },
                                onClick = {
                                    viewModel.onCustomerSelected(customer.id)
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }

            item { Text("Positionen", style = MaterialTheme.typography.labelLarge) }

            itemsIndexed(uiState.lineItems) { index, line ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = line.description,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(description = v) } },
                            label = { Text("Beschreibung") },
                            enabled = editable,
                            modifier = Modifier.weight(3f),
                        )
                        if (editable) {
                            IconButton(onClick = { viewModel.removeLineItem(index) }) {
                                Icon(Icons.Default.Close, contentDescription = "Position entfernen")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = line.quantity,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(quantity = v) } },
                            label = { Text("Menge") },
                            enabled = editable,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = line.unitLabel,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(unitLabel = v) } },
                            label = { Text("Einheit") },
                            enabled = editable,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = line.netUnitPrice,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(netUnitPrice = v) } },
                            label = { Text("Preis (netto)") },
                            enabled = editable,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaxRate.entries.forEach { rate ->
                            FilterChip(
                                selected = line.taxRate == rate,
                                onClick = { if (editable) viewModel.updateLineItem(index) { it.copy(taxRate = rate) } },
                                label = { Text("${rate.percent}%") },
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }

            if (editable) {
                item {
                    OutlinedButton(onClick = viewModel::addLineItem, modifier = Modifier.fillMaxWidth()) {
                        Text("Position hinzufügen")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.discountPercent,
                    onValueChange = viewModel::onDiscountPercentChange,
                    label = { Text("Rabatt (%)") },
                    enabled = editable,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item { Text("Zahlungsbedingungen", style = MaterialTheme.typography.labelLarge) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentTermsMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.paymentTermsMode == mode,
                            onClick = { if (editable) viewModel.onPaymentTermsModeChange(mode) },
                            label = { Text(paymentTermsLabel(mode), maxLines = 1) },
                        )
                    }
                }
            }
            if (uiState.paymentTermsMode == PaymentTermsMode.DUE_IN_DAYS) {
                item {
                    OutlinedTextField(
                        value = uiState.dueInDays,
                        onValueChange = viewModel::onDueInDaysChange,
                        label = { Text("Fälligkeit (Tage)") },
                        enabled = editable,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.internalNotes,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("Interne Notizen") },
                    enabled = editable,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item { HorizontalDivider() }
            item {
                val totals = uiState.totals
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    totals.perRate.forEach { per ->
                        Text("${per.taxRate.percent}% USt. auf ${per.netAfterDiscount} €: ${per.tax} €", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Netto: ${totals.totalNet} €", style = MaterialTheme.typography.bodyMedium)
                    Text("USt.: ${totals.totalTax} €", style = MaterialTheme.typography.bodyMedium)
                    Text("Brutto: ${totals.gross} €", style = MaterialTheme.typography.titleMedium)
                }
            }

            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            uiState.pdfEinvoiceEmbedWarning?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }

            if (editable) {
                item {
                    Button(onClick = viewModel::saveDraft, modifier = Modifier.fillMaxWidth()) {
                        Text("Entwurf speichern")
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::finalize, modifier = Modifier.fillMaxWidth()) {
                        Text("Rechnung abschließen")
                    }
                }
                if (invoiceId != 0L) {
                    item {
                        OutlinedButton(onClick = viewModel::deleteDraft, modifier = Modifier.fillMaxWidth()) {
                            Text("Entwurf löschen")
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::exportPdfForSharing, modifier = Modifier.weight(1f)) {
                                Text("Entwurf als PDF teilen")
                            }
                            OutlinedButton(onClick = viewModel::exportPdfForPrinting, modifier = Modifier.weight(1f)) {
                                Text("Entwurf drucken")
                            }
                        }
                    }
                }
            }

            if (uiState.status == InvoiceStatus.FINALIZED) {
                item { HorizontalDivider() }
                item {
                    uiState.paymentStatus?.let { status ->
                        Text("Zahlungsstatus: ${paymentStatusLabel(status)}", style = MaterialTheme.typography.labelLarge)
                    }
                    Text("Offener Betrag: ${uiState.openAmountValue} €", style = MaterialTheme.typography.bodyMedium)
                }
                items(uiState.payments) { payment ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("${payment.amount} € am ${payment.date}${payment.note?.let { " · $it" }.orEmpty()}")
                        IconButton(onClick = { viewModel.removePayment(payment) }) {
                            Icon(Icons.Default.Close, contentDescription = "Zahlung entfernen")
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.paymentAmountInput,
                            onValueChange = viewModel::onPaymentAmountInputChange,
                            label = { Text("Betrag") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = uiState.paymentNoteInput,
                            onValueChange = viewModel::onPaymentNoteInputChange,
                            label = { Text("Notiz") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Button(onClick = viewModel::recordPayment, modifier = Modifier.fillMaxWidth()) {
                        Text("Zahlung erfassen")
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::cancel, modifier = Modifier.fillMaxWidth()) {
                        Text("Rechnung stornieren")
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::exportEInvoice, modifier = Modifier.fillMaxWidth()) {
                        Text("E-Rechnung exportieren (XRechnung)")
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::exportPdfForSharing, modifier = Modifier.weight(1f)) {
                            Text("PDF senden")
                        }
                        OutlinedButton(onClick = viewModel::exportPdfForPrinting, modifier = Modifier.weight(1f)) {
                            Text("Drucken")
                        }
                    }
                }

                item { HorizontalDivider() }
                item { Text("Mahnwesen", style = MaterialTheme.typography.labelLarge) }
                items(uiState.reminders) { reminder ->
                    Text(
                        "${reminderStageLabel(reminder.stage)} am ${reminder.createdAt} · ${reminder.openAmountAsPrinted} € + ${reminder.fee} € Gebühr, Frist ${reminder.newDeadline}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (uiState.reminders.size < 3) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = uiState.reminderFeeInput,
                                onValueChange = viewModel::onReminderFeeInputChange,
                                label = { Text("Gebühr") },
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = uiState.reminderDeadlineDaysInput,
                                onValueChange = viewModel::onReminderDeadlineDaysInputChange,
                                label = { Text("Neue Frist (Tage)") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        OutlinedButton(onClick = viewModel::createReminder, modifier = Modifier.fillMaxWidth()) {
                            Text("Nächste Mahnstufe erstellen")
                        }
                    }
                }
            }

            if (uiState.status == InvoiceStatus.CANCELLED) {
                item { HorizontalDivider() }
                item {
                    OutlinedButton(onClick = viewModel::duplicateAsDraft, modifier = Modifier.fillMaxWidth()) {
                        Text("Als neuen Entwurf duplizieren")
                    }
                }
            }
        }
    }
}

/** §2.3.6: a retroactive entry has no line items, number series, or editable lifecycle — just its recorded facts plus payments. */
@Composable
private fun RetroactiveInvoiceDetail(
    uiState: InvoiceEditUiState,
    innerPadding: PaddingValues,
    viewModel: InvoiceEditViewModel,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Rückwirkend erfasste Rechnung", style = MaterialTheme.typography.labelLarge) }
        item { Text("Ursprüngliche Nummer: ${uiState.retroactiveOriginalNumber.orEmpty()}") }
        item { Text("Datum: ${uiState.invoiceDate}") }
        item { Text("Kunde: ${uiState.selectedCustomerName.ifBlank { "Kein Kunde" }}") }
        item { Text("Bruttobetrag: ${uiState.retroactiveGrossTotal} €", style = MaterialTheme.typography.titleMedium) }
        uiState.retroactiveAttachmentPath?.let { path ->
            item { Text("Anhang: $path", style = MaterialTheme.typography.bodySmall) }
        }
        if (uiState.internalNotes.isNotBlank()) {
            item { Text("Notizen: ${uiState.internalNotes}") }
        }

        item { HorizontalDivider() }
        item { Text("Zahlungen", style = MaterialTheme.typography.labelLarge) }
        items(uiState.payments) { payment ->
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${payment.amount} € am ${payment.date}${payment.note?.let { " · $it" }.orEmpty()}")
                IconButton(onClick = { viewModel.removePayment(payment) }) {
                    Icon(Icons.Default.Close, contentDescription = "Zahlung entfernen")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uiState.paymentAmountInput,
                    onValueChange = viewModel::onPaymentAmountInputChange,
                    label = { Text("Betrag") },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = uiState.paymentNoteInput,
                    onValueChange = viewModel::onPaymentNoteInputChange,
                    label = { Text("Notiz") },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Button(onClick = viewModel::recordPayment, modifier = Modifier.fillMaxWidth()) {
                Text("Zahlung erfassen")
            }
        }

        item { HorizontalDivider() }
        item {
            OutlinedButton(onClick = viewModel::deleteRetroactiveInvoice, modifier = Modifier.fillMaxWidth()) {
                Text("Löschen")
            }
        }
    }
}
