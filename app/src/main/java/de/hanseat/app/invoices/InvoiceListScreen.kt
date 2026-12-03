package de.hanseat.app.invoices

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.InvoiceStatus
import de.hanseat.core.ui.list.ListSortFilterBar
import de.hanseat.core.ui.theme.DmMonoFontFamily
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun statusLabel(status: InvoiceStatus): String = when (status) {
    InvoiceStatus.DRAFT -> "Entwurf"
    InvoiceStatus.FINALIZED -> "Abgeschlossen"
    InvoiceStatus.CANCELLED -> "Storniert"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceListScreen(
    onAddInvoice: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onAddRetroactiveInvoice: () -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: InvoiceListViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                InvoiceListViewModel(container.invoiceRepository, container.customerRepository, container.listPreferenceRepository)
            }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Rechnungen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    TextButton(onClick = onAddRetroactiveInvoice) {
                        Text("Rückwirkend")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddInvoice) {
                Icon(Icons.Default.Add, contentDescription = "Neue Rechnung")
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ListSortFilterBar(
                filterText = uiState.searchQuery,
                onFilterTextChange = viewModel::onSearchQueryChange,
                sortOptions = INVOICE_SORT_OPTIONS,
                selectedSortKey = uiState.sortField,
                onSortKeySelected = viewModel::onSortFieldChange,
                sortAscending = uiState.sortAscending,
                onToggleSortDirection = viewModel::onToggleSortDirection,
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(uiState.invoices, key = { it.id }) { row ->
                    val headline = row.number ?: row.retroactiveOriginalNumber ?: "Entwurf"
                    val statusText = if (row.isRetroactiveImport) "Rückwirkend erfasst" else statusLabel(row.status)
                    ListItem(
                        headlineContent = { Text(headline, fontFamily = DmMonoFontFamily) },
                        supportingContent = { Text("${row.customerName} · $statusText · ${row.invoiceDate.format(dateFormatter)}") },
                        modifier = Modifier.fillMaxWidth().clickable { onOpenInvoice(row.id) },
                    )
                }
            }
        }
    }
}
