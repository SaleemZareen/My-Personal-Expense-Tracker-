package com.example.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class BackupEncryptionMode(val id: String, val label: String) {
    PORTABLE_V2("PORTABLE_V2", "Cross-Device (Password)"),
    LEGACY_KEYSTORE_V1("LEGACY_KEYSTORE_V1", "Legacy (Original Device Only)"),
    UNKNOWN("UNKNOWN", "Unknown Format");

    companion object {
        fun fromId(raw: String?): BackupEncryptionMode = when (raw?.trim()?.uppercase()) {
            "PORTABLE_V2" -> PORTABLE_V2
            "LEGACY_KEYSTORE_V1", "KEYSTORE_V1" -> LEGACY_KEYSTORE_V1
            else -> UNKNOWN
        }
    }
}

data class EncryptedBackupMetadata(
    val magic: String,
    val backupVersion: Int,
    val appVersion: String,
    val createdAtMillis: Long,
    val ownerAccountHash: String,
    val payloadSha256: String,
    val recordSummary: String,
    val encryptionMode: BackupEncryptionMode = BackupEncryptionMode.LEGACY_KEYSTORE_V1,
    val kdfAlgorithm: String = "",
    val kdfIterations: Int = 0
)

data class DecryptedBackupEnvelope(
    val metadata: EncryptedBackupMetadata,
    val payloadJson: String
)

interface BackupCipher {
    fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> // (iv, cipherBytes)
    fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray
}

/**
 * Hardware/OS-backed AES-256-GCM cipher managed by Android Keystore.
 * Used ONLY for:
 *  - Wrapping local device-only metadata (e.g., optional local backup recovery password for WorkManager auto-backup)
 *  - Restoring legacy MFM_ENC_V1 backups created on the SAME original device
 * NEVER used as the sole encryption mechanism for new cloud backups.
 */
class AndroidKeystoreBackupCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : BackupCipher {

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainBytes)
        return cipher.iv to encrypted
    }

    override fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "mfm_drive_backup_aes256_gcm_key"
        const val LOCAL_SECRET_KEY_ALIAS = "mfm_local_secret_vault_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}

/**
 * In-memory AES-256-GCM cipher used strictly for deterministic JVM unit tests.
 */
class InMemoryAesGcmCipher(
    private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
) : BackupCipher {
    override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val iv = ByteArray(12).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return iv to cipher.doFinal(plainBytes)
    }

    override fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }
}

/**
 * Stores only local device-bound wrapped recovery secret via Android Keystore so optional
 * WorkManager auto-backup can produce cross-device portable MFM_ENC_V2 backups silently
 * without storing plaintext passwords in Room or DataStore and without ever uploading the key.
 */
class LocalKeystoreSecretVault(
    private val vaultFile: File,
    private val cipher: BackupCipher = AndroidKeystoreBackupCipher(AndroidKeystoreBackupCipher.LOCAL_SECRET_KEY_ALIAS)
) {
    fun saveSecret(secret: CharArray) {
        val bytes = String(secret).toByteArray(Charsets.UTF_8)
        try {
            val (iv, encrypted) = cipher.encrypt(bytes)
            val json = JSONObject().apply {
                put("v", 1)
                put("iv", PureBase64.encode(iv))
                put("ct", PureBase64.encode(encrypted))
            }
            vaultFile.parentFile?.mkdirs()
            vaultFile.writeBytes(json.toString().toByteArray(Charsets.UTF_8))
        } finally {
            bytes.fill(0)
        }
    }

    fun readSecret(): CharArray? {
        if (!vaultFile.exists()) return null
        return runCatching {
            val json = JSONObject(String(vaultFile.readBytes(), Charsets.UTF_8))
            val iv = PureBase64.decode(json.getString("iv"))
            val ct = PureBase64.decode(json.getString("ct"))
            val plain = cipher.decrypt(iv, ct)
            try {
                String(plain, Charsets.UTF_8).toCharArray()
            } finally {
                plain.fill(0)
            }
        }.getOrNull()
    }

    fun hasSecret(): Boolean = vaultFile.exists() && vaultFile.length() > 0L

    fun clear() {
        runCatching { if (vaultFile.exists()) vaultFile.delete() }
    }

    companion object {
        fun forContext(context: Context): LocalKeystoreSecretVault {
            val file = File(File(context.filesDir, "security"), "backup_recovery_wrapped.enc")
            return LocalKeystoreSecretVault(file)
        }
    }
}

/**
 * Versioned cryptographic envelope supporting:
 * - MFM_ENC_V2 (Backup v4, Portable Cross-Device):
 *     Per-backup random 256-bit DEK wrapped with a KEK derived from the user's recovery password
 *     via PBKDF2-HMAC-SHA256 (210,000 iterations, unique 16-byte random salt).
 *     Both the wrapped DEK and encrypted Room payload use AES-256-GCM with AAD binding all
 *     cryptographic and identity metadata so any tampering is immediately rejected.
 * - MFM_ENC_V1 (Backup v3, Legacy Device-Bound):
 *     Read/restore preserved for the original device's Android Keystore. On another device,
 *     surfaces a clear migration message without altering local data.
 */
object BackupEnvelopeCodec {
    const val LEGACY_MAGIC_HEADER = "MFM_ENC_V1"
    const val PORTABLE_MAGIC_HEADER = "MFM_ENC_V2"
    const val MAGIC_HEADER = PORTABLE_MAGIC_HEADER

    const val LEGACY_BACKUP_VERSION = 3
    const val PORTABLE_BACKUP_VERSION = 4
    const val CURRENT_BACKUP_VERSION = PORTABLE_BACKUP_VERSION

    const val CIPHER_ALGORITHM = "AES-256-GCM"
    const val KDF_ALGORITHM = "PBKDF2-HMAC-SHA256"
    const val DEFAULT_PBKDF2_ITERATIONS = 210_000
    const val MIN_PBKDF2_ITERATIONS = 100_000
    const val MAX_PBKDF2_ITERATIONS = 1_000_000
    const val MIN_PASSWORD_LENGTH = 8

    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PBKDF2_JAVA_ALGORITHM = "PBKDF2WithHmacSHA256"

    private val secureRandom = SecureRandom()

    fun hashAccountId(accountId: String): String {
        val normalized = accountId.trim().lowercase()
        return sha256Hex(normalized.toByteArray(Charsets.UTF_8)).take(32)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            digest.forEach { b ->
                val v = b.toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
    }

    fun validateRecoveryPassword(password: CharArray): String? {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return "Backup recovery password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        return null
    }

    /**
     * Produces a non-reversible PBKDF2 verifier strictly for local password confirmation UI.
     * Never uploaded to Drive and never exposes the password itself.
     */
    fun createPasswordVerifier(password: CharArray, iterations: Int = DEFAULT_PBKDF2_ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKeyBytes(password, salt, iterations)
        return try {
            "v2\$${iterations}\$${PureBase64.encode(salt)}\$${PureBase64.encode(derived)}"
        } finally {
            derived.fill(0)
        }
    }

    fun verifyPasswordAgainstVerifier(password: CharArray, verifier: String): Boolean {
        if (verifier.isBlank() || !verifier.startsWith("v2$")) return false
        val parts = verifier.split("$")
        if (parts.size != 4) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS } ?: return false
        val salt = runCatching { PureBase64.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { PureBase64.decode(parts[3]) }.getOrNull() ?: return false
        val actual = deriveKeyBytes(password, salt, iterations)
        return try {
            MessageDigest.isEqual(actual, expected)
        } finally {
            actual.fill(0)
        }
    }

    /**
     * Encrypts a full backup payload using a portable cross-device envelope (MFM_ENC_V2).
     * Never depends on Android Keystore — any device with the same Google account and recovery
     * password can authenticate and decrypt this backup.
     */
    fun sealPortable(
        payloadJson: String,
        appVersion: String,
        ownerAccountId: String,
        recordSummary: String,
        recoveryPassword: CharArray,
        createdAtMillis: Long = System.currentTimeMillis(),
        kdfIterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): ByteArray {
        val pwdError = validateRecoveryPassword(recoveryPassword)
        if (pwdError != null) throw IllegalArgumentException(pwdError)
        require(kdfIterations in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) {
            "Invalid KDF iteration count."
        }

        val payloadBytes = payloadJson.toByteArray(Charsets.UTF_8)
        val payloadSha256 = sha256Hex(payloadBytes)
        val ownerHash = hashAccountId(ownerAccountId)

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val wrapIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val payloadIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val dekBytes = ByteArray(KEY_BITS / 8).also { secureRandom.nextBytes(it) }
        val kekBytes = deriveKeyBytes(recoveryPassword, salt, kdfIterations)

        try {
            val saltB64 = PureBase64.encode(salt)
            val wrapIvB64 = PureBase64.encode(wrapIv)
            val payloadIvB64 = PureBase64.encode(payloadIv)

            // Header metadata authenticated via AES-GCM AAD during key wrap
            val wrapAad = buildWrapAad(
                magic = PORTABLE_MAGIC_HEADER,
                backupVersion = PORTABLE_BACKUP_VERSION,
                appVersion = appVersion,
                createdAtMillis = createdAtMillis,
                ownerAccountHash = ownerHash,
                kdfAlgorithm = KDF_ALGORITHM,
                kdfIterations = kdfIterations,
                saltB64 = saltB64,
                cipherName = CIPHER_ALGORITHM,
                payloadIvB64 = payloadIvB64,
                payloadSha256 = payloadSha256,
                recordSummary = recordSummary
            )

            val kekKey = SecretKeySpec(kekBytes, "AES")
            val wrappedDekBytes = aesGcmEncrypt(dekBytes, kekKey, wrapIv, wrapAad)
            val wrappedDekB64 = PureBase64.encode(wrappedDekBytes)

            // Payload AAD binds the exact header + wrapped DEK metadata
            val payloadAad = buildPayloadAad(wrapAad, wrapIvB64, wrappedDekB64)
            val dekKey = SecretKeySpec(dekBytes, "AES")
            val encryptedPayloadBytes = aesGcmEncrypt(payloadBytes, dekKey, payloadIv, payloadAad)

            val envelope = JSONObject().apply {
                put("magic", PORTABLE_MAGIC_HEADER)
                put("backupVersion", PORTABLE_BACKUP_VERSION)
                put("encryptionMode", BackupEncryptionMode.PORTABLE_V2.id)
                put("appVersion", appVersion)
                put("createdAtMillis", createdAtMillis)
                put("ownerAccountHash", ownerHash)
                put("kdf", KDF_ALGORITHM)
                put("kdfIterations", kdfIterations)
                put("salt", saltB64)
                put("cipher", CIPHER_ALGORITHM)
                put("wrapIv", wrapIvB64)
                put("wrappedKey", wrappedDekB64)
                put("iv", payloadIvB64)
                put("payloadSha256", payloadSha256)
                put("recordSummary", recordSummary)
                put("tagBits", GCM_TAG_BITS)
                put("ciphertext", PureBase64.encode(encryptedPayloadBytes))
            }
            return envelope.toString().toByteArray(Charsets.UTF_8)
        } finally {
            dekBytes.fill(0)
            kekBytes.fill(0)
            payloadBytes.fill(0)
        }
    }

    /**
     * Decrypts and authenticates a portable MFM_ENC_V2 backup using only the user's recovery password
     * and the metadata embedded in the backup file — completely independent of any device Keystore.
     */
    fun unsealPortable(
        envelopeBytes: ByteArray,
        expectedOwnerAccountId: String,
        recoveryPassword: CharArray
    ): DecryptedBackupEnvelope {
        if (recoveryPassword.isEmpty()) {
            throw SecurityException("Enter your backup recovery password to restore this backup.")
        }
        val root = parseAndValidateEnvelope(envelopeBytes)
        val magic = root.getString("magic")
        if (magic != PORTABLE_MAGIC_HEADER) {
            throw IllegalArgumentException("This backup uses legacy device-bound encryption (MFM_ENC_V1).")
        }

        val metadata = extractMetadata(root)
        enforceOwnerAccountMatch(metadata.ownerAccountHash, expectedOwnerAccountId)

        val kdf = root.optString("kdf", "")
        if (kdf != KDF_ALGORITHM) {
            throw SecurityException("Unsupported key derivation algorithm in backup: $kdf")
        }
        val iterations = root.optInt("kdfIterations", 0)
        if (iterations !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) {
            throw SecurityException("Invalid key derivation parameters in backup.")
        }

        val saltB64 = root.getString("salt")
        val wrapIvB64 = root.getString("wrapIv")
        val wrappedDekB64 = root.getString("wrappedKey")
        val payloadIvB64 = root.getString("iv")
        val ciphertextB64 = root.getString("ciphertext")

        val salt = PureBase64.decode(saltB64)
        val wrapIv = PureBase64.decode(wrapIvB64)
        val wrappedDek = PureBase64.decode(wrappedDekB64)
        val payloadIv = PureBase64.decode(payloadIvB64)
        val ciphertext = PureBase64.decode(ciphertextB64)

        val wrapAad = buildWrapAad(
            magic = magic,
            backupVersion = metadata.backupVersion,
            appVersion = metadata.appVersion,
            createdAtMillis = metadata.createdAtMillis,
            ownerAccountHash = metadata.ownerAccountHash,
            kdfAlgorithm = kdf,
            kdfIterations = iterations,
            saltB64 = saltB64,
            cipherName = root.optString("cipher", CIPHER_ALGORITHM),
            payloadIvB64 = payloadIvB64,
            payloadSha256 = metadata.payloadSha256,
            recordSummary = metadata.recordSummary
        )
        val payloadAad = buildPayloadAad(wrapAad, wrapIvB64, wrappedDekB64)

        val kekBytes = deriveKeyBytes(recoveryPassword, salt, iterations)
        var dekBytes: ByteArray? = null
        try {
            val kekKey = SecretKeySpec(kekBytes, "AES")
            dekBytes = try {
                aesGcmDecrypt(wrappedDek, kekKey, wrapIv, wrapAad)
            } catch (e: Exception) {
                throw SecurityException(
                    "Wrong recovery password or tampered backup metadata. Existing local data was not changed.",
                    e
                )
            }

            val dekKey = SecretKeySpec(dekBytes, "AES")
            val plainBytes = try {
                aesGcmDecrypt(ciphertext, dekKey, payloadIv, payloadAad)
            } catch (e: Exception) {
                throw SecurityException(
                    "Backup authentication failed (ciphertext or metadata was modified). Existing local data was not changed.",
                    e
                )
            }

            val actualChecksum = sha256Hex(plainBytes)
            if (!MessageDigest.isEqual(
                    actualChecksum.toByteArray(Charsets.UTF_8),
                    metadata.payloadSha256.toByteArray(Charsets.UTF_8)
                )
            ) {
                plainBytes.fill(0)
                throw SecurityException("Backup integrity verification failed (SHA-256 mismatch). Existing local data was not changed.")
            }

            val payloadJson = String(plainBytes, Charsets.UTF_8)
            plainBytes.fill(0)
            return DecryptedBackupEnvelope(metadata = metadata, payloadJson = payloadJson)
        } finally {
            kekBytes.fill(0)
            dekBytes?.fill(0)
        }
    }

    /**
     * Re-wraps the existing portable backup's DEK under a NEW recovery password with a fresh salt,
     * wrap nonce, and authenticated metadata — without exposing or losing the encrypted payload.
     */
    fun rewrapPortableEnvelope(
        envelopeBytes: ByteArray,
        expectedOwnerAccountId: String,
        oldPassword: CharArray,
        newPassword: CharArray,
        kdfIterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): ByteArray {
        val pwdError = validateRecoveryPassword(newPassword)
        if (pwdError != null) throw IllegalArgumentException(pwdError)

        // Verify full decryption & integrity with old password first so we never re-wrap corrupt data
        val verified = unsealPortable(envelopeBytes, expectedOwnerAccountId, oldPassword)
        return sealPortable(
            payloadJson = verified.payloadJson,
            appVersion = verified.metadata.appVersion,
            ownerAccountId = expectedOwnerAccountId,
            recordSummary = verified.metadata.recordSummary,
            recoveryPassword = newPassword,
            createdAtMillis = verified.metadata.createdAtMillis,
            kdfIterations = kdfIterations
        )
    }

    /**
     * Legacy MFM_ENC_V1 seal helper (kept strictly for backward-compatibility tests and local pre-restore snapshots).
     */
    fun seal(
        payloadJson: String,
        appVersion: String,
        ownerAccountId: String,
        recordSummary: String,
        cipher: BackupCipher,
        createdAtMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val payloadBytes = payloadJson.toByteArray(Charsets.UTF_8)
        val checksum = sha256Hex(payloadBytes)
        val ownerHash = hashAccountId(ownerAccountId)
        val (iv, encryptedBytes) = cipher.encrypt(payloadBytes)

        val envelope = JSONObject().apply {
            put("magic", LEGACY_MAGIC_HEADER)
            put("backupVersion", LEGACY_BACKUP_VERSION)
            put("encryptionMode", BackupEncryptionMode.LEGACY_KEYSTORE_V1.id)
            put("appVersion", appVersion)
            put("createdAtMillis", createdAtMillis)
            put("ownerAccountHash", ownerHash)
            put("payloadSha256", checksum)
            put("recordSummary", recordSummary)
            put("cipher", CIPHER_ALGORITHM)
            put("iv", PureBase64.encode(iv))
            put("ciphertext", PureBase64.encode(encryptedBytes))
        }
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    fun inspectMetadata(envelopeBytes: ByteArray): EncryptedBackupMetadata {
        val root = parseAndValidateEnvelope(envelopeBytes)
        return extractMetadata(root)
    }

    fun detectMode(envelopeBytes: ByteArray): BackupEncryptionMode {
        return runCatching {
            val root = JSONObject(String(envelopeBytes, Charsets.UTF_8))
            when (root.optString("magic", "")) {
                PORTABLE_MAGIC_HEADER -> BackupEncryptionMode.PORTABLE_V2
                LEGACY_MAGIC_HEADER -> BackupEncryptionMode.LEGACY_KEYSTORE_V1
                else -> BackupEncryptionMode.UNKNOWN
            }
        }.getOrDefault(BackupEncryptionMode.UNKNOWN)
    }

    /**
     * Restores a legacy MFM_ENC_V1 backup using the original device's Android Keystore cipher.
     */
    fun unseal(
        envelopeBytes: ByteArray,
        expectedOwnerAccountId: String,
        cipher: BackupCipher
    ): DecryptedBackupEnvelope {
        val root = parseAndValidateEnvelope(envelopeBytes)
        val metadata = extractMetadata(root)
        enforceOwnerAccountMatch(metadata.ownerAccountHash, expectedOwnerAccountId)

        val iv = PureBase64.decode(root.getString("iv"))
        val ciphertext = PureBase64.decode(root.getString("ciphertext"))
        val plainBytes = try {
            cipher.decrypt(iv, ciphertext)
        } catch (e: Exception) {
            throw SecurityException(
                "This legacy backup was encrypted with a device-bound Android Keystore key and can only be decrypted on the original device that created it. Create a new password-protected backup on that device to restore cross-device.",
                e
            )
        }

        val actualChecksum = sha256Hex(plainBytes)
        if (!MessageDigest.isEqual(
                actualChecksum.toByteArray(Charsets.UTF_8),
                metadata.payloadSha256.toByteArray(Charsets.UTF_8)
            )
        ) {
            throw SecurityException("Backup integrity verification failed (SHA-256 mismatch). Existing local data was not changed.")
        }

        return DecryptedBackupEnvelope(metadata = metadata, payloadJson = String(plainBytes, Charsets.UTF_8))
    }

    private fun enforceOwnerAccountMatch(ownerHashInBackup: String, expectedOwnerAccountId: String) {
        val expectedOwnerHash = hashAccountId(expectedOwnerAccountId)
        if (ownerHashInBackup.isNotBlank() &&
            !MessageDigest.isEqual(
                ownerHashInBackup.toByteArray(Charsets.UTF_8),
                expectedOwnerHash.toByteArray(Charsets.UTF_8)
            )
        ) {
            throw SecurityException("This backup belongs to a different Google account. Account switching isolation blocked the restore.")
        }
    }

    private fun extractMetadata(root: JSONObject): EncryptedBackupMetadata {
        val magic = root.getString("magic")
        val mode = if (magic == PORTABLE_MAGIC_HEADER) {
            BackupEncryptionMode.PORTABLE_V2
        } else {
            BackupEncryptionMode.LEGACY_KEYSTORE_V1
        }
        return EncryptedBackupMetadata(
            magic = magic,
            backupVersion = root.getInt("backupVersion"),
            appVersion = root.optString("appVersion", "1.0"),
            createdAtMillis = root.optLong("createdAtMillis", 0L),
            ownerAccountHash = root.optString("ownerAccountHash", ""),
            payloadSha256 = root.optString("payloadSha256", ""),
            recordSummary = root.optString("recordSummary", ""),
            encryptionMode = mode,
            kdfAlgorithm = root.optString("kdf", ""),
            kdfIterations = root.optInt("kdfIterations", 0)
        )
    }

    private fun parseAndValidateEnvelope(envelopeBytes: ByteArray): JSONObject {
        if (envelopeBytes.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty.")
        }
        val root = JSONObject(String(envelopeBytes, Charsets.UTF_8))
        val magic = root.optString("magic", "")
        if (magic != PORTABLE_MAGIC_HEADER && magic != LEGACY_MAGIC_HEADER) {
            throw IllegalArgumentException("Unsupported or corrupted backup envelope.")
        }
        val version = root.optInt("backupVersion", 0)
        if (version !in 1..CURRENT_BACKUP_VERSION) {
            throw IllegalArgumentException("Unsupported backup version: $version")
        }
        if (root.optString("iv").isBlank() || root.optString("ciphertext").isBlank()) {
            throw IllegalArgumentException("Backup envelope is missing encrypted payload.")
        }
        if (root.optString("payloadSha256").isBlank()) {
            throw IllegalArgumentException("Backup envelope is missing integrity checksum.")
        }
        if (magic == PORTABLE_MAGIC_HEADER) {
            if (root.optString("salt").isBlank() || root.optString("wrapIv").isBlank() || root.optString("wrappedKey").isBlank()) {
                throw IllegalArgumentException("Portable backup envelope is missing required key derivation metadata.")
            }
        }
        return root
    }

    private fun deriveKeyBytes(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_JAVA_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun aesGcmEncrypt(plainBytes: ByteArray, key: SecretKeySpec, iv: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(plainBytes)
    }

    private fun aesGcmDecrypt(cipherBytes: ByteArray, key: SecretKeySpec, iv: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(cipherBytes)
    }

    private fun buildWrapAad(
        magic: String,
        backupVersion: Int,
        appVersion: String,
        createdAtMillis: Long,
        ownerAccountHash: String,
        kdfAlgorithm: String,
        kdfIterations: Int,
        saltB64: String,
        cipherName: String,
        payloadIvB64: String,
        payloadSha256: String,
        recordSummary: String
    ): ByteArray {
        return listOf(
            magic,
            backupVersion.toString(),
            appVersion,
            createdAtMillis.toString(),
            ownerAccountHash,
            kdfAlgorithm,
            kdfIterations.toString(),
            saltB64,
            cipherName,
            payloadIvB64,
            payloadSha256,
            recordSummary
        ).joinToString("|").toByteArray(Charsets.UTF_8)
    }

    private fun buildPayloadAad(wrapAad: ByteArray, wrapIvB64: String, wrappedDekB64: String): ByteArray {
        val prefix = String(wrapAad, Charsets.UTF_8)
        return "$prefix|$wrapIvB64|$wrappedDekB64".toByteArray(Charsets.UTF_8)
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Dependency-free RFC 4648 Base64 codec so encryption works identically on Android API 24+ and JVM tests.
 */
internal object PureBase64 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { idx, c -> this[c.code] = idx }
    }

    fun encode(data: ByteArray): String {
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val hasB2 = i + 2 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

            sb.append(ALPHABET[b0 ushr 2])
            sb.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            sb.append(if (hasB1) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            sb.append(if (hasB2) ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray((clean.length / 4) * 3 - padding)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i])
            val c1 = decodeChar(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else decodeChar(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else decodeChar(clean[i + 3])

            out[outIdx++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (clean[i + 2] != '=') out[outIdx++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            if (clean[i + 3] != '=') out[outIdx++] = (((c2 and 0x03) shl 6) or c3).toByte()
            i += 4
        }
        return out
    }

    private fun decodeChar(c: Char): Int {
        val idx = if (c.code < 128) DECODE_TABLE[c.code] else -1
        require(idx >= 0) { "Invalid Base64 character" }
        return idx
    }
}
