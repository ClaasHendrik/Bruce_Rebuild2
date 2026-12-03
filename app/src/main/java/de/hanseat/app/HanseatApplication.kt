package de.hanseat.app

import android.app.Application
import de.hanseat.app.backup.BackupWorker
import de.hanseat.app.pdf.PdfFileSharing

class HanseatApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        BackupWorker.registerOnce(this)
        PdfFileSharing.clearCache(this)
    }
}
