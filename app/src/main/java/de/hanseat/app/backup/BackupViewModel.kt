package de.hanseat.app.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.hanseat.core.data.SettingsRepository
import de.hanseat.core.model.AppSettings
import de.hanseat.core.model.BackupCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class BackupUiState(
    val destinationUri: String? = null,
    val encryptionEnabled: Boolean = true,
    val hasStoredPassword: Boolean = false,
    val lastSuccessfulBackupAtEpochSeconds: Long? = null,
    val lastBackupFailedAtEpochSeconds: Long? = null,
    val localBackups: List<String> = emptyList(),
    val isWorking: Boolean = false,
    val message: String? = null,
    val restorePreview: RestorePreview? = null,
    val pendingRestoreBytes: ByteArray? = null,
)

/** §2.5: manual "back up now", destination/password setup, and the restore flow's confirmation step. */
class BackupViewModel(
    private val backupManager: BackupManager,
    private val settingsRepository: SettingsRepository,
    private val passwordStore: BackupPasswordStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettings()
            _uiState.update {
                it.copy(
                    destinationUri = settings?.backupDestinationUri,
                    encryptionEnabled = settings?.backupEncryptionEnabled ?: true,
                    hasStoredPassword = passwordStore.get() != null,
                    lastSuccessfulBackupAtEpochSeconds = settings?.lastSuccessfulBackupAtEpochSeconds,
                    lastBackupFailedAtEpochSeconds = settings?.lastBackupFailedAtEpochSeconds,
                    localBackups = backupManager.localBackups().map { f -> f.name },
                )
            }
        }
    }

    /** Called right after the user picks a destination folder via the system picker (§2.5: "prompt immediately for a password"). */
    fun onDestinationChosen(uri: Uri, takePersisted: () -> Unit) {
        takePersisted()
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettings() ?: AppSettings()
            settingsRepository.updateAppSettings(settings.copy(backupDestinationUri = uri.toString()))
            refresh()
        }
    }

    fun onSetPassword(password: String) {
        if (!BackupCrypto.isPasswordLongEnough(password)) {
            _uiState.update { it.copy(message = "Das Passwort muss mindestens ${BackupCrypto.MIN_PASSWORD_LENGTH} Zeichen lang sein.") }
            return
        }
        passwordStore.save(password)
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettings() ?: AppSettings()
            settingsRepository.updateAppSettings(settings.copy(backupEncryptionEnabled = true))
            refresh()
        }
    }

    /** §2.5: turning encryption off requires a deliberate, informed choice — the screen shows the warning, this just applies it. */
    fun onDisableEncryption() {
        passwordStore.save(null)
        viewModelScope.launch {
            val settings = settingsRepository.getAppSettings() ?: AppSettings()
            settingsRepository.updateAppSettings(settings.copy(backupEncryptionEnabled = false))
            refresh()
        }
    }

    fun backUpNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, message = null) }
            try {
                val settings = settingsRepository.getAppSettings()
                val destination = settings?.backupDestinationUri?.let { Uri.parse(it) }
                val password = if (settings?.backupEncryptionEnabled == true) passwordStore.get() else null
                val result = backupManager.createBackup(destination, password)
                settingsRepository.updateAppSettings(
                    (settings ?: AppSettings()).copy(lastSuccessfulBackupAtEpochSeconds = Instant.now().epochSecond),
                )
                val message = if (result.skippedNoChanges) {
                    "Keine Änderungen seit der letzten Sicherung — es wurde nichts Neues gesichert."
                } else {
                    "Sicherung erfolgreich: ${result.fileName}"
                }
                _uiState.update { it.copy(isWorking = false, message = message) }
                refresh()
            } catch (e: Exception) {
                val settings = settingsRepository.getAppSettings() ?: AppSettings()
                settingsRepository.updateAppSettings(settings.copy(lastBackupFailedAtEpochSeconds = Instant.now().epochSecond))
                _uiState.update { it.copy(isWorking = false, message = "Sicherung fehlgeschlagen: ${e.message}") }
            }
        }
    }

    fun previewRestore(fileBytes: ByteArray, password: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, message = null) }
            try {
                val preview = backupManager.previewRestore(fileBytes, password)
                _uiState.update { it.copy(isWorking = false, restorePreview = preview, pendingRestoreBytes = fileBytes) }
            } catch (e: BackupRequiresPasswordException) {
                _uiState.update { it.copy(isWorking = false, message = "Diese Sicherung ist verschlüsselt — bitte Passwort eingeben.") }
            } catch (e: WrongBackupPasswordException) {
                _uiState.update { it.copy(isWorking = false, message = "Falsches Passwort oder beschädigte Sicherung.") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isWorking = false, message = "Sicherung konnte nicht gelesen werden: ${e.message}") }
            }
        }
    }

    fun cancelRestorePreview() {
        _uiState.update { it.copy(restorePreview = null, pendingRestoreBytes = null) }
    }

    /** The caller must show the warning from [BackupUiState.restorePreview]'s comparison before calling this. */
    fun confirmRestore(onRestored: () -> Unit) {
        val preview = _uiState.value.restorePreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            backupManager.commitRestore(preview)
            onRestored()
        }
    }
}
