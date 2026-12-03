package de.hanseat.app.backup

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.hanseat.app.HanseatApplication
import java.time.Duration

/**
 * §2.5: "a periodic background job roughly once every 24 hours, constrained only to 'battery not
 * low', with the operating system choosing the exact time; registered once and kept (not
 * re-registered on every app start)." Reads its destination/password from [AppContainer]'s
 * current settings each run, so it always reflects whatever the user last configured.
 */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as HanseatApplication).container
        val settings = container.settingsRepository.getAppSettings() ?: return Result.success()
        val destinationUri = settings.backupDestinationUri?.let { Uri.parse(it) }
        val password = if (settings.backupEncryptionEnabled) container.backupPasswordStore.get() else null

        return try {
            container.backupManager.createBackup(destinationUri, password)
            container.settingsRepository.updateAppSettings(settings.copy(lastSuccessfulBackupAtEpochSeconds = java.time.Instant.now().epochSecond))
            Result.success()
        } catch (e: Exception) {
            container.settingsRepository.updateAppSettings(settings.copy(lastBackupFailedAtEpochSeconds = java.time.Instant.now().epochSecond))
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "daily_backup"

        fun registerOnce(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val request = PeriodicWorkRequestBuilder<BackupWorker>(Duration.ofHours(24))
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
