package de.hanseat.app.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.CustomerTaxStatus

private fun taxStatusLabel(status: CustomerTaxStatus): String = when (status) {
    CustomerTaxStatus.DOMESTIC_PRIVATE_INDIVIDUAL -> "Privatperson (Inland)"
    CustomerTaxStatus.DOMESTIC_BUSINESS -> "Unternehmen (Inland)"
    CustomerTaxStatus.EU_PRIVATE_INDIVIDUAL -> "Privatperson (EU)"
    CustomerTaxStatus.EU_BUSINESS_REVERSE_CHARGE -> "Unternehmen (EU, Reverse Charge)"
    CustomerTaxStatus.NON_EU -> "Außerhalb der EU"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerEditScreen(customerId: Long, onDone: () -> Unit, onOpenHistory: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: CustomerEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CustomerEditViewModel(container.customerRepository, customerId) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onDone()
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(if (customerId == 0L) "Neuer Kunde" else "Kunde bearbeiten") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    if (customerId != 0L) {
                        TextButton(onClick = { onOpenHistory(customerId) }) {
                            Text("Verlauf")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.street,
                        onValueChange = viewModel::onStreetChange,
                        label = { Text("Straße") },
                        modifier = Modifier.weight(2f),
                    )
                    OutlinedTextField(
                        value = uiState.houseNumber,
                        onValueChange = viewModel::onHouseNumberChange,
                        label = { Text("Hausnr.") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.postalCode,
                        onValueChange = viewModel::onPostalCodeChange,
                        label = { Text("PLZ") },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = uiState.city,
                        onValueChange = viewModel::onCityChange,
                        label = { Text("Ort") },
                        modifier = Modifier.weight(2f),
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.country,
                    onValueChange = viewModel::onCountryChange,
                    label = { Text("Land (ISO, z. B. DE)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = { Text("E-Mail") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = { Text("Telefon") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.vatId,
                    onValueChange = viewModel::onVatIdChange,
                    label = { Text("USt-IdNr.") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.customerNumber,
                    onValueChange = viewModel::onCustomerNumberChange,
                    label = { Text("Kundennummer") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Text("Steuerstatus", style = MaterialTheme.typography.labelLarge)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomerTaxStatus.entries.forEach { status ->
                        FilterChip(
                            selected = uiState.taxStatus == status,
                            onClick = { viewModel.onTaxStatusChange(status) },
                            label = { Text(taxStatusLabel(status), maxLines = 1) },
                        )
                    }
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
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                    Text("Speichern")
                }
            }
            if (customerId != 0L) {
                item {
                    if (uiState.invoiceCount > 0) {
                        Text(
                            "Kann nicht gelöscht werden: ${uiState.invoiceCount} Rechnung(en) vorhanden.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedButton(onClick = viewModel::delete, modifier = Modifier.fillMaxWidth()) {
                        Text("Löschen")
                    }
                }
                item {
                    OutlinedButton(onClick = viewModel::anonymize, modifier = Modifier.fillMaxWidth()) {
                        Text("Anonymisieren")
                    }
                }
            }
        }
    }
}
