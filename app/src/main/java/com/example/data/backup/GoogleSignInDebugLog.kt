package com.example.data.backup

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * TODO(TEMP-AUTH-DEBUG): Temporary testing error log for diagnosing Google Sign-In failures.
 * Never logs the actual GOOGLE_WEB_CLIENT_ID value or any OAuth token.
 * Remove this helper and its UI trigger once Google Sign-In is confirmed working.
 */
object GoogleSignInDebugLog {
    private const val TAG = "GoogleSignInDebug"
    private const val MAX_ENTRIES = 25

    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    fun record(
        context: Context,
        outcome: String,
        exception: Throwable? = null,
        extraNote: String? = null
    ) {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val pkg = runCatching { context.packageName }.getOrDefault("unknown")
        val sha1 = readInstalledSha1(context)
        val clientIdStatus = GoogleAuthManager.configurationStatusSummary()

        val text = buildString {
            appendLine("[$ts] OUTCOME: $outcome")
            appendLine("Package: $pkg")
            appendLine("Installed SHA-1: $sha1")
            appendLine(clientIdStatus)
            if (!extraNote.isNullOrBlank()) {
                appendLine("Detail: $extraNote")
            }
            if (exception != null) {
                appendLine("Exception: ${exception::class.java.name}")
                if (exception is androidx.credentials.exceptions.GetCredentialException) {
                    appendLine("CredentialException.type: ${exception.type}")
                }
                appendLine("Message: ${exception.message ?: "(null)"}")
                val cause = exception.cause
                if (cause != null) {
                    appendLine("Cause: ${cause::class.java.name}: ${cause.message ?: "(null)"}")
                }
            }
        }.trimEnd()

        Log.e(TAG, text)
        _entries.value = (listOf(text) + _entries.value).take(MAX_ENTRIES)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun formattedReport(): String {
        val list = _entries.value
        if (list.isEmpty()) return "No Google Sign-In events recorded yet."
        return list.joinToString("\n\n----------------------------------------\n\n")
    }

    @Suppress("DEPRECATION")
    private fun readInstalledSha1(context: Context): String {
        return try {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return "unavailable"
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return "unavailable"

            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
        } catch (e: Exception) {
            "error(${e::class.java.simpleName}: ${e.message})"
        }
    }
}
