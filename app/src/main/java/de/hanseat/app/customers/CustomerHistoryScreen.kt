package de.hanseat.app.customers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.ui.theme.DmMonoFontFamily
import de.hanseat.core.ui.theme.HanseatTopAppBar
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun statusLabel(status: InvoiceStatus): String = when (status) {
    InvoiceStatus.DRAFT -> "Entwurf"
    InvoiceStatus.FINALIZED -> "Abgeschlossen"
    InvoiceStatus.CANCELLED -> "Storniert"
}

/** §2.1: "a per-customer history view: every invoice (and payment), with running totals of open/overdue amounts." */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHistoryScreen(customerId: Long, onBack: () -> Unit, onOpenInvoice: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: CustomerHistoryViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CustomerHistoryViewModel(container.customerHistoryRepository, container.customerRepository, customerId) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(uiState.customerName.ifBlank { "Verlauf" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        val history = uiState.history
        if (uiState.isLoading || history == null) return@Scaffold

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Offen: ${history.totals.totalOpen} €", fontFamily = DmMonoFontFamily)
                        Text("Davon überfällig: ${history.totals.totalOverdue} €", fontFamily = DmMonoFontFamily)
                    }
                }
            }
            if (history.invoiceRows.isEmpty()) {
                item { Text("Noch keine Rechnungen für diesen Kunden.") }
            }
            items(history.invoiceRows, key = { it.invoiceId }) { row ->
                val statusText = if (row.isOverdue) "Überfällig" else statusLabel(row.status)
                ListItem(
                    headlineContent = { Text(row.displayNumber ?: "Entwurf", fontFamily = DmMonoFontFamily) },
                    supportingContent = {
                        Text(
                            "${row.invoiceDate.format(dateFormatter)} · $statusText · " +
                                "Brutto ${row.gross} € · Offen ${row.openAmount} €",
                        )
                    },
                    modifier = Modifier.fillMaxWidth().clickable { onOpenInvoice(row.invoiceId) },
                )
            }
        }
    }
}
