package de.hanseat.app.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import de.hanseat.core.ui.theme.HanseatTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.hanseat.app.LocalAppContainer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.system.exitProcess

private val timestampFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun formatEpochSeconds(seconds: Long?): String =
    seconds?.let { Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).format(timestampFormatter) } ?: "–"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, onOpenExportLog: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val viewModel: BackupViewModel = viewModel(
        factory = viewModelFactory {
            initializer { BackupViewModel(container.backupManager, container.settingsRepository, container.backupPasswordStore) }
        },
    )
    val uiState by viewModel.uiState.collectAsState()

    val supportCopyViewModel: SupportCopyViewModel = viewModel(
        factory = viewModelFactory { initializer { SupportCopyViewModel(container.supportCopyManager) } },
    )
    val supportCopyUiState by supportCopyViewModel.uiState.collectAsState()
    LaunchedEffect(supportCopyUiState.readyToShare) {
        supportCopyUiState.readyToShare?.let { (uri, fileName) ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Support-Kopie teilen"))
            supportCopyViewModel.shareHandled()
        }
    }

    var passwordInput by rememberSaveable { mutableStateOf("") }
    var restorePasswordInput by rememberSaveable { mutableStateOf("") }
    var showDisableEncryptionWarning by remember { mutableStateOf(false) }
    var restartNeeded by remember { mutableStateOf(false) }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let {
            viewModel.onDestinationChosen(it) {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
    }
    val pickRestoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            val bytes = context.contentResolver.openInputStream(it)?.use { stream -> stream.readBytes() }
            if (bytes != null) viewModel.previewRestore(bytes, restorePasswordInput.ifBlank { null })
        }
    }

    if (restartNeeded) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Wiederherstellung abgeschlossen") },
            text = { Text("Die Daten wurden ersetzt. Bitte die App jetzt schließen und erneut öffnen.") },
            confirmButton = { Button(onClick = { exitProcess(0) }) { Text("App schließen") } },
        )
    }

    uiState.restorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRestorePreview,
            title = { Text("Sicherung wiederherstellen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sicherung vom ${formatEpochSeconds(preview.manifest.createdAtEpochSeconds)}")
                    Text("Kunden: ${preview.comparison.backupCustomerCount} (aktuell: ${preview.comparison.currentCustomerCount})")
                    Text(
                        "Abgeschlossene Rechnungen: ${preview.comparison.backupFinalizedInvoiceCount} " +
                            "(aktuell: ${preview.comparison.currentFinalizedInvoiceCount})",
                    )
                    Text("Letzte Rechnungsnummer: ${preview.manifest.lastInvoiceNumber ?: "–"}")
                    if (preview.comparison.wouldLoseFinalizedInvoices) {
                        Text(
                            "Achtung: Das Gerät enthält mehr abgeschlossene Rechnungen als diese Sicherung. " +
                                "Diese würden beim Wiederherstellen verloren gehen.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text("Alle aktuellen Daten werden ersetzt. Eine Sicherheitskopie des jetzigen Zustands wird vorher angelegt.")
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestore { restartNeeded = true } }) { Text("Wiederherstellen") }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelRestorePreview) { Text("Abbrechen") } },
        )
    }

    Scaffold(
        topBar = {
            HanseatTopAppBar(
                title = { Text("Datensicherung") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ziel", style = MaterialTheme.typography.titleMedium)
                    Text(uiState.destinationUri ?: "Noch kein Ziel ausgewählt")
                    OutlinedButton(onClick = { pickFolder.launch(null) }) { Text("Ordner auswählen") }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Verschlüsselung", style = MaterialTheme.typography.titleMedium)
                    if (uiState.encryptionEnabled) {
                        Text(if (uiState.hasStoredPassword) "Passwort gesetzt" else "Noch kein Passwort gesetzt")
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Neues Passwort (mind. 10 Zeichen)") },
                            singleLine = true,
                        )
                        Button(onClick = { viewModel.onSetPassword(passwordInput); passwordInput = "" }) {
                            Text("Passwort speichern")
                        }
                        TextButton(onClick = { showDisableEncryptionWarning = true }) { Text("Verschlüsselung ausschalten") }
                    } else {
                        Text("Verschlüsselung ist ausgeschaltet — die Sicherung ist für jeden lesbar, der die Datei hat.", color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { viewModel.onSetPassword(passwordInput); passwordInput = "" }) { Text("Verschlüsselung wieder einschalten") }
                    }
                }
            }
            if (showDisableEncryptionWarning) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Ohne Verschlüsselung kann jeder, der Zugriff auf die Sicherungsdatei erhält, " +
                                "alle Kunden- und Rechnungsdaten lesen. Wirklich ausschalten?",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = { viewModel.onDisableEncryption(); showDisableEncryptionWarning = false }) {
                            Text("Ja, ausschalten")
                        }
                        TextButton(onClick = { showDisableEncryptionWarning = false }) { Text("Abbrechen") }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Letzte Sicherung: ${formatEpochSeconds(uiState.lastSuccessfulBackupAtEpochSeconds)}")
                    if (uiState.lastBackupFailedAtEpochSeconds != null) {
                        Text(
                            "Letzter Fehlschlag: ${formatEpochSeconds(uiState.lastBackupFailedAtEpochSeconds)}",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(onClick = viewModel::backUpNow, modifier = Modifier.fillMaxWidth()) {
                        Text(if (uiState.isWorking) "Wird gesichert…" else "Jetzt sichern")
                    }
                    uiState.message?.let { Text(it) }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Wiederherstellen", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = restorePasswordInput,
                        onValueChange = { restorePasswordInput = it },
                        label = { Text("Passwort (falls verschlüsselt)") },
                        singleLine = true,
                    )
                    OutlinedButton(onClick = { pickRestoreFile.launch(arrayOf("*/*")) }) { Text("Sicherungsdatei auswählen") }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Lokaler Verlauf (letzte 5)", style = MaterialTheme.typography.titleMedium)
                    uiState.localBackups.forEach { name -> Text(name, style = MaterialTheme.typography.bodySmall) }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Anonymisierte Support-Kopie", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Entfernt Kundennamen, Adressen und eigene Firmendaten — Produkte, Beträge, " +
                            "Nummern und Datumsangaben bleiben erhalten. Frei eingegebener Text in " +
                            "Rechnungspositionen bleibt ebenfalls erhalten, da er nicht automatisch " +
                            "erkannt werden kann.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = supportCopyViewModel::build, modifier = Modifier.fillMaxWidth()) {
                        Text(if (supportCopyUiState.isWorking) "Wird erstellt…" else "Support-Kopie erstellen und teilen")
                    }
                    supportCopyUiState.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
            item {
                TextButton(onClick = onOpenExportLog) {
                    Text("Export-Protokoll (für Notfälle)", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
