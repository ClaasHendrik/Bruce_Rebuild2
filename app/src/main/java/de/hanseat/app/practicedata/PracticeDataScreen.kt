package de.hanseat.app.practicedata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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

/** §2.3.7: shows practice/test data status and offers the one-way-lockable bulk delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeDataScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: PracticeDataViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PracticeDataViewModel(container.practiceDataRepository, container.exportLogWriter) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Testdaten") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold

        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Kunden, deren Name mit \"Testkunde – \" beginnt, gelten als Testdaten. " +
                    "Benennen Sie einen Kunden um, um ihn zu echten Daten zu machen.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("${uiState.practiceCustomerCount} Testkunde(n) vorhanden.", style = MaterialTheme.typography.titleMedium)

            if (uiState.isLocked) {
                Text(
                    "Da bereits eine echte Rechnung abgeschlossen wurde, ist das Löschen aller Testdaten " +
                        "auf diesem Gerät dauerhaft nicht mehr möglich.",
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Button(
                    onClick = viewModel::wipeAllPracticeData,
                    enabled = uiState.practiceCustomerCount > 0,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Alle Testdaten löschen")
                }
            }

            uiState.deletedCount?.let { count ->
                Text("$count Testkunde(n) gelöscht.", style = MaterialTheme.typography.bodyMedium)
            }
            uiState.errorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
