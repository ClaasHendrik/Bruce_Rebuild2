package de.hanseat.app.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import de.hanseat.core.data.HomeToDoItem
import de.hanseat.core.data.HomeToDoKind
import de.hanseat.core.ui.theme.DmMonoFontFamily
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** §2.8: the Home dashboard — "what is the state today and what do I have to do", nothing more. */
@Composable
fun HomeScreen(
    onOpenCustomers: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenInvoices: () -> Unit,
    onAddInvoice: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onOpenOffers: () -> Unit,
    onAddOffer: () -> Unit,
    onOpenOffer: (Long) -> Unit,
    onOpenOrders: () -> Unit,
    onAddOrder: () -> Unit,
    onOpenOrder: (Long) -> Unit,
    onOpenReceivedInvoices: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenPracticeData: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAccountantExport: () -> Unit,
    onOpenKleinunternehmerStatus: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    container.homeRepository, container.kleinunternehmerStatusRepository,
                    container.practiceDataRepository, container.settingsRepository,
                )
            }
        },
    )
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.refresh() }

    fun openToDoItem(item: HomeToDoItem) {
        item.invoiceId?.let { onOpenInvoice(it) }
        item.orderId?.let { onOpenOrder(it) }
        item.offerId?.let { onOpenOffer(it) }
        if (item.kind == HomeToDoKind.BACKUP_NOT_SET_UP || item.kind == HomeToDoKind.BACKUP_FAILED) onOpenBackup()
    }

    Scaffold { innerPadding ->
        val report = uiState.report
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(modifier = Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = report?.businessName?.takeIf { it.isNotBlank() } ?: "Hanseat",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(text = java.time.LocalDate.now().format(dateFormatter), style = MaterialTheme.typography.bodyMedium)
                    report?.let {
                        Text(
                            "Nächste Rechnungsnummer: ${it.nextInvoiceNumberPreview}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = DmMonoFontFamily),
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onAddInvoice) { Text("Neue Rechnung") }
                    OutlinedButton(onClick = onOpenInvoices) { Text("Zahlung erfassen") }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onAddCustomer) { Text("Neuer Kunde") }
                    OutlinedButton(onClick = onAddOffer) { Text("Neues Angebot") }
                    OutlinedButton(onClick = onAddOrder) { Text("Neuer Auftrag") }
                }
            }

            if (report != null && report.isEmptyInstall) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("So fangen Sie an", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Legen Sie zuerst Ihre Firmendaten unter Einstellungen an, dann Ihren ersten Kunden " +
                                    "und Ihre erste Rechnung. Oder sehen Sie sich die App zunächst mit Beispieldaten an.",
                            )
                            Button(onClick = { viewModel.loadSampleData() }) { Text("Beispieldaten laden") }
                        }
                    }
                }
            }

            if (report != null && report.toDoItems.isNotEmpty()) {
                item { Text("Zu erledigen", style = MaterialTheme.typography.titleMedium) }
                items(report.toDoItems) { todo ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { openToDoItem(todo) }) {
                        Text(
                            text = todo.label,
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            if (report != null) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Dieses Jahr", style = MaterialTheme.typography.titleMedium)
                            Text("Umsatz: ${report.thisYearTurnoverGross} €", fontFamily = DmMonoFontFamily)
                            Text("Noch offen: ${report.thisYearOpenAmount} €", fontFamily = DmMonoFontFamily)
                        }
                    }
                }
            }

            if (uiState.showKleinunternehmerCard && uiState.kleinunternehmerReport != null) {
                item {
                    val ku = uiState.kleinunternehmerReport!!
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Kleinunternehmer-Grenze", style = MaterialTheme.typography.titleMedium)
                            Text("Laufendes Jahr: ${ku.currentYearNetTurnover} € · verbleibend ${ku.remainingUntilCurrentYearCap} €")
                            OutlinedButton(onClick = onOpenKleinunternehmerStatus) { Text("Details") }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)) {
                    Text("Weitere Bereiche", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = onOpenCustomers) { Text("Kunden") }
                    OutlinedButton(onClick = onOpenInvoices) { Text("Rechnungen") }
                    OutlinedButton(onClick = onOpenOffers) { Text("Angebote") }
                    OutlinedButton(onClick = onOpenOrders) { Text("Aufträge") }
                    OutlinedButton(onClick = onOpenReceivedInvoices) { Text("Empfangene E-Rechnungen") }
                    OutlinedButton(onClick = onOpenCatalog) { Text("Katalog") }
                    OutlinedButton(onClick = onOpenPracticeData) { Text("Testdaten") }
                    OutlinedButton(onClick = onOpenSettings) { Text("Einstellungen") }
                    OutlinedButton(onClick = onOpenBackup) { Text("Datensicherung") }
                    OutlinedButton(onClick = onOpenAccountantExport) { Text("Export für Steuerberater") }
                }
            }
        }
    }
}
