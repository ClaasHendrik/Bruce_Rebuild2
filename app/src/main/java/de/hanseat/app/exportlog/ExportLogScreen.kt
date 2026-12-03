package de.hanseat.app.exportlog

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import de.hanseat.core.model.ExportLog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportLogScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: ExportLogViewModel = viewModel(
        factory = viewModelFactory { initializer { ExportLogViewModel(container.exportLogWriter) } },
    )
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Export-Protokoll") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold

        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Notfall- und forensisches Werkzeug: fälschungssicher nicht, aber jede Veränderung ist erkennbar. " +
                        "Zeichnet jede herausgegebene Datei, jede Sicherung/Wiederherstellung, jede empfangene " +
                        "E-Rechnung und jede Löschung von Testdaten auf.",
                    style = MaterialTheme.typography.bodySmall,
                )
                when (val verification = uiState.verification) {
                    is ExportLog.VerificationResult.Valid ->
                        Text(
                            "Protokoll vollständig und unverändert (${verification.entryCount} Einträge)",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    is ExportLog.VerificationResult.Broken ->
                        Text(
                            "Kette unterbrochen ab Zeile ${verification.atLineNumber} — ein Eintrag wurde verändert oder gelöscht",
                            color = MaterialTheme.colorScheme.error,
                        )
                    null -> {}
                }
                TextButton(onClick = {
                    val uri = viewModel.shareAsTextFile()
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Protokoll teilen"))
                }) {
                    Text("Als .txt teilen")
                }
            }
            HorizontalDivider()
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(uiState.entries.asReversed()) { entry ->
                    ListItem(
                        headlineContent = { Text(entry.action) },
                        supportingContent = { Text("${entry.timestamp} · ${entry.detail}") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
