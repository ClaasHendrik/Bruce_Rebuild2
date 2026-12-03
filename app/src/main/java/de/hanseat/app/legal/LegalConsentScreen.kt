package de.hanseat.app.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import de.hanseat.core.model.LegalTexts

/** §2.19: shown instead of the normal app whenever legal-text consent is missing or out of date. */
@Composable
fun LegalConsentScreen(onConfirmed: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: LegalConsentViewModel = viewModel(
        factory = viewModelFactory { initializer { LegalConsentViewModel(container.settingsRepository) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isConfirmed) {
        if (uiState.isConfirmed) onConfirmed()
    }

    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Text("Willkommen", style = MaterialTheme.typography.headlineMedium) }
            item { Text(LegalTexts.WELCOME_TEXT) }
            item {
                Text(
                    LegalTexts.LEGAL_DRAFT_DISCLAIMER,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            items(LegalTexts.ALL_CONFIRMATIONS.indices.toList()) { index ->
                Row(verticalAlignment = Alignment.Top) {
                    Checkbox(
                        checked = index in uiState.checkedConfirmations,
                        onCheckedChange = { checked -> viewModel.onConfirmationToggled(index, checked) },
                    )
                    Text(LegalTexts.ALL_CONFIRMATIONS[index], modifier = Modifier.padding(top = 12.dp))
                }
            }
            item {
                Button(
                    onClick = viewModel::confirm,
                    enabled = uiState.allChecked,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Bestätigen und fortfahren")
                }
            }
        }
    }
}
