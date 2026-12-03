package de.hanseat.app.catalog

import androidx.compose.foundation.clickable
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceTableListScreen(onAddPriceTable: () -> Unit, onOpenPriceTable: (Long) -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: PriceTableListViewModel = viewModel(
        factory = viewModelFactory { initializer { PriceTableListViewModel(container.priceTableRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Preistabellen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddPriceTable) {
                Icon(Icons.Default.Add, contentDescription = "Neue Preistabelle")
            }
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            items(uiState.priceTables, key = { it.id }) { priceTable ->
                ListItem(
                    headlineContent = { Text(priceTable.name) },
                    supportingContent = { Text("${priceTable.attributeCategoryIds.size} Merkmal(e) · ${priceTable.taxRate.percent}%") },
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPriceTable(priceTable.id) },
                )
            }
        }
    }
}
