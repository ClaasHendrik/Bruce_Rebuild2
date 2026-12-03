package de.hanseat.app.settings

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.FontOption
import de.hanseat.core.model.PaymentTermsMode
import de.hanseat.core.model.StartPage

private fun paymentTermsLabel(mode: PaymentTermsMode): String = when (mode) {
    PaymentTermsMode.DUE_IN_DAYS -> "Fällig in X Tagen"
    PaymentTermsMode.IMMEDIATE -> "Sofort fällig"
    PaymentTermsMode.ON_RECEIPT -> "Zahlbar bei Erhalt"
    PaymentTermsMode.CASH_ON_DELIVERY -> "Bar bei Lieferung"
}

private fun fontOptionLabel(option: FontOption): String = when (option) {
    FontOption.STANDARD -> "Standard"
    FontOption.ATKINSON_HYPERLEGIBLE -> "Besonders gut lesbar"
}

private fun startPageLabel(page: StartPage): String = when (page) {
    StartPage.HOME -> "Startseite"
    StartPage.INVOICE_LIST -> "Rechnungsliste"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenBackup: () -> Unit, onOpenLegalInfo: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container.settingsRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Einstellungen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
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
            item { Text("Betrieb", style = MaterialTheme.typography.labelLarge) }
            item {
                OutlinedTextField(
                    value = uiState.companyName, onValueChange = viewModel::onCompanyNameChange,
                    label = { Text("Firmenname") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.street, onValueChange = viewModel::onStreetChange,
                        label = { Text("Straße") }, modifier = Modifier.weight(2f),
                    )
                    OutlinedTextField(
                        value = uiState.houseNumber, onValueChange = viewModel::onHouseNumberChange,
                        label = { Text("Hausnr.") }, modifier = Modifier.weight(1f),
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.postalCode, onValueChange = viewModel::onPostalCodeChange,
                        label = { Text("PLZ") }, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = uiState.city, onValueChange = viewModel::onCityChange,
                        label = { Text("Ort") }, modifier = Modifier.weight(2f),
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.country, onValueChange = viewModel::onCountryChange,
                    label = { Text("Land (ISO, z. B. DE)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.taxNumber, onValueChange = viewModel::onTaxNumberChange,
                    label = { Text("Steuernummer") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.vatId, onValueChange = viewModel::onVatIdChange,
                    label = { Text("USt-IdNr.") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.email, onValueChange = viewModel::onEmailChange,
                    label = { Text("E-Mail") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.phone, onValueChange = viewModel::onPhoneChange,
                    label = { Text("Telefon") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = uiState.isKleinunternehmer, onCheckedChange = viewModel::onIsKleinunternehmerChange)
                    Text("Kleinunternehmer (§ 19 UStG)")
                }
            }

            item { Text("Bankverbindung", style = MaterialTheme.typography.labelLarge) }
            item {
                OutlinedTextField(
                    value = uiState.iban, onValueChange = viewModel::onIbanChange,
                    label = { Text("IBAN") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.bic, onValueChange = viewModel::onBicChange,
                    label = { Text("BIC") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.bankAccountHolder, onValueChange = viewModel::onBankAccountHolderChange,
                    label = { Text("Kontoinhaber") }, modifier = Modifier.fillMaxWidth(),
                )
            }

            item { Text("Rechnungen & Angebote", style = MaterialTheme.typography.labelLarge) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentTermsMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.defaultPaymentTermsMode == mode,
                            onClick = { viewModel.onDefaultPaymentTermsModeChange(mode) },
                            label = { Text(paymentTermsLabel(mode), maxLines = 1) },
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.defaultDueDays, onValueChange = viewModel::onDefaultDueDaysChange,
                    label = { Text("Standard-Zahlungsfrist (Tage)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = uiState.grossPriceEntryEnabled, onCheckedChange = viewModel::onGrossPriceEntryEnabledChange)
                    Text("Preiseingabe brutto")
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.offerDefaultValidityDays, onValueChange = viewModel::onOfferDefaultValidityDaysChange,
                    label = { Text("Angebotsgültigkeit (Tage)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.offerDefaultIntroText, onValueChange = viewModel::onOfferDefaultIntroTextChange,
                    label = { Text("Standard-Einleitungstext (Angebote)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = uiState.offerDefaultClosingText, onValueChange = viewModel::onOfferDefaultClosingTextChange,
                    label = { Text("Standard-Schlusstext (Angebote)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = uiState.eInvoiceEnabled, onCheckedChange = viewModel::onEInvoiceEnabledChange)
                    Text("E-Rechnung aktiviert")
                }
            }

            item { Text("App", style = MaterialTheme.typography.labelLarge) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StartPage.entries.forEach { page ->
                        FilterChip(
                            selected = uiState.startPage == page,
                            onClick = { viewModel.onStartPageChange(page) },
                            label = { Text(startPageLabel(page)) },
                        )
                    }
                }
            }
            item { Text("Schrift (§2.17)", style = MaterialTheme.typography.bodySmall) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FontOption.entries.forEach { option ->
                        FilterChip(
                            selected = uiState.fontOption == option,
                            onClick = { viewModel.onFontOptionChange(option) },
                            label = { Text(fontOptionLabel(option)) },
                        )
                    }
                }
            }
            item { Text("Gerätekennbuchstabe (§4.1)", style = MaterialTheme.typography.bodySmall) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ('A'..'F').forEach { letter ->
                        FilterChip(
                            selected = uiState.deviceSeriesLetter == letter,
                            onClick = { viewModel.onDeviceSeriesLetterChange(letter) },
                            label = { Text(letter.toString()) },
                        )
                    }
                }
            }

            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            item {
                Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                    Text("Speichern")
                }
            }
            item {
                TextButton(onClick = onOpenBackup) {
                    Text("Datensicherung")
                }
            }
            item {
                TextButton(onClick = onOpenLegalInfo) {
                    Text("Rechtliches & Über die App")
                }
            }
        }
    }
}
