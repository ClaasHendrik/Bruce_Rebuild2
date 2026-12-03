package de.hanseat.app.offers

import android.content.Context
import android.content.Intent
import android.print.PrintManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.app.pdf.PdfFileSharing
import de.hanseat.app.pdf.PdfPrintDocumentAdapter
import de.hanseat.core.model.OfferStatus
import de.hanseat.core.model.TaxRate

private fun statusLabel(status: OfferStatus): String = when (status) {
    OfferStatus.DRAFT -> "Entwurf"
    OfferStatus.FINISHED -> "Offen"
    OfferStatus.ACCEPTED -> "Angenommen"
    OfferStatus.REJECTED -> "Abgelehnt"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferEditScreen(offerId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: OfferEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer { OfferEditViewModel(container.offerRepository, container.customerRepository, container.settingsRepository, offerId) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onDone()
    }
    LaunchedEffect(uiState.exportedPdfForSharing) {
        uiState.exportedPdfForSharing?.let { bytes ->
            val label = uiState.number ?: "Angebotsentwurf"
            val uri = PdfFileSharing.writeToCache(context, bytes, "$label.pdf")
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Angebot senden"))
            viewModel.pdfShareHandled()
        }
    }
    LaunchedEffect(uiState.exportedPdfForPrinting) {
        uiState.exportedPdfForPrinting?.let { bytes ->
            val label = uiState.number ?: "Angebotsentwurf"
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            printManager.print(label, PdfPrintDocumentAdapter(bytes, label), null)
            viewModel.pdfPrintHandled()
        }
    }
    LaunchedEffect(uiState.navigateToInvoiceId) {
        uiState.navigateToInvoiceId?.let { onOpenInvoice(it) }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(uiState.number ?: if (offerId == 0L) "Neues Angebot" else "Entwurf") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        val editable = uiState.status == OfferStatus.DRAFT

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val label = statusLabel(uiState.status) + if (uiState.isExpired) " (abgelaufen)" else ""
                Text("Status: $label", style = MaterialTheme.typography.labelLarge)
            }
            if (editable) {
                item {
                    OutlinedTextField(
                        value = uiState.validityDaysInput,
                        onValueChange = viewModel::onValidityDaysInputChange,
                        label = { Text("Gültigkeitsdauer (Tage)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                uiState.validUntil?.let { validUntil ->
                    item { Text("Gültig bis: $validUntil", style = MaterialTheme.typography.bodySmall) }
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
                        label = { Text("Kunde") },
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
                    value = uiState.introText,
                    onValueChange = viewModel::onIntroTextChange,
                    label = { Text("Einleitungstext") },
                    enabled = editable,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.closingText,
                    onValueChange = viewModel::onClosingTextChange,
                    label = { Text("Schlusstext") },
                    enabled = editable,
                    modifier = Modifier.fillMaxWidth(),
                )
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

            if (editable) {
                item {
                    Button(onClick = viewModel::saveDraft, modifier = Modifier.fillMaxWidth()) {
                        Text("Entwurf speichern")
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::finish, modifier = Modifier.fillMaxWidth()) {
                        Text("Angebot abschließen")
                    }
                }
                if (offerId != 0L) {
                    item {
                        OutlinedButton(onClick = viewModel::deleteDraft, modifier = Modifier.fillMaxWidth()) {
                            Text("Entwurf löschen")
                        }
                    }
                }
            }

            if (uiState.status == OfferStatus.FINISHED) {
                item { HorizontalDivider() }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::accept, modifier = Modifier.weight(1f)) {
                            Text("Annehmen")
                        }
                        OutlinedButton(onClick = viewModel::reject, modifier = Modifier.weight(1f)) {
                            Text("Ablehnen")
                        }
                    }
                }
            }

            if (uiState.status == OfferStatus.ACCEPTED) {
                item { HorizontalDivider() }
                item {
                    Button(onClick = viewModel::convertToInvoice, modifier = Modifier.fillMaxWidth()) {
                        Text(if (uiState.convertedToInvoiceId != null) "Rechnung öffnen" else "In Rechnung umwandeln")
                    }
                }
            }

            if (offerId != 0L) {
                item { HorizontalDivider() }
                item {
                    val isDraft = uiState.status == OfferStatus.DRAFT
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::exportPdfForSharing, modifier = Modifier.weight(1f)) {
                            Text(if (isDraft) "Entwurf als PDF teilen" else "PDF teilen")
                        }
                        OutlinedButton(onClick = viewModel::exportPdfForPrinting, modifier = Modifier.weight(1f)) {
                            Text(if (isDraft) "Entwurf drucken" else "PDF drucken")
                        }
                    }
                }
            }
        }
    }
}
