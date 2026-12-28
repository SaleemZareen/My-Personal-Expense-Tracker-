package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
    val lastBackupAt: String = ""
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
            lastBackupAt = prefs[Keys.LAST_BACKUP] ?: ""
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
