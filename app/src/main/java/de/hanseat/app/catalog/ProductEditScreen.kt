package de.hanseat.app.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.AttributeValueType
import de.hanseat.core.model.TaxRate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditScreen(productId: Long, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: ProductEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ProductEditViewModel(container.productRepository, container.unitRepository, container.attributeCategoryRepository, productId) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved, uiState.isDeleted) {
        if (uiState.isSaved || uiState.isDeleted) onDone()
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text(if (productId == 0L) "Neuer Artikel" else "Artikel bearbeiten") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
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
            item {
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = uiState.selectedUnitName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Einheit") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        uiState.availableUnits.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit.name) },
                                onClick = {
                                    viewModel.onUnitSelected(unit.id)
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = uiState.netPriceInput,
                    onValueChange = viewModel::onNetPriceInputChange,
                    label = { Text("Preis (netto)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaxRate.entries.forEach { rate ->
                        FilterChip(
                            selected = uiState.taxRate == rate,
                            onClick = { viewModel.onTaxRateChange(rate) },
                            label = { Text("${rate.percent}%") },
                        )
                    }
                }
            }

            if (uiState.availableCategories.isNotEmpty()) {
                item { Text("Merkmale", style = MaterialTheme.typography.labelLarge) }
            }
            uiState.availableCategories.forEach { category ->
                item {
                    when (category.valueType) {
                        AttributeValueType.SINGLE_CHOICE -> {
                            var expanded by remember { mutableStateOf(false) }
                            val options = uiState.optionsByCategory[category.id].orEmpty()
                            val selectedLabel = options.find { it.id == uiState.selectedOptionIds[category.id] }?.label.orEmpty()
                            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                                OutlinedTextField(
                                    value = selectedLabel,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(category.name) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    options.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                viewModel.onOptionSelected(category.id, option.id)
                                                expanded = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        AttributeValueType.FREE_TEXT -> {
                            OutlinedTextField(
                                value = uiState.freeTextValues[category.id].orEmpty(),
                                onValueChange = { viewModel.onFreeTextChange(category.id, it) },
                                label = { Text(category.name) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        AttributeValueType.FREE_NUMBER -> {
                            OutlinedTextField(
                                value = uiState.freeNumberValues[category.id].orEmpty(),
                                onValueChange = { viewModel.onFreeNumberChange(category.id, it) },
                                label = { Text(category.name) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item {
                Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                    Text("Speichern")
                }
            }
            if (productId != 0L) {
                item {
                    OutlinedButton(onClick = viewModel::delete, modifier = Modifier.fillMaxWidth()) {
                        Text("Löschen")
                    }
                }
            }
        }
    }
}
