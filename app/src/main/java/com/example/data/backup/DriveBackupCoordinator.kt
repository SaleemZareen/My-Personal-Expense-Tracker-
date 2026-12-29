package com.example.data.backup

import android.content.Context
import com.example.BuildConfig
import com.example.data.io.ExportBackupManager
import com.example.data.io.RestoreSummary
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserSettings
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupHistoryEntry(
    val timestampMillis: Long,
    val status: String,
    val sizeBytes: Long,
    val fileId: String,
    val accountEmail: String,
    val message: String
)

data class DriveBackupOutcome(
    val success: Boolean,
    val item: DriveBackupItem? = null,
    val message: String
)

data class DriveRestoreOutcome(
    val success: Boolean,
    val summary: RestoreSummary? = null,
    val rolledBack: Boolean = false,
    val legacyDeviceBoundFailure: Boolean = false,
    val message: String
)

data class DriveReencryptOutcome(
    val updatedCount: Int,
    val skippedLegacyCount: Int,
    val failedCount: Int,
    val message: String
)

/**
 * Coordinates complete, cross-device portable encrypted Google Drive backup & safe rollback restore:
 * 1. Consistent Room snapshot covering all tables + non-sensitive settings.
 * 2. Portable MFM_ENC_V2 AES-256-GCM encryption: per-backup random 256-bit DEK wrapped with a
 *    PBKDF2-HMAC-SHA256 KEK derived from the user's recovery password (zero Android Keystore lock-in).
 * 3. Reliable versioned Drive uploads into "My Finance Manager" folder (never deletes old backups on failure).
 * 4. Restore validates magic, version, KDF parameters, Google account owner hash, AES-GCM AAD tags,
 *    and SHA-256 checksum BEFORE touching local Room data.
 * 5. Creates a local safety snapshot before restore and rolls back cleanly if restore fails.
 * 6. Preserves restore support for legacy MFM_ENC_V1 backups on the original device, and explains
 *    clearly if a legacy device-bound backup cannot be decrypted on a different device.
 */
class DriveBackupCoordinator(
    private val db: AppDatabase,
    private val driveClient: GoogleDriveClient = GoogleDriveClient(),
    private val cipher: BackupCipher = AndroidKeystoreBackupCipher(),
    private val safetyBackupDir: File? = null,
    private val appVersion: String = safeAppVersion(),
    private val defaultKdfIterations: Int = BackupEnvelopeCodec.DEFAULT_PBKDF2_ITERATIONS
) {
    /**
     * Builds a portable cross-device encrypted MFM_ENC_V2 snapshot using the user's recovery password.
     */
    suspend fun createPortableEncryptedSnapshot(
        ownerAccountId: String,
        recoveryPassword: CharArray,
        settingsSnapshot: UserSettings? = null,
        createdAtMillis: Long = System.currentTimeMillis()
    ): Pair<ByteArray, EncryptedBackupMetadata> {
        val rawJson = ExportBackupManager.buildJsonBackup(
            db = db,
            passphrase = null,
            settingsSnapshot = settingsSnapshot
        )
        val root = JSONObject(rawJson).optJSONObject("payload") ?: JSONObject()
        val accCount = root.optJSONArray("accounts")?.length() ?: 0
        val txCount = root.optJSONArray("transactions")?.length() ?: 0
        val summary = "$accCount acc • $txCount tx"

        val sealed = BackupEnvelopeCodec.sealPortable(
            payloadJson = rawJson,
            appVersion = appVersion,
            ownerAccountId = ownerAccountId,
            recordSummary = summary,
            recoveryPassword = recoveryPassword,
            createdAtMillis = createdAtMillis,
            kdfIterations = defaultKdfIterations
        )
        val metadata = BackupEnvelopeCodec.inspectMetadata(sealed)
        return sealed to metadata
    }

    /**
     * Uploads a NEW cross-device portable encrypted backup (MFM_ENC_V2) to Google Drive.
     * Refuses to silently fall back to a device-only key if no recovery password is provided.
     */
    suspend fun performPortableBackupToDrive(
        accessToken: String,
        ownerAccountId: String,
        ownerEmail: String,
        recoveryPassword: CharArray,
        preferences: UserPreferences? = null,
        settingsSnapshot: UserSettings? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): DriveBackupOutcome {
        val pwdErr = BackupEnvelopeCodec.validateRecoveryPassword(recoveryPassword)
        if (pwdErr != null) {
            return DriveBackupOutcome(success = false, message = pwdErr)
        }
        return try {
            val (encryptedBytes, metadata) = createPortableEncryptedSnapshot(
                ownerAccountId = ownerAccountId,
                recoveryPassword = recoveryPassword,
                settingsSnapshot = settingsSnapshot,
                createdAtMillis = nowMillis
            )
            val folderId = driveClient.ensureAppFolder(accessToken)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
            val fileName = "MFM_Backup_v4_${stamp}.mfm"

            val uploaded = driveClient.uploadEncryptedBackup(
                accessToken = accessToken,
                folderId = folderId,
                fileName = fileName,
                encryptedBytes = encryptedBytes,
                metadata = metadata
            )
            val msg = "Cross-device encrypted backup uploaded (${formatBytes(uploaded.sizeBytes)})"
            preferences?.let { prefs ->
                val current = prefs.settings.first()
                val updatedHistory = appendHistory(
                    existingJson = current.backupHistoryJson,
                    entry = BackupHistoryEntry(
                        timestampMillis = nowMillis,
                        status = "SUCCESS",
                        sizeBytes = uploaded.sizeBytes,
                        fileId = uploaded.fileId,
                        accountEmail = ownerEmail,
                        message = msg
                    )
                )
                prefs.recordDriveBackupResult(nowMillis, msg, updatedHistory)
            }
            DriveBackupOutcome(success = true, item = uploaded, message = msg)
        } catch (e: DriveError) {
            recordFailure(preferences, ownerEmail, nowMillis, e.message)
            DriveBackupOutcome(success = false, message = e.message)
        } catch (e: Exception) {
            val msg = "Backup failed safely (existing backups preserved): ${e.message ?: "unexpected error"}"
            recordFailure(preferences, ownerEmail, nowMillis, msg)
            DriveBackupOutcome(success = false, message = msg)
        }
    }

    /**
     * Legacy helper retained solely for existing MFM_ENC_V1 backward-compatibility tests.
     * Production cloud uploads always use [performPortableBackupToDrive].
     */
    suspend fun createEncryptedSnapshot(
        ownerAccountId: String,
        settingsSnapshot: UserSettings? = null,
        createdAtMillis: Long = System.currentTimeMillis()
    ): Pair<ByteArray, EncryptedBackupMetadata> {
        val rawJson = ExportBackupManager.buildJsonBackup(
            db = db,
            passphrase = null,
            settingsSnapshot = settingsSnapshot
        )
        val root = JSONObject(rawJson).optJSONObject("payload") ?: JSONObject()
        val accCount = root.optJSONArray("accounts")?.length() ?: 0
        val txCount = root.optJSONArray("transactions")?.length() ?: 0
        val summary = "$accCount acc • $txCount tx"

        val sealed = BackupEnvelopeCodec.seal(
            payloadJson = rawJson,
            appVersion = appVersion,
            ownerAccountId = ownerAccountId,
            recordSummary = summary,
            cipher = cipher,
            createdAtMillis = createdAtMillis
        )
        val metadata = BackupEnvelopeCodec.inspectMetadata(sealed)
        return sealed to metadata
    }

    suspend fun performBackupToDrive(
        accessToken: String,
        ownerAccountId: String,
        ownerEmail: String,
        preferences: UserPreferences? = null,
        settingsSnapshot: UserSettings? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): DriveBackupOutcome {
        return try {
            val (encryptedBytes, metadata) = createEncryptedSnapshot(
                ownerAccountId = ownerAccountId,
                settingsSnapshot = settingsSnapshot,
                createdAtMillis = nowMillis
            )
            val folderId = driveClient.ensureAppFolder(accessToken)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
            val fileName = "MFM_Backup_${stamp}.mfm"

            val uploaded = driveClient.uploadEncryptedBackup(
                accessToken = accessToken,
                folderId = folderId,
                fileName = fileName,
                encryptedBytes = encryptedBytes,
                metadata = metadata
            )
            val msg = "Encrypted backup uploaded (${formatBytes(uploaded.sizeBytes)})"
            preferences?.let { prefs ->
                val current = prefs.settings.first()
                val updatedHistory = appendHistory(
                    existingJson = current.backupHistoryJson,
                    entry = BackupHistoryEntry(
                        timestampMillis = nowMillis,
                        status = "SUCCESS",
                        sizeBytes = uploaded.sizeBytes,
                        fileId = uploaded.fileId,
                        accountEmail = ownerEmail,
                        message = msg
                    )
                )
                prefs.recordDriveBackupResult(nowMillis, msg, updatedHistory)
            }
            DriveBackupOutcome(success = true, item = uploaded, message = msg)
        } catch (e: DriveError) {
            recordFailure(preferences, ownerEmail, nowMillis, e.message)
            DriveBackupOutcome(success = false, message = e.message)
        } catch (e: Exception) {
            val msg = "Backup failed safely (existing backups preserved): ${e.message ?: "unexpected error"}"
            recordFailure(preferences, ownerEmail, nowMillis, msg)
            DriveBackupOutcome(success = false, message = msg)
        }
    }

    suspend fun listAvailableBackups(
        accessToken: String,
        ownerAccountId: String
    ): Result<List<DriveBackupItem>> {
        return try {
            val folderId = driveClient.ensureAppFolder(accessToken)
            Result.success(driveClient.listBackupsForAccount(accessToken, folderId, ownerAccountId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restores EITHER a portable MFM_ENC_V2 backup (using recoveryPassword, works on ANY device)
     * OR a legacy MFM_ENC_V1 backup (using this device's Android Keystore cipher, same device only).
     */
    suspend fun restoreFromEncryptedBytes(
        encryptedBytes: ByteArray,
        expectedOwnerAccountId: String,
        recoveryPassword: CharArray? = null,
        preferences: UserPreferences? = null
    ): DriveRestoreOutcome {
        val detectedMode = BackupEnvelopeCodec.detectMode(encryptedBytes)
        if (detectedMode == BackupEncryptionMode.UNKNOWN) {
            return DriveRestoreOutcome(
                success = false,
                message = "Restore blocked before modifying data: Unsupported or corrupted backup format."
            )
        }

        // Step 1: Decrypt, verify owner account hash, AAD metadata tags, and SHA-256 BEFORE touching local DB
        val unsealed = try {
            when (detectedMode) {
                BackupEncryptionMode.PORTABLE_V2 -> {
                    val pwd = recoveryPassword
                        ?: return DriveRestoreOutcome(
                            success = false,
                            message = "Recovery password is required to decrypt this cross-device backup."
                        )
                    BackupEnvelopeCodec.unsealPortable(
                        envelopeBytes = encryptedBytes,
                        expectedOwnerAccountId = expectedOwnerAccountId,
                        recoveryPassword = pwd
                    )
                }
                BackupEncryptionMode.LEGACY_KEYSTORE_V1 -> {
                    BackupEnvelopeCodec.unseal(
                        envelopeBytes = encryptedBytes,
                        expectedOwnerAccountId = expectedOwnerAccountId,
                        cipher = cipher
                    )
                }
                BackupEncryptionMode.UNKNOWN -> error("Unreachable")
            }
        } catch (e: Exception) {
            val isLegacy = detectedMode == BackupEncryptionMode.LEGACY_KEYSTORE_V1 &&
                e.message.orEmpty().contains("device-bound", ignoreCase = true)
            return DriveRestoreOutcome(
                success = false,
                legacyDeviceBoundFailure = isLegacy,
                message = "Restore blocked before modifying data: ${e.message}"
            )
        }

        // Step 2: Create local safety backup snapshot before restoration
        val safetyJson = try {
            ExportBackupManager.buildJsonBackup(db, passphrase = null)
        } catch (e: Exception) {
            return DriveRestoreOutcome(
                success = false,
                message = "Could not create safety snapshot before restore: ${e.message}"
            )
        }
        writeSafetyBackupFile(safetyJson, expectedOwnerAccountId)

        // Step 3: Apply inside a single Room @Transaction; roll back automatically if anything fails
        return try {
            val summary = ExportBackupManager.restoreFromJson(db, unsealed.payloadJson, passphrase = null)
            applyRestoredSettingsIfPresent(unsealed.payloadJson, preferences)
            val modeNote = if (detectedMode == BackupEncryptionMode.LEGACY_KEYSTORE_V1) {
                " (legacy backup — recommend creating a new password-protected backup for cross-device safety)"
            } else ""
            DriveRestoreOutcome(
                success = true,
                summary = summary,
                message = "Restored ${summary.accounts} accounts, ${summary.transactions} transactions, ${summary.categories} categories.$modeNote"
            )
        } catch (restoreErr: Exception) {
            var rolledBack = false
            try {
                ExportBackupManager.restoreFromJson(db, safetyJson, passphrase = null)
                rolledBack = true
            } catch (_: Exception) {
                rolledBack = false
            }
            DriveRestoreOutcome(
                success = false,
                rolledBack = rolledBack,
                message = if (rolledBack) {
                    "Restore failed and local database was safely rolled back: ${restoreErr.message}"
                } else {
                    "Restore failed: ${restoreErr.message}"
                }
            )
        }
    }

    suspend fun restoreFromDrive(
        accessToken: String,
        fileId: String,
        expectedOwnerAccountId: String,
        recoveryPassword: CharArray? = null,
        preferences: UserPreferences? = null
    ): DriveRestoreOutcome {
        val bytes = try {
            driveClient.downloadBackup(accessToken, fileId)
        } catch (e: Exception) {
            return DriveRestoreOutcome(success = false, message = e.message ?: "Failed to download backup.")
        }
        return restoreFromEncryptedBytes(bytes, expectedOwnerAccountId, recoveryPassword, preferences)
    }

    /**
     * Securely re-wraps existing portable MFM_ENC_V2 backups on Google Drive under a new recovery
     * password (fresh salt, wrap nonce, and authenticated AAD). Skips legacy device-bound backups
     * without deleting them and never touches local financial data.
     */
    suspend fun reencryptPortableBackupsOnDrive(
        accessToken: String,
        ownerAccountId: String,
        oldPassword: CharArray,
        newPassword: CharArray
    ): DriveReencryptOutcome {
        val pwdErr = BackupEnvelopeCodec.validateRecoveryPassword(newPassword)
        if (pwdErr != null) {
            return DriveReencryptOutcome(0, 0, 0, pwdErr)
        }
        val list = listAvailableBackups(accessToken, ownerAccountId).getOrElse { err ->
            return DriveReencryptOutcome(0, 0, 0, err.message ?: "Unable to list Drive backups.")
        }
        var updated = 0
        var skippedLegacy = 0
        var failed = 0
        for (item in list) {
            val mode = BackupEncryptionMode.fromId(item.encryptionMode)
            if (mode != BackupEncryptionMode.PORTABLE_V2) {
                skippedLegacy++
                continue
            }
            try {
                val originalBytes = driveClient.downloadBackup(accessToken, item.fileId)
                if (BackupEnvelopeCodec.detectMode(originalBytes) != BackupEncryptionMode.PORTABLE_V2) {
                    skippedLegacy++
                    continue
                }
                val rewrapped = BackupEnvelopeCodec.rewrapPortableEnvelope(
                    envelopeBytes = originalBytes,
                    expectedOwnerAccountId = ownerAccountId,
                    oldPassword = oldPassword,
                    newPassword = newPassword,
                    kdfIterations = defaultKdfIterations
                )
                val meta = BackupEnvelopeCodec.inspectMetadata(rewrapped)
                driveClient.updateBackupFile(accessToken, item.fileId, item.name, rewrapped, meta)
                updated++
            } catch (_: Exception) {
                failed++
            }
        }
        val msg = buildString {
            append("Re-encrypted $updated backup(s) with new password.")
            if (skippedLegacy > 0) append(" $skippedLegacy legacy backup(s) left untouched.")
            if (failed > 0) append(" $failed failed (older copies preserved).")
        }
        return DriveReencryptOutcome(updated, skippedLegacy, failed, msg)
    }

    private suspend fun applyRestoredSettingsIfPresent(rawJson: String, preferences: UserPreferences?) {
        if (preferences == null) return
        val settingsObj = runCatching {
            JSONObject(rawJson).optJSONObject("payload")?.optJSONObject("settings")
        }.getOrNull() ?: return
        runCatching {
            val code = settingsObj.optString("currencyCode", "")
            val sym = settingsObj.optString("currencySymbol", "")
            if (code.isNotBlank() && sym.isNotBlank()) preferences.setCurrency(code, sym)
            settingsObj.optString("dateFormat").takeIf { it.isNotBlank() }?.let { preferences.setDateFormat(it) }
            settingsObj.optString("numberFormat").takeIf { it.isNotBlank() }?.let { preferences.setNumberFormat(it) }
            settingsObj.optString("countryCode").takeIf { it.isNotBlank() }?.let { preferences.setCountryCode(it) }
            if (settingsObj.has("decimalPlaces")) preferences.setDecimalPlaces(settingsObj.optInt("decimalPlaces", 0))
            if (settingsObj.has("financialYearStartMonth")) {
                preferences.setFinancialYearStartMonth(settingsObj.optInt("financialYearStartMonth", 1))
            }
        }
    }

    private fun writeSafetyBackupFile(safetyJson: String, ownerAccountId: String) {
        val dir = safetyBackupDir ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val sealed = BackupEnvelopeCodec.seal(
                payloadJson = safetyJson,
                appVersion = appVersion,
                ownerAccountId = ownerAccountId,
                recordSummary = "Pre-restore safety snapshot",
                cipher = cipher
            )
            val file = File(dir, "last_pre_restore_safety.mfm")
            file.writeBytes(sealed)
        }
    }

    private suspend fun recordFailure(
        preferences: UserPreferences?,
        ownerEmail: String,
        nowMillis: Long,
        msg: String
    ) {
        preferences ?: return
        runCatching {
            val current = preferences.settings.first()
            val updated = appendHistory(
                existingJson = current.backupHistoryJson,
                entry = BackupHistoryEntry(
                    timestampMillis = nowMillis,
                    status = "FAILED",
                    sizeBytes = 0L,
                    fileId = "",
                    accountEmail = ownerEmail,
                    message = msg
                )
            )
            preferences.recordDriveBackupResult(0L, msg, updated)
        }
    }

    companion object {
        private const val MAX_HISTORY_ENTRIES = 15

        fun parseHistory(json: String): List<BackupHistoryEntry> {
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    BackupHistoryEntry(
                        timestampMillis = o.optLong("ts", 0L),
                        status = o.optString("status", "UNKNOWN"),
                        sizeBytes = o.optLong("size", 0L),
                        fileId = o.optString("fileId", ""),
                        accountEmail = o.optString("email", ""),
                        message = o.optString("msg", "")
                    )
                }
            }.getOrDefault(emptyList())
        }

        fun appendHistory(existingJson: String, entry: BackupHistoryEntry): String {
            val merged = listOf(entry) + parseHistory(existingJson)
            return JSONArray().apply {
                merged.take(MAX_HISTORY_ENTRIES).forEach { e ->
                    put(JSONObject().apply {
                        put("ts", e.timestampMillis)
                        put("status", e.status)
                        put("size", e.sizeBytes)
                        put("fileId", e.fileId)
                        put("email", e.accountEmail)
                        put("msg", e.message)
                    })
                }
            }.toString()
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }

        fun forContext(context: Context, db: AppDatabase): DriveBackupCoordinator {
            val safetyDir = File(context.filesDir, "safety_backups")
            return DriveBackupCoordinator(db = db, safetyBackupDir = safetyDir)
        }

        private fun safeAppVersion(): String = try {
            BuildConfig.VERSION_NAME
        } catch (_: Throwable) {
            "1.0"
        }
    }
}
