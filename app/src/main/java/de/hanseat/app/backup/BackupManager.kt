package de.hanseat.app.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import de.hanseat.app.AppContainer
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.core.model.BackupContainer
import de.hanseat.core.model.BackupCrypto
import de.hanseat.core.model.BackupManifest
import de.hanseat.core.model.BackupRestoreComparison
import de.hanseat.core.model.SafeZip
import java.io.File
import java.security.MessageDigest
import java.time.Instant

data class BackupResult(val skippedNoChanges: Boolean, val fileName: String?)

data class RestorePreview(val manifest: BackupManifest, val comparison: BackupRestoreComparison, val decryptedZipBytes: ByteArray)

class WrongBackupPasswordException : RuntimeException("falsches Passwort oder beschädigte Sicherung")
class BackupRequiresPasswordException : RuntimeException("diese Sicherung ist verschlüsselt — ein Passwort wird benötigt")
class BackupMissingDatabaseException : RuntimeException("Sicherung enthält keine Datenbank")
class BackupMissingManifestException : RuntimeException("Sicherung enthält kein manifest.json")
class BackupTooNewException : RuntimeException("diese Sicherung wurde mit einer neueren App-Version erstellt — bitte die App zuerst aktualisieren")

/**
 * §2.5: orchestrates a full backup/restore cycle — the raw database file (checkpointed first so
 * the copy is complete), stored attachments, and a readable manifest, optionally AES-256-GCM
 * encrypted. Everything pure enough to unit-test (the crypto, the container framing, the
 * zip-bomb guard, the manifest) lives in core:model; this class is the file/Context plumbing
 * around it, same as every other "touches real files" class in this app (`PdfFileSharing`,
 * `ExportLogWriter`).
 */
class BackupManager(
    private val context: Context,
    private val appContainer: AppContainer,
    private val exportLogWriter: ExportLogWriter,
) {
    /** Generous for a single-device small-business app's data — just enough to refuse a "zip bomb". */
    private val maxDecompressedBytes = 500L * 1024 * 1024
    private val attachmentDirNames = listOf("retroactive_attachments", "e_invoices")
    private val backupFilePrefix = "hanseat-backup-"
    private val localBackupsDir: File get() = File(context.filesDir, "backups").apply { mkdirs() }
    private val statePrefs get() = context.getSharedPreferences("backup_state", Context.MODE_PRIVATE)

    fun localBackups(): List<File> = localBackupsDir.listFiles()?.sortedByDescending { it.name } ?: emptyList()

    /**
     * @param bypassChangeCheck §2.5's restore-safety copy must "always" be taken, unlike an
     * ordinary scheduled/manual backup, which should skip writing when nothing has changed.
     */
    suspend fun createBackup(destinationFolderUri: Uri?, password: String?, bypassChangeCheck: Boolean = false): BackupResult {
        val built = buildBackupBytes(password)
        if (!bypassChangeCheck && statePrefs.getString(LAST_DB_HASH_KEY, null) == built.dbHash) {
            return BackupResult(skippedNoChanges = true, fileName = null)
        }

        val fileName = "$backupFilePrefix${Instant.now().epochSecond}.${built.extension}"
        writeLocalCopy(fileName, built.bytes)
        destinationFolderUri?.let { writeExternalCopy(it, fileName, built.bytes) }
        statePrefs.edit().putString(LAST_DB_HASH_KEY, built.dbHash).apply()
        exportLogWriter.append(action = "backup_created", detail = fileName, fileBytes = built.bytes)
        return BackupResult(skippedNoChanges = false, fileName = fileName)
    }

    suspend fun previewRestore(fileBytes: ByteArray, password: String?): RestorePreview {
        val zipBytes = decryptIfNeeded(fileBytes, password)
        val entries = SafeZip.extractEntries(zipBytes, maxDecompressedBytes)
        val manifestJson = entries["manifest.json"]?.toString(Charsets.UTF_8) ?: throw BackupMissingManifestException()
        val manifest = BackupManifest.fromJson(manifestJson)
        if (manifest.formatVersion > BackupManifest.CURRENT_FORMAT_VERSION) throw BackupTooNewException()
        val comparison = appContainer.backupRepository.compareToCurrent(manifest)
        return RestorePreview(manifest, comparison, zipBytes)
    }

    /**
     * Actually replaces the device's data — only call after the caller has shown [RestorePreview]
     * and the user has confirmed. Per §2.5: always takes a local safety copy of the pre-restore
     * state first, replaces the database and attachments outright (never merges), and skips the
     * export log entirely — it's included in a backup for completeness but a restore must never
     * erase log history that happened after that backup was made.
     */
    suspend fun commitRestore(preview: RestorePreview) {
        createBackup(destinationFolderUri = null, password = null, bypassChangeCheck = true)

        val entries = SafeZip.extractEntries(preview.decryptedZipBytes, maxDecompressedBytes)
        val dbBytes = entries["database.db"] ?: throw BackupMissingDatabaseException()

        appContainer.closeDatabaseForRestore()
        val dbFile = appContainer.databaseFile()
        dbFile.writeBytes(dbBytes)
        // The restored file is already a complete, checkpointed snapshot — a stale WAL/SHM
        // sidecar from the PREVIOUS database would replay old changes back over it if left in place.
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()

        attachmentDirNames.forEach { dirName -> File(context.filesDir, dirName).deleteRecursively() }
        entries.forEach { (name, bytes) ->
            if (name.startsWith(ATTACHMENTS_PREFIX)) {
                val target = File(context.filesDir, name.removePrefix(ATTACHMENTS_PREFIX))
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
            }
        }

        exportLogWriter.recordRestore()
    }

    private data class BuiltBackup(val bytes: ByteArray, val extension: String, val dbHash: String)

    private suspend fun buildBackupBytes(password: String?): BuiltBackup {
        appContainer.checkpointDatabase()
        val dbBytes = appContainer.databaseFile().readBytes()
        val dbHash = sha256Hex(dbBytes)

        val entries = mutableMapOf<String, ByteArray>()
        entries["database.db"] = dbBytes
        attachmentDirNames.forEach { dirName ->
            val dir = File(context.filesDir, dirName)
            if (dir.exists()) {
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    entries["$ATTACHMENTS_PREFIX$dirName/${file.name}"] = file.readBytes()
                }
            }
        }
        entries["export_log.txt"] = exportLogWriter.readLines().joinToString("\n").toByteArray()
        entries["manifest.json"] = appContainer.backupRepository.currentManifest().toJson().toByteArray()

        val zipBytes = SafeZip.createZip(entries)
        return if (password != null) {
            BuiltBackup(BackupContainer.write(BackupCrypto.encrypt(zipBytes, password)), "rabk", dbHash)
        } else {
            BuiltBackup(zipBytes, "zip", dbHash)
        }
    }

    private fun decryptIfNeeded(fileBytes: ByteArray, password: String?): ByteArray {
        val looksEncrypted = fileBytes.size >= MAGIC_LENGTH &&
            fileBytes.copyOfRange(0, MAGIC_LENGTH).toString(Charsets.US_ASCII) == CONTAINER_MAGIC
        if (!looksEncrypted) return fileBytes
        if (password == null) throw BackupRequiresPasswordException()
        val payload = BackupContainer.read(fileBytes)
        return try {
            BackupCrypto.decrypt(payload, password)
        } catch (e: BackupCrypto.DecryptionFailedException) {
            throw WrongBackupPasswordException()
        }
    }

    private fun writeLocalCopy(fileName: String, bytes: ByteArray) {
        File(localBackupsDir, fileName).writeBytes(bytes)
        val files = localBackupsDir.listFiles()?.filter { it.name.startsWith(backupFilePrefix) }?.sortedBy { it.name } ?: emptyList()
        pruneOldest(files, keep = LOCAL_HISTORY_SIZE) { it.delete() }
    }

    private fun writeExternalCopy(folderUri: Uri, fileName: String, bytes: ByteArray) {
        val folder = DocumentFile.fromTreeUri(context, folderUri) ?: return
        val mime = if (fileName.endsWith(".rabk")) "application/octet-stream" else "application/zip"
        val newFile = folder.createFile(mime, fileName) ?: return
        context.contentResolver.openOutputStream(newFile.uri)?.use { it.write(bytes) }

        val files = folder.listFiles().filter { it.name?.startsWith(backupFilePrefix) == true }.sortedBy { it.name }
        pruneOldest(files, keep = EXTERNAL_HISTORY_SIZE) { it.delete() }
    }

    private fun <T> pruneOldest(sortedOldestFirst: List<T>, keep: Int, delete: (T) -> Unit) {
        if (sortedOldestFirst.size > keep) sortedOldestFirst.take(sortedOldestFirst.size - keep).forEach(delete)
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        private const val LAST_DB_HASH_KEY = "last_db_hash"
        private const val LOCAL_HISTORY_SIZE = 5
        private const val EXTERNAL_HISTORY_SIZE = 10
        private const val ATTACHMENTS_PREFIX = "attachments/"
        private const val CONTAINER_MAGIC = "HANSRABK"
        private const val MAGIC_LENGTH = 8
    }
}
