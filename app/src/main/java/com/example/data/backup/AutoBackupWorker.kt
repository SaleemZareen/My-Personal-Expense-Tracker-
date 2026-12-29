package com.example.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferences
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object BackupFrequency {
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"

    val all = listOf(DAILY, WEEKLY, MONTHLY)

    fun label(value: String): String = when (value) {
        DAILY -> "Daily"
        MONTHLY -> "Monthly"
        else -> "Weekly"
    }

    fun intervalDays(value: String): Long = when (value) {
        DAILY -> 1L
        MONTHLY -> 30L
        else -> 7L
    }
}

/**
 * Background WorkManager worker for optional automatic encrypted Google Drive backups.
 * Runs silently without interrupting app usage and never modifies or deletes local data.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferences(applicationContext)
        val settings = prefs.settings.first()
        if (!settings.autoBackupEnabled || settings.googleAccountId.isBlank()) {
            return Result.success()
        }

        val vault = LocalKeystoreSecretVault.forContext(applicationContext)
        val recoveryPassword = vault.readSecret()
        if (recoveryPassword == null || settings.backupPasswordVerifier.isBlank()) {
            prefs.recordDriveBackupResult(
                timestampMillis = 0L,
                status = "Auto-backup paused: set a backup recovery password in Settings → Google Backup"
            )
            return Result.success()
        }

        val accountEmail = settings.googleEmail.ifBlank { settings.googleAccountId }
        return try {
            when (val auth = GoogleAuthManager.authorizeDriveFileScope(applicationContext, accountEmail)) {
                is DriveAuthResult.Authorized -> {
                    val db = AppDatabase.getInstance(applicationContext)
                    val coordinator = DriveBackupCoordinator.forContext(applicationContext, db)
                    val outcome = coordinator.performPortableBackupToDrive(
                        accessToken = auth.accessToken,
                        ownerAccountId = settings.googleAccountId,
                        ownerEmail = settings.googleEmail,
                        recoveryPassword = recoveryPassword,
                        preferences = prefs,
                        settingsSnapshot = settings
                    )
                    if (outcome.success) {
                        val next = System.currentTimeMillis() +
                            TimeUnit.DAYS.toMillis(BackupFrequency.intervalDays(settings.autoBackupFrequency))
                        prefs.setAutoBackupSettings(
                            enabled = settings.autoBackupEnabled,
                            frequency = settings.autoBackupFrequency,
                            wifiOnly = settings.autoBackupWifiOnly,
                            nextMillis = next
                        )
                        Result.success()
                    } else {
                        Result.retry()
                    }
                }
                is DriveAuthResult.NeedsConsent -> {
                    prefs.recordDriveBackupResult(
                        timestampMillis = 0L,
                        status = "Re-authorization needed in Settings → Google Backup"
                    )
                    Result.success()
                }
                is DriveAuthResult.Error -> {
                    prefs.recordDriveBackupResult(
                        timestampMillis = 0L,
                        status = "Auto-backup skipped: ${auth.message}"
                    )
                    Result.retry()
                }
            }
        } finally {
            recoveryPassword.fill('\u0000')
        }
    }

    companion object {
        private const val WORK_NAME = "mfm_auto_google_drive_backup"

        fun schedule(
            context: Context,
            enabled: Boolean,
            frequency: String,
            wifiOnly: Boolean
        ): Long {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return 0L
            }
            val days = BackupFrequency.intervalDays(frequency)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<AutoBackupWorker>(days, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setInitialDelay(days, TimeUnit.DAYS)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            return System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)
        }
    }
}
