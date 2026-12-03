package de.hanseat.app.invoices

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetroactiveInvoiceEditScreen(onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: RetroactiveInvoiceEditViewModel = viewModel(
        factory = viewModelFactory { initializer { RetroactiveInvoiceEditViewModel(container.invoiceRepository, container.customerRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onDone()
    }

    val pickAttachment = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onAttachmentPicked(context, it, it.lastPathSegment ?: "anhang") }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Rückwirkend erfassen") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = uiState.selectedCustomerName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kunde (optional)") },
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
            item {
                OutlinedTextField(
                    value = uiState.invoiceDateInput,
                    onValueChange = viewModel::onInvoiceDateInputChange,
                    label = { Text("Rechnungsdatum (JJJJ-MM-TT)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.originalNumber,
                    onValueChange = viewModel::onOriginalNumberChange,
                    label = { Text("Ursprüngliche Rechnungsnummer") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.grossTotalInput,
                    onValueChange = viewModel::onGrossTotalInputChange,
                    label = { Text("Bruttobetrag") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = uiState.markAsPaid, onCheckedChange = viewModel::onMarkAsPaidChange)
                    Text("Bereits vollständig bezahlt")
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.internalNotes,
                    onValueChange = viewModel::onInternalNotesChange,
                    label = { Text("Notizen") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedButton(onClick = { pickAttachment.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(uiState.attachmentFileName ?: "Anhang auswählen (optional)")
                }
            }
            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            item {
                Button(onClick = { viewModel.save(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Erfassen")
                }
            }
        }
    }
}
