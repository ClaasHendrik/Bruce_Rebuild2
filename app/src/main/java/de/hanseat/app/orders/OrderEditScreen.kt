package de.hanseat.app.orders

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
import de.hanseat.core.model.OrderDisplayStatus
import de.hanseat.core.model.TaxRate

private fun statusLabel(status: OrderDisplayStatus): String = when (status) {
    OrderDisplayStatus.OPEN -> "Offen"
    OrderDisplayStatus.CONFIRMED -> "Bestätigt"
    OrderDisplayStatus.ON_THE_WAY -> "Unterwegs"
    OrderDisplayStatus.DELIVERED -> "Geliefert"
    OrderDisplayStatus.CANCELLED -> "Storniert"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderEditScreen(orderId: Long, onDone: () -> Unit, onOpenInvoice: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: OrderEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                OrderEditViewModel(
                    container.orderRepository, container.customerRepository, container.deliveryNoteRepository,
                    container.settingsRepository, orderId,
                )
            }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.navigateToInvoiceId) {
        uiState.navigateToInvoiceId?.let { onOpenInvoice(it) }
    }
    LaunchedEffect(uiState.exportedDeliveryNotePdfForSharing) {
        uiState.exportedDeliveryNotePdfForSharing?.let { bytes ->
            val uri = PdfFileSharing.writeToCache(context, bytes, "Lieferschein-${uiState.deliveryNoteId}.pdf")
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Lieferschein senden"))
            viewModel.deliveryNotePdfShareHandled()
        }
    }
    LaunchedEffect(uiState.exportedDeliveryNotePdfForPrinting) {
        uiState.exportedDeliveryNotePdfForPrinting?.let { bytes ->
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val documentName = "Lieferschein-${uiState.deliveryNoteId}"
            printManager.print(documentName, PdfPrintDocumentAdapter(bytes, documentName), null)
            viewModel.deliveryNotePdfPrintHandled()
        }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(if (orderId == 0L) "Neuer Auftrag" else "Auftrag") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        val cancelled = uiState.displayStatus == OrderDisplayStatus.CANCELLED

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Status: ${statusLabel(uiState.displayStatus)}", style = MaterialTheme.typography.labelLarge) }
            if (uiState.hasChangedSinceInvoiceCreation) {
                item {
                    Text(
                        "Die Positionen wurden geändert, nachdem die Rechnung erstellt wurde.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = uiState.selectedCustomerName,
                        onValueChange = {},
                        readOnly = true,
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
                            modifier = Modifier.weight(3f),
                        )
                        IconButton(onClick = { viewModel.removeLineItem(index) }) {
                            Icon(Icons.Default.Close, contentDescription = "Position entfernen")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = line.quantity,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(quantity = v) } },
                            label = { Text("Menge") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = line.unitLabel,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(unitLabel = v) } },
                            label = { Text("Einheit") },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = line.netUnitPrice,
                            onValueChange = { v -> viewModel.updateLineItem(index) { it.copy(netUnitPrice = v) } },
                            label = { Text("Preis (netto)") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaxRate.entries.forEach { rate ->
                            FilterChip(
                                selected = line.taxRate == rate,
                                onClick = { viewModel.updateLineItem(index) { it.copy(taxRate = rate) } },
                                label = { Text("${rate.percent}%") },
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }

            item {
                OutlinedButton(onClick = viewModel::addLineItem, modifier = Modifier.fillMaxWidth()) {
                    Text("Position hinzufügen")
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("Notizen") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }

            item {
                Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                    Text("Speichern")
                }
            }

            item { HorizontalDivider() }

            if (!cancelled) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::confirm, modifier = Modifier.weight(1f), enabled = uiState.confirmedAt == null) {
                            Text("Bestätigen")
                        }
                        OutlinedButton(onClick = viewModel::markOnTheWay, modifier = Modifier.weight(1f), enabled = uiState.onTheWayAt == null) {
                            Text("Unterwegs")
                        }
                        OutlinedButton(onClick = viewModel::markDelivered, modifier = Modifier.weight(1f), enabled = uiState.deliveredAt == null) {
                            Text("Geliefert")
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::cancel, modifier = Modifier.fillMaxWidth()) {
                        Text("Auftrag stornieren")
                    }
                }
            }

            uiState.invoiceId?.let {
                item {
                    OutlinedButton(onClick = viewModel::openInvoice, modifier = Modifier.fillMaxWidth()) {
                        Text("Rechnung öffnen")
                    }
                }
            }

            if (uiState.orderId != 0L) {
                item {
                    OutlinedButton(onClick = viewModel::createDeliveryNote, modifier = Modifier.fillMaxWidth()) {
                        Text(if (uiState.deliveryNoteId != null) "Lieferschein erstellt" else "Lieferschein erstellen")
                    }
                }
                if (uiState.deliveryNoteId != null) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::exportDeliveryNotePdfForSharing, modifier = Modifier.weight(1f)) {
                                Text("Lieferschein teilen")
                            }
                            OutlinedButton(onClick = viewModel::exportDeliveryNotePdfForPrinting, modifier = Modifier.weight(1f)) {
                                Text("Lieferschein drucken")
                            }
                        }
                    }
                }
            }
        }
    }
}
