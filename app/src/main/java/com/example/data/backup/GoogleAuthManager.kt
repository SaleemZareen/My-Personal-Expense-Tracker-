package com.example.data.backup

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.IntentSender
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class SignedInGoogleProfile(
    val accountId: String,
    val displayName: String,
    val email: String,
    val photoUrl: String
)

sealed class GoogleSignInResult {
    data class Success(val profile: SignedInGoogleProfile) : GoogleSignInResult()
    data class NotConfigured(val reason: String) : GoogleSignInResult()
    data object Cancelled : GoogleSignInResult()
    data class Error(val message: String) : GoogleSignInResult()
}

sealed class DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult()
    data class NeedsConsent(val intentSender: IntentSender) : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

/**
 * Modern Google Sign-In using Android Credential Manager + Google Play Services AuthorizationClient.
 * Zero deprecated GoogleSignInClient usage, zero Firebase dependency, minimum drive.file scope,
 * and zero OAuth token persistence in plain text or Room.
 */
object GoogleAuthManager {
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val GOOGLE_ACCOUNT_TYPE = "com.google"

    internal var clientIdProvider: () -> String = {
        try {
            BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        } catch (_: Throwable) {
            ""
        }
    }

    fun webClientId(): String {
        return try {
            clientIdProvider().trim()
        } catch (_: Throwable) {
            ""
        }
    }

    fun isValidWebClientId(rawId: String): Boolean {
        val id = rawId.trim()
        val suffix = ".apps.googleusercontent.com"
        return id.isNotBlank() &&
            !id.equals("MY_GOOGLE_WEB_CLIENT_ID", ignoreCase = true) &&
            !id.startsWith("YOUR_", ignoreCase = true) &&
            id.endsWith(suffix, ignoreCase = true) &&
            id.length > suffix.length
    }

    fun isConfigured(): Boolean = isValidWebClientId(webClientId())

    /**
     * Non-secret diagnostic description explaining why Google Sign-In is or isn't configured.
     * Never exposes the actual client ID value.
     */
    fun configurationStatusSummary(): String {
        val id = webClientId()
        val suffix = ".apps.googleusercontent.com"
        return when {
            id.isBlank() -> "Detected status: GOOGLE_WEB_CLIENT_ID is empty in this APK build."
            id.equals("MY_GOOGLE_WEB_CLIENT_ID", ignoreCase = true) ->
                "Detected status: Placeholder 'MY_GOOGLE_WEB_CLIENT_ID' is baked into this APK (it was built without AI Studio Secrets / .env injected)."
            id.startsWith("YOUR_", ignoreCase = true) ->
                "Detected status: Placeholder value starting with 'YOUR_' is baked into this APK."
            !id.endsWith(suffix, ignoreCase = true) || id.length <= suffix.length ->
                "Detected status: Value does not match Web Client ID format (*.apps.googleusercontent.com, length=${id.length})."
            else -> "Detected status: Valid format present in this APK build (length=${id.length})."
        }
    }

    suspend fun signInWithGoogle(activity: Activity): GoogleSignInResult {
        if (!isConfigured()) {
            GoogleSignInDebugLog.record(
                context = activity,
                outcome = "NOT_CONFIGURED",
                extraNote = "isValidWebClientId returned false before launching Credential Manager."
            )
            return GoogleSignInResult.NotConfigured(
                "Google Sign-In requires a valid GOOGLE_WEB_CLIENT_ID from Google Cloud Console."
            )
        }
        val clientId = webClientId()
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInDebugLog.record(
                    context = activity,
                    outcome = "SUCCESS",
                    extraNote = "Credential received for selected Google account."
                )
                GoogleSignInResult.Success(
                    SignedInGoogleProfile(
                        accountId = googleId.id,
                        displayName = googleId.displayName.orEmpty().ifBlank { googleId.id.substringBefore("@") },
                        email = googleId.id,
                        photoUrl = googleId.profilePictureUri?.toString().orEmpty()
                    )
                )
            } else {
                GoogleSignInDebugLog.record(
                    context = activity,
                    outcome = "UNEXPECTED_CREDENTIAL",
                    extraNote = "credentialClass=${credential::class.java.name}, type=${credential.type}"
                )
                GoogleSignInResult.Error("Unexpected credential type received from Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            GoogleSignInDebugLog.record(
                context = activity,
                outcome = "CANCELLED",
                exception = e,
                extraNote = "Caught GetCredentialCancellationException (may be real user cancel OR SHA-1/OAuth error code in message)."
            )
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            GoogleSignInDebugLog.record(
                context = activity,
                outcome = "NO_CREDENTIAL",
                exception = e
            )
            GoogleSignInResult.Error("No Google account available on this device. Add an account in Android Settings.")
        } catch (e: Exception) {
            GoogleSignInDebugLog.record(
                context = activity,
                outcome = "ERROR",
                exception = e
            )
            GoogleSignInResult.Error(e.message ?: "Google Sign-In failed. Check SHA-1/package name setup.")
        }
    }

    /**
     * Builds the Play Services AuthorizationRequest bound to the selected Google account
     * when provided, preventing multi-account Drive authorization mismatches.
     */
    fun buildDriveAuthorizationRequest(accountEmail: String? = null): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
        val cleanEmail = accountEmail?.trim()
        if (!cleanEmail.isNullOrBlank()) {
            builder.setAccount(Account(cleanEmail, GOOGLE_ACCOUNT_TYPE))
        }
        return builder.build()
    }

    suspend fun authorizeDriveFileScope(
        context: Context,
        accountEmail: String? = null
    ): DriveAuthResult {
        return try {
            val request = buildDriveAuthorizationRequest(accountEmail)
            val result: AuthorizationResult = suspendCancellableCoroutine { cont ->
                Identity.getAuthorizationClient(context)
                    .authorize(request)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                    .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
            }
            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    DriveAuthResult.NeedsConsent(pendingIntent.intentSender)
                } else {
                    DriveAuthResult.Error("Google Drive authorization required.")
                }
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthResult.Error("Google Drive did not return an authorization token.")
                } else {
                    DriveAuthResult.Authorized(token)
                }
            }
        } catch (e: Exception) {
            DriveAuthResult.Error(e.message ?: "Unable to authorize Google Drive access.")
        }
    }

    fun extractTokenFromConsentResult(context: Context, data: android.content.Intent?): String? {
        if (data == null) return null
        return try {
            Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Clears Credential Manager session state. NEVER touches local financial Room data.
     */
    suspend fun signOut(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
