package de.hanseat.app.catalog

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.AttributeValueType

private fun valueTypeLabel(type: AttributeValueType): String = when (type) {
    AttributeValueType.SINGLE_CHOICE -> "Einzelauswahl"
    AttributeValueType.FREE_TEXT -> "Freitext"
    AttributeValueType.FREE_NUMBER -> "Zahl"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttributeCategoriesScreen(onOpenOptions: (Long) -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: AttributeCategoriesViewModel = viewModel(
        factory = viewModelFactory { initializer { AttributeCategoriesViewModel(container.attributeCategoryRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Merkmale") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.newCategoryName,
                        onValueChange = viewModel::onNewCategoryNameChange,
                        label = { Text("Neues Merkmal") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AttributeValueType.entries.forEach { type ->
                            FilterChip(
                                selected = uiState.newCategoryValueType == type,
                                onClick = { viewModel.onNewCategoryValueTypeChange(type) },
                                label = { Text(valueTypeLabel(type)) },
                            )
                        }
                    }
                    Button(onClick = viewModel::addCategory, modifier = Modifier.fillMaxWidth()) {
                        Text("Hinzufügen")
                    }
                }
            }
            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
            items(uiState.categories, key = { it.id }) { category ->
                ListItem(
                    headlineContent = { Text(category.name) },
                    supportingContent = { Text(valueTypeLabel(category.valueType)) },
                    trailingContent = {
                        IconButton(onClick = { viewModel.delete(category) }) {
                            Icon(Icons.Default.Close, contentDescription = "Löschen")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                        .let { base -> if (category.valueType == AttributeValueType.SINGLE_CHOICE) base.clickable { onOpenOptions(category.id) } else base },
                )
            }
        }
    }
}
