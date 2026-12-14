package com.mmstudio.relluma.backup

import com.mmstudio.relluma.i18n.tr

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mmstudio.relluma.RellumaApp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Saves a backup file into a folder the user picked, daily or weekly,
 * keeping the newest [KEEP] backups and deleting older ones.
 */
object AutoBackup {
    private const val PERIODIC = "relluma_auto_backup"
    private const val NOW = "relluma_backup_now"
    const val KEEP = 4

    fun schedule(ctx: Context) {
        val prefs = (ctx.applicationContext as RellumaApp).prefs
        val wm = WorkManager.getInstance(ctx)
        if (!prefs.autoBackupEnabled || prefs.autoBackupFolder == null) {
            wm.cancelUniqueWork(PERIODIC)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(prefs.autoBackupDays.toLong().coerceAtLeast(1), TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
        )
    }

    /** Readable name of the picked folder, e.g. "Relluma backups". */
    fun folderName(ctx: Context, uri: String?): String? =
        uri?.let { runCatching { DocumentFile.fromTreeUri(ctx, Uri.parse(it))?.name }.getOrNull() }
}

class AutoBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as RellumaApp
        val prefs = app.prefs
        val folder = prefs.autoBackupFolder ?: return Result.success()
        return try {
            val dir = DocumentFile.fromTreeUri(app, Uri.parse(folder))
            if (dir == null || !dir.canWrite()) throw IllegalStateException(tr("The backup folder can't be opened. Choose it again in Settings."))
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm"))
            val file = dir.createFile("application/zip", "Relluma-backup-$stamp.zip")
                ?: throw IllegalStateException(tr("Couldn't create a file in the backup folder."))
            BackupManager.backup(app, app.db, prefs, file.uri)

            // Keep only the newest backups.
            dir.listFiles()
                .filter { f -> f.name?.let { it.startsWith("Relluma-backup-") && it.endsWith(".zip") } == true }
                .sortedByDescending { it.lastModified() }
                .drop(AutoBackup.KEEP)
                .forEach { it.delete() }

            prefs.lastAutoBackupAt = System.currentTimeMillis()
            prefs.lastAutoBackupError = null
            Result.success()
        } catch (e: Exception) {
            prefs.lastAutoBackupError = e.message ?: tr("Backup failed")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
