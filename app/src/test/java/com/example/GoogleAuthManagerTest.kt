package com.example

import android.app.Activity
import com.example.data.backup.GoogleAuthManager
import com.example.data.backup.GoogleSignInResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleAuthManagerTest {

    @Test
    fun isValidWebClientId_rejectsBlankPlaceholderAndMalformedValues() {
        assertFalse(GoogleAuthManager.isValidWebClientId(""))
        assertFalse(GoogleAuthManager.isValidWebClientId("   "))
        assertFalse(GoogleAuthManager.isValidWebClientId("MY_GOOGLE_WEB_CLIENT_ID"))
        assertFalse(GoogleAuthManager.isValidWebClientId("my_google_web_client_id"))
        assertFalse(GoogleAuthManager.isValidWebClientId("YOUR_WEB_CLIENT_ID"))
        assertFalse(GoogleAuthManager.isValidWebClientId(".apps.googleusercontent.com"))
        assertFalse(GoogleAuthManager.isValidWebClientId("12345.example.com"))
        assertFalse(GoogleAuthManager.isValidWebClientId("12345.apps.googleusercontent.com.evil.com"))

        assertTrue(GoogleAuthManager.isValidWebClientId("1234567890-abcdef123456.apps.googleusercontent.com"))
        assertTrue(GoogleAuthManager.isValidWebClientId("  1234567890-abcdef123456.apps.googleusercontent.com  "))
    }

    @Test
    fun signInWithGoogle_rejectsPlaceholderAndInvalidClientIdsWithNotConfigured() = runBlocking {
        val originalProvider = GoogleAuthManager.clientIdProvider
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        try {
            val invalidIds = listOf(
                "",
                "   ",
                "MY_GOOGLE_WEB_CLIENT_ID",
                "YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com",
                "not-a-valid-client-id"
            )
            for (badId in invalidIds) {
                GoogleAuthManager.clientIdProvider = { badId }
                assertFalse("Expected isConfigured() == false for '$badId'", GoogleAuthManager.isConfigured())
                val result = GoogleAuthManager.signInWithGoogle(activity)
                assertTrue(
                    "Expected GoogleSignInResult.NotConfigured for '$badId' but got $result",
                    result is GoogleSignInResult.NotConfigured
                )
            }
        } finally {
            GoogleAuthManager.clientIdProvider = originalProvider
        }
    }

    @Test
    fun buildDriveAuthorizationRequest_bindsSelectedGoogleAccountAndDriveFileScope() {
        val aliceRequest = GoogleAuthManager.buildDriveAuthorizationRequest("alice@gmail.com")
        assertNotNull(aliceRequest.account)
        assertEquals("alice@gmail.com", aliceRequest.account?.name)
        assertEquals(GoogleAuthManager.GOOGLE_ACCOUNT_TYPE, aliceRequest.account?.type)
        assertEquals(1, aliceRequest.requestedScopes.size)
        assertEquals(GoogleAuthManager.DRIVE_FILE_SCOPE, aliceRequest.requestedScopes.first().scopeUri)

        val bobRequest = GoogleAuthManager.buildDriveAuthorizationRequest("  bob@gmail.com  ")
        assertNotNull(bobRequest.account)
        assertEquals("bob@gmail.com", bobRequest.account?.name)
        assertEquals("com.google", bobRequest.account?.type)
    }

    @Test
    fun buildDriveAuthorizationRequest_omitsAccountWhenEmailMissingOrBlank() {
        val nullAccountReq = GoogleAuthManager.buildDriveAuthorizationRequest(null)
        assertNull(nullAccountReq.account)
        assertEquals(1, nullAccountReq.requestedScopes.size)
        assertEquals(GoogleAuthManager.DRIVE_FILE_SCOPE, nullAccountReq.requestedScopes.first().scopeUri)

        val blankAccountReq = GoogleAuthManager.buildDriveAuthorizationRequest("   ")
        assertNull(blankAccountReq.account)
        assertEquals(1, blankAccountReq.requestedScopes.size)
        assertEquals(GoogleAuthManager.DRIVE_FILE_SCOPE, blankAccountReq.requestedScopes.first().scopeUri)
    }

    @Test
    fun configurationStatusSummary_reportsExactCauseWithoutLeakingClientId() {
        val originalProvider = GoogleAuthManager.clientIdProvider
        try {
            GoogleAuthManager.clientIdProvider = { "" }
            assertTrue(GoogleAuthManager.configurationStatusSummary().contains("empty"))

            GoogleAuthManager.clientIdProvider = { "MY_GOOGLE_WEB_CLIENT_ID" }
            assertTrue(GoogleAuthManager.configurationStatusSummary().contains("Placeholder"))

            GoogleAuthManager.clientIdProvider = { "invalid-id" }
            assertTrue(GoogleAuthManager.configurationStatusSummary().contains("format"))

            val fakeValid = "123456789012-abcdefghijklmnopqrstuvwxyz123456.apps.googleusercontent.com"
            GoogleAuthManager.clientIdProvider = { fakeValid }
            val validSummary = GoogleAuthManager.configurationStatusSummary()
            assertTrue(validSummary.contains("Valid format"))
            assertFalse(validSummary.contains("123456789012"))
            assertFalse(validSummary.contains("abcdefghijklmnopqrstuvwxyz"))
        } finally {
            GoogleAuthManager.clientIdProvider = originalProvider
        }
    }
}
