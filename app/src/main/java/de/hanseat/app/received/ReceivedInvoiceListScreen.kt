package de.hanseat.app.received

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** [importUri] (if set) is a file the app was opened with — imported once, automatically, on arrival. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivedInvoiceListScreen(importUri: String? = null, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: ReceivedInvoiceListViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ReceivedInvoiceListViewModel(container.receivedInvoiceRepository, container.exportLogWriter) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(importUri) {
        importUri?.let { viewModel.importFromUri(context, Uri.parse(it)) }
    }
    LaunchedEffect(uiState.originalToShare) {
        uiState.originalToShare?.let { (uri, mimeType) ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Original teilen"))
            viewModel.originalShareHandled()
        }
    }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importFromUri(context, it) }
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Empfangene E-Rechnungen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { pickFile.launch(arrayOf("application/xml", "text/xml", "application/pdf")) }) {
                Icon(Icons.Default.Add, contentDescription = "Datei importieren")
            }
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            uiState.errorMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
            }
            items(uiState.invoices, key = { it.id }) { invoice ->
                ListItem(
                    headlineContent = { Text("${invoice.sellerName} · ${invoice.number}") },
                    supportingContent = {
                        Text("${invoice.issueDate.format(dateFormatter)} · ${invoice.total} ${invoice.currency}${if (invoice.isCreditNote) " · Gutschrift" else ""}")
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Checkbox(checked = invoice.isPaid, onCheckedChange = { viewModel.setPaid(invoice, it) })
                            TextButton(onClick = { viewModel.shareOriginal(context, invoice) }) {
                                Text("Original teilen")
                            }
                            IconButton(onClick = { viewModel.delete(invoice) }) {
                                Icon(Icons.Default.Close, contentDescription = "Löschen")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
