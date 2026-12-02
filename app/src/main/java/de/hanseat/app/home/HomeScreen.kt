package de.hanseat.app.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Placeholder start screen. The full Home per §2.8 (to-do list, this-year turnover,
 * Kleinunternehmer card, empty-install onboarding) is a later task; this just gives the
 * navigation graph a start destination to link features from as they're built.
 */
@Composable
fun HomeScreen(
    onOpenCustomers: () -> Unit,
    onOpenInvoices: () -> Unit,
    onOpenOffers: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenReceivedInvoices: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenPracticeData: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenKleinunternehmerStatus: () -> Unit,
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text = "Hanseat", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onOpenCustomers) {
                Text("Kunden")
            }
            Button(onClick = onOpenInvoices) {
                Text("Rechnungen")
            }
            Button(onClick = onOpenOffers) {
                Text("Angebote")
            }
            Button(onClick = onOpenOrders) {
                Text("Aufträge")
            }
            Button(onClick = onOpenReceivedInvoices) {
                Text("Empfangene E-Rechnungen")
            }
            Button(onClick = onOpenCatalog) {
                Text("Katalog")
            }
            Button(onClick = onOpenPracticeData) {
                Text("Testdaten")
            }
            Button(onClick = onOpenSettings) {
                Text("Einstellungen")
            }
            Button(onClick = onOpenKleinunternehmerStatus) {
                Text("Kleinunternehmer-Grenzen")
            }
        }
    }
}
