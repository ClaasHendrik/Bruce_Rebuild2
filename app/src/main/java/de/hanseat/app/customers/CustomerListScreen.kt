package de.hanseat.app.customers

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
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.Customer
import de.hanseat.core.ui.list.ListSortFilterBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    onAddCustomer: () -> Unit,
    onOpenCustomer: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: CustomerListViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CustomerListViewModel(container.customerRepository, container.listPreferenceRepository) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Kunden") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddCustomer) {
                Icon(Icons.Default.Add, contentDescription = "Neuer Kunde")
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ListSortFilterBar(
                filterText = uiState.searchQuery,
                onFilterTextChange = viewModel::onSearchQueryChange,
                sortOptions = CUSTOMER_SORT_OPTIONS,
                selectedSortKey = uiState.sortField,
                onSortKeySelected = viewModel::onSortFieldChange,
                sortAscending = uiState.sortAscending,
                onToggleSortDirection = viewModel::onToggleSortDirection,
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(uiState.customers, key = { it.id }) { customer: Customer ->
                    ListItem(
                        headlineContent = { Text(customer.name) },
                        supportingContent = { Text("${customer.postalCode} ${customer.city}") },
                        modifier = Modifier.fillMaxWidth().clickable { onOpenCustomer(customer.id) },
                    )
                }
            }
        }
    }
}
