package de.hanseat.app.exportlog

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import de.hanseat.core.model.ExportLog
import java.io.File
import java.time.Instant

/**
 * §2.15: the hidden, append-only export log — a plain-text file in app-private storage, so a
 * backup includes it unchanged and a restore can skip it. Everything hashing/chaining/parsing
 * related lives in [ExportLog] (core:model, unit-testable without Android); this class is just
 * the file I/O, which needs [Context] the same way every other "hand a file out" case in this
 * app does (see `PdfFileSharing`). "Logging must never break an export" (§2.15): every append
 * swallows its own failure.
 */
class ExportLogWriter(private val context: Context) {
    private val file: File get() = File(context.filesDir, "export_log/log.txt").apply { parentFile?.mkdirs() }

    fun append(action: String, detail: String, fileBytes: ByteArray? = null) {
        try {
            val fileHash = fileBytes?.let { ExportLog.sha256Hex(it) }
            val previousChainValue = readLines().lastOrNull()?.let { ExportLog.chainValueOf(it) } ?: ExportLog.genesisChainValue()
            val line = ExportLog.buildLine(Instant.now().toString(), action, detail, fileHash, previousChainValue)
            file.appendText(line + "\n")
        } catch (_: Exception) {
            // §2.15's own rule: a logging failure must never surface to the user or block the export it logs.
        }
    }

    /** §2.15: a restore skips the log file itself, then appends this marker so earlier history survives. */
    fun recordRestore() = append(action = "restore", detail = "Wiederherstellung")

    fun readLines(): List<String> = if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()

    fun verify(): ExportLog.VerificationResult = ExportLog.verify(readLines())

    fun shareAsTextFile(): Uri {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri
    }
}
