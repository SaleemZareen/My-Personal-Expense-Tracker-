package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.settingsDataStore by preferencesDataStore(name = "mfm_settings")

data class UserSettings(
    val currencyCode: String = "PKR",
    val currencySymbol: String = "Rs.",
    val dateFormat: String = "dd MMM yyyy",
    val numberFormat: String = "PK", // "PK" (1,25,000) or "INTL" (125,000)
    val language: String = "English",
    val demoModeEnabled: Boolean = false,
    val hideBalances: Boolean = false,
    val pinHash: String = "",
    val hasSeededDefaults: Boolean = false,
    val lastBackupAt: String = "",
    val profileName: String = "",
    val profileEmail: String = "",
    val financialYearStartMonth: Int = 1, // 1 = Jan .. 12 = Dec
    val countryCode: String = "PK",
    val decimalPlaces: Int = 0,
    val travelModeEnabled: Boolean = false,
    val travelCurrencyCode: String = "USD",
    val travelCurrencySymbol: String = "$",
    val travelExchangeRate: Double = 278.0,
    val travelLocation: String = "",
    val drawerPinned: Boolean = false,
    // Google Account display metadata only (NO OAuth tokens stored here or in Room)
    val googleAccountId: String = "",
    val googleDisplayName: String = "",
    val googleEmail: String = "",
    val googlePhotoUrl: String = "",
    // Automatic Google Drive backup settings & status
    val autoBackupEnabled: Boolean = false,
    val autoBackupFrequency: String = "WEEKLY", // DAILY, WEEKLY, MONTHLY
    val autoBackupWifiOnly: Boolean = true,
    val lastDriveBackupAtMillis: Long = 0L,
    val lastDriveBackupStatus: String = "",
    val nextScheduledBackupMillis: Long = 0L,
    val backupHistoryJson: String = "[]",
    // Non-secret portable backup encryption metadata (NO plaintext recovery password or key stored here!)
    val backupPasswordVerifier: String = "",
    val backupEncryptionMode: String = "",
    val backupPasswordUpdatedAtMillis: Long = 0L
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val NUMBER_FORMAT = stringPreferencesKey("number_format")
        val LANGUAGE = stringPreferencesKey("language")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val SEEDED_DEFAULTS = booleanPreferencesKey("seeded_defaults")
        val LAST_BACKUP = stringPreferencesKey("last_backup")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_EMAIL = stringPreferencesKey("profile_email")
        val FY_START_MONTH = intPreferencesKey("fy_start_month")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val DECIMAL_PLACES = intPreferencesKey("decimal_places")
        val TRAVEL_MODE_ENABLED = booleanPreferencesKey("travel_mode_enabled")
        val TRAVEL_CURRENCY_CODE = stringPreferencesKey("travel_currency_code")
        val TRAVEL_CURRENCY_SYMBOL = stringPreferencesKey("travel_currency_symbol")
        val TRAVEL_EXCHANGE_RATE = doublePreferencesKey("travel_exchange_rate")
        val TRAVEL_LOCATION = stringPreferencesKey("travel_location")
        val DRAWER_PINNED = booleanPreferencesKey("drawer_pinned")
        val GOOGLE_ACCOUNT_ID = stringPreferencesKey("google_account_id")
        val GOOGLE_DISPLAY_NAME = stringPreferencesKey("google_display_name")
        val GOOGLE_EMAIL = stringPreferencesKey("google_email")
        val GOOGLE_PHOTO_URL = stringPreferencesKey("google_photo_url")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_FREQUENCY = stringPreferencesKey("auto_backup_frequency")
        val AUTO_BACKUP_WIFI_ONLY = booleanPreferencesKey("auto_backup_wifi_only")
        val LAST_DRIVE_BACKUP_MILLIS = androidx.datastore.preferences.core.longPreferencesKey("last_drive_backup_millis")
        val LAST_DRIVE_BACKUP_STATUS = stringPreferencesKey("last_drive_backup_status")
        val NEXT_SCHEDULED_BACKUP_MILLIS = androidx.datastore.preferences.core.longPreferencesKey("next_scheduled_backup_millis")
        val BACKUP_HISTORY_JSON = stringPreferencesKey("backup_history_json")
        val BACKUP_PASSWORD_VERIFIER = stringPreferencesKey("backup_password_verifier")
        val BACKUP_ENCRYPTION_MODE = stringPreferencesKey("backup_encryption_mode")
        val BACKUP_PASSWORD_UPDATED_MILLIS = androidx.datastore.preferences.core.longPreferencesKey("backup_password_updated_millis")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "PKR",
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "Rs.",
            dateFormat = prefs[Keys.DATE_FORMAT] ?: "dd MMM yyyy",
            numberFormat = prefs[Keys.NUMBER_FORMAT] ?: "PK",
            language = prefs[Keys.LANGUAGE] ?: "English",
            demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false,
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            hasSeededDefaults = prefs[Keys.SEEDED_DEFAULTS] ?: false,
            lastBackupAt = prefs[Keys.LAST_BACKUP] ?: "",
            profileName = prefs[Keys.PROFILE_NAME] ?: "",
            profileEmail = prefs[Keys.PROFILE_EMAIL] ?: "",
            financialYearStartMonth = prefs[Keys.FY_START_MONTH] ?: 1,
            countryCode = prefs[Keys.COUNTRY_CODE] ?: "PK",
            decimalPlaces = (prefs[Keys.DECIMAL_PLACES] ?: 0).coerceIn(0, 2),
            travelModeEnabled = prefs[Keys.TRAVEL_MODE_ENABLED] ?: false,
            travelCurrencyCode = prefs[Keys.TRAVEL_CURRENCY_CODE] ?: "USD",
            travelCurrencySymbol = prefs[Keys.TRAVEL_CURRENCY_SYMBOL] ?: "$",
            travelExchangeRate = prefs[Keys.TRAVEL_EXCHANGE_RATE] ?: 278.0,
            travelLocation = prefs[Keys.TRAVEL_LOCATION] ?: "",
            drawerPinned = prefs[Keys.DRAWER_PINNED] ?: false,
            googleAccountId = prefs[Keys.GOOGLE_ACCOUNT_ID] ?: "",
            googleDisplayName = prefs[Keys.GOOGLE_DISPLAY_NAME] ?: "",
            googleEmail = prefs[Keys.GOOGLE_EMAIL] ?: "",
            googlePhotoUrl = prefs[Keys.GOOGLE_PHOTO_URL] ?: "",
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            autoBackupFrequency = prefs[Keys.AUTO_BACKUP_FREQUENCY] ?: "WEEKLY",
            autoBackupWifiOnly = prefs[Keys.AUTO_BACKUP_WIFI_ONLY] ?: true,
            lastDriveBackupAtMillis = prefs[Keys.LAST_DRIVE_BACKUP_MILLIS] ?: 0L,
            lastDriveBackupStatus = prefs[Keys.LAST_DRIVE_BACKUP_STATUS] ?: "",
            nextScheduledBackupMillis = prefs[Keys.NEXT_SCHEDULED_BACKUP_MILLIS] ?: 0L,
            backupHistoryJson = prefs[Keys.BACKUP_HISTORY_JSON] ?: "[]",
            backupPasswordVerifier = prefs[Keys.BACKUP_PASSWORD_VERIFIER] ?: "",
            backupEncryptionMode = prefs[Keys.BACKUP_ENCRYPTION_MODE] ?: "",
            backupPasswordUpdatedAtMillis = prefs[Keys.BACKUP_PASSWORD_UPDATED_MILLIS] ?: 0L
        )
    }

    suspend fun setCurrency(code: String, symbol: String) {
        context.settingsDataStore.edit {
            it[Keys.CURRENCY_CODE] = code
            it[Keys.CURRENCY_SYMBOL] = symbol
        }
    }

    suspend fun setDateFormat(pattern: String) {
        context.settingsDataStore.edit { it[Keys.DATE_FORMAT] = pattern }
    }

    suspend fun setNumberFormat(format: String) {
        context.settingsDataStore.edit { it[Keys.NUMBER_FORMAT] = format }
    }

    suspend fun setLanguage(language: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setPin(pin: String) {
        context.settingsDataStore.edit {
            it[Keys.PIN_HASH] = if (pin.isBlank()) "" else hashPinPbkdf2(pin)
        }
    }

    suspend fun markSeededDefaults() {
        context.settingsDataStore.edit { it[Keys.SEEDED_DEFAULTS] = true }
    }

    suspend fun setLastBackupAt(text: String) {
        context.settingsDataStore.edit { it[Keys.LAST_BACKUP] = text }
    }

    suspend fun setProfile(name: String, email: String) {
        context.settingsDataStore.edit {
            it[Keys.PROFILE_NAME] = name.trim()
            it[Keys.PROFILE_EMAIL] = email.trim()
        }
    }

    suspend fun setFinancialYearStartMonth(month: Int) {
        context.settingsDataStore.edit { it[Keys.FY_START_MONTH] = month.coerceIn(1, 12) }
    }

    suspend fun setCountryCode(code: String) {
        context.settingsDataStore.edit { it[Keys.COUNTRY_CODE] = code }
    }

    suspend fun setDecimalPlaces(places: Int) {
        context.settingsDataStore.edit { it[Keys.DECIMAL_PLACES] = places.coerceIn(0, 2) }
    }

    suspend fun setTravelMode(
        enabled: Boolean,
        currencyCode: String,
        currencySymbol: String,
        exchangeRate: Double,
        location: String
    ) {
        context.settingsDataStore.edit {
            it[Keys.TRAVEL_MODE_ENABLED] = enabled
            it[Keys.TRAVEL_CURRENCY_CODE] = currencyCode
            it[Keys.TRAVEL_CURRENCY_SYMBOL] = currencySymbol
            it[Keys.TRAVEL_EXCHANGE_RATE] = exchangeRate.coerceAtLeast(0.0001)
            it[Keys.TRAVEL_LOCATION] = location.trim()
        }
    }

    suspend fun setDrawerPinned(pinned: Boolean) {
        context.settingsDataStore.edit { it[Keys.DRAWER_PINNED] = pinned }
    }

    suspend fun setGoogleAccount(accountId: String, displayName: String, email: String, photoUrl: String) {
        context.settingsDataStore.edit {
            it[Keys.GOOGLE_ACCOUNT_ID] = accountId
            it[Keys.GOOGLE_DISPLAY_NAME] = displayName
            it[Keys.GOOGLE_EMAIL] = email
            it[Keys.GOOGLE_PHOTO_URL] = photoUrl
        }
    }

    suspend fun clearGoogleAccount() {
        context.settingsDataStore.edit {
            it[Keys.GOOGLE_ACCOUNT_ID] = ""
            it[Keys.GOOGLE_DISPLAY_NAME] = ""
            it[Keys.GOOGLE_EMAIL] = ""
            it[Keys.GOOGLE_PHOTO_URL] = ""
        }
    }

    suspend fun setAutoBackupSettings(enabled: Boolean, frequency: String, wifiOnly: Boolean, nextMillis: Long) {
        context.settingsDataStore.edit {
            it[Keys.AUTO_BACKUP_ENABLED] = enabled
            it[Keys.AUTO_BACKUP_FREQUENCY] = frequency
            it[Keys.AUTO_BACKUP_WIFI_ONLY] = wifiOnly
            it[Keys.NEXT_SCHEDULED_BACKUP_MILLIS] = nextMillis
        }
    }

    suspend fun recordDriveBackupResult(timestampMillis: Long, status: String, historyJson: String? = null) {
        context.settingsDataStore.edit {
            if (timestampMillis > 0L) it[Keys.LAST_DRIVE_BACKUP_MILLIS] = timestampMillis
            it[Keys.LAST_DRIVE_BACKUP_STATUS] = status
            if (historyJson != null) it[Keys.BACKUP_HISTORY_JSON] = historyJson
        }
    }

    suspend fun setBackupPasswordMetadata(verifier: String, mode: String, updatedAtMillis: Long) {
        context.settingsDataStore.edit {
            it[Keys.BACKUP_PASSWORD_VERIFIER] = verifier
            it[Keys.BACKUP_ENCRYPTION_MODE] = mode
            it[Keys.BACKUP_PASSWORD_UPDATED_MILLIS] = updatedAtMillis
        }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return true
        return verifyPinHash(pin, storedHash)
    }

    companion object {
        private const val PBKDF2_ITERATIONS = 100_000

        fun hashPinPbkdf2(pin: String): String {
            val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
            val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
            val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
            return "v2\$${PBKDF2_ITERATIONS}\$${saltB64}\$${hashB64}"
        }

        fun verifyPinHash(pin: String, storedHash: String): Boolean {
            if (storedHash.isBlank()) return true
            return if (storedHash.startsWith("v2$")) {
                val parts = storedHash.split("$")
                if (parts.size != 4) return false
                val iterations = parts[1].toIntOrNull() ?: return false
                val salt = try { Base64.decode(parts[2], Base64.NO_WRAP) } catch (_: Exception) { return false }
                val expected = try { Base64.decode(parts[3], Base64.NO_WRAP) } catch (_: Exception) { return false }
                val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, expected.size * 8)
                val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                MessageDigest.isEqual(actual, expected)
            } else {
                // Backward-compatible constant-time verification for legacy SHA-256 PIN hashes
                val actualHex = sha256(pin)
                MessageDigest.isEqual(actualHex.toByteArray(Charsets.UTF_8), storedHash.toByteArray(Charsets.UTF_8))
            }
        }

        private fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
