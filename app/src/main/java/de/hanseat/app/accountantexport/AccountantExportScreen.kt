package de.hanseat.app.accountantexport

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountantExportScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: AccountantExportViewModel = viewModel(
        factory = viewModelFactory { initializer { AccountantExportViewModel(container.accountantExportManager) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.readyToShare) {
        uiState.readyToShare?.let { (uri, fileName) ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Export für Steuerberater teilen"))
            viewModel.shareHandled()
        }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Export für Steuerberater") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Erstellt eine ZIP-Datei mit allen ausgestellten Rechnungen im gewählten Zeitraum " +
                    "(als PDF und als CSV-Listen), Zahlungen und empfangenen E-Rechnungen — zur " +
                    "Weitergabe an Steuerberater oder Buchhaltung.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = uiState.fromInput,
                onValueChange = viewModel::onFromChange,
                label = { Text("Von (JJJJ-MM-TT)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = uiState.toInput,
                onValueChange = viewModel::onToChange,
                label = { Text("Bis (JJJJ-MM-TT)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            uiState.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = viewModel::export, modifier = Modifier.fillMaxWidth()) {
                Text(if (uiState.isWorking) "Wird erstellt…" else "Export erstellen und teilen")
            }
        }
    }
}
