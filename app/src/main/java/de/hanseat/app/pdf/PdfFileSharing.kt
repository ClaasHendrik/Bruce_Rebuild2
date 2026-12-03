package de.hanseat.app.pdf

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** §2.4: writes a generated PDF into the app's cache so it can be handed to a share sheet or printer as a real file. */
object PdfFileSharing {
    fun writeToCache(context: Context, bytes: ByteArray, fileName: String): Uri {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** §A.10: these are share/print scratch copies, not a source of truth — never let one outlive the process that made it. */
    fun clearCache(context: Context) {
        File(context.cacheDir, "pdfs").deleteRecursively()
    }
}
