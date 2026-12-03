package de.hanseat.app.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import de.hanseat.app.exportlog.ExportLogWriter
import de.hanseat.core.data.AnonymizedExportRepository
import de.hanseat.core.data.BackupRepository
import de.hanseat.core.data.HanseatDatabase
import de.hanseat.core.model.BackupManifest
import de.hanseat.core.model.SafeZip
import java.io.File
import java.time.Instant

/**
 * §2.18: builds the "anonymised support copy" — a backup-format ZIP, always unencrypted, with
 * personal data removed per [de.hanseat.core.data.Anonymization]'s rules. Never touches the live
 * database: checkpoints and copies the live `.db` file first (same reasoning as [BackupManager]),
 * opens that COPY as its own temporary [HanseatDatabase], scrubs it in place, runs `VACUUM` with
 * `secure_delete` so no pre-scrub text survives in a freed page, then zips the result.
 */
class SupportCopyManager(
    private val context: Context,
    private val appContainer: de.hanseat.app.AppContainer,
    private val exportLogWriter: ExportLogWriter,
) {
    suspend fun buildZip(): ByteArray {
        appContainer.checkpointDatabase()
        val liveDbBytes = appContainer.databaseFile().readBytes()

        val tempDbFile = File(context.cacheDir, "support_copy_${Instant.now().epochSecond}.db")
        tempDbFile.writeBytes(liveDbBytes)
        File(tempDbFile.path + "-wal").delete()
        File(tempDbFile.path + "-shm").delete()

        val tempDb = Room.databaseBuilder(context, HanseatDatabase::class.java, tempDbFile.absolutePath).build()
        val manifest: BackupManifest
        try {
            AnonymizedExportRepository(tempDb).anonymizeInPlace()
            val writableDb = tempDb.openHelper.writableDatabase
            writableDb.execSQL("PRAGMA secure_delete = ON")
            manifest = BackupRepository(tempDb.invoiceDao(), tempDb.customerDao(), tempDb.businessProfileDao()).currentManifest()
            writableDb.execSQL("VACUUM")
        } finally {
            tempDb.close()
        }

        val anonymizedDbBytes = tempDbFile.readBytes()
        tempDbFile.delete()
        File(tempDbFile.path + "-wal").delete()
        File(tempDbFile.path + "-shm").delete()

        val entries = mapOf(
            "database.db" to anonymizedDbBytes,
            "manifest.json" to manifest.toJson().toByteArray(Charsets.UTF_8),
            "Liesmich.txt" to README.toByteArray(Charsets.UTF_8),
        )
        val zipBytes = SafeZip.createZip(entries)
        exportLogWriter.append(action = "support_copy_created", detail = "Anonymisierte Support-Kopie", fileBytes = zipBytes)
        return zipBytes
    }

    fun shareZip(bytes: ByteArray, fileName: String): Uri {
        val dir = File(context.cacheDir, "support_copies").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    companion object {
        private val README = """
        Hanseat – anonymisierte Support-Kopie

        Diese Datei enthält eine Kopie der App-Datenbank zur Fehlersuche durch den Support, mit
        entfernten personenbezogenen Daten:
        - Kundennamen wurden durch "Kunde 1", "Kunde 2" usw. ersetzt.
        - Adressen, Telefonnummern, E-Mail-Adressen, USt-IdNrn. und Notizen wurden entfernt.
        - Die auf Rechnungen eingefrorenen Kunden- und Firmendaten sowie eingescannte Anhänge
          wurden entfernt.
        - Die eigenen Firmen-, Bank- und Steuerdaten wurden durch Beispielwerte ersetzt.
        - Empfangene E-Rechnungen (Daten eines Dritten) wurden vollständig entfernt.

        Unverändert bleiben: Produkte, Beträge, Rechnungsnummern und Datumsangaben — sowie frei
        eingegebener Text in Rechnungspositionen (Beschreibungen), da dieser nicht automatisch
        erkannt werden kann. Bitte vor der Weitergabe prüfen, ob dort versehentlich etwas
        Persönliches eingetragen wurde.
        """.trimIndent()
    }
}
