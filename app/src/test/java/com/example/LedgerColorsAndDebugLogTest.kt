package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.backup.GoogleAuthManager
import com.example.data.backup.GoogleSignInDebugLog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.ui.components.LedgerTextColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerColorsAndDebugLogTest {

    @Test
    fun ledgerColors_assignsDarkGreenToAblAndBlueToCash() {
        val abl = AccountEntity(id = 1, name = "ABL", type = AccountType.BANK, providerCode = "PK_ABL")
        val cash = AccountEntity(id = 2, name = "Cash", type = AccountType.CASH)
        val (fromColor, toColor) = LedgerTextColors.transferAccountColors(abl, "ABL", cash, "Cash")
        assertEquals(Color(0xFF1B5E20), fromColor)
        assertEquals(Color(0xFF1565C0), toColor)
        assertNotEquals(fromColor, toColor)
    }

    @Test
    fun ledgerColors_guaranteesDifferentColorsForSimilarTransferAccounts() {
        val bankA = AccountEntity(id = 1, name = "UBL", type = AccountType.BANK, providerCode = "PK_UBL")
        val bankB = AccountEntity(id = 2, name = "JS Bank", type = AccountType.BANK, providerCode = "PK_JS")
        val (c1, c2) = LedgerTextColors.transferAccountColors(bankA, "UBL", bankB, "JS Bank")
        assertNotEquals(c1, c2)
    }

    @Test
    fun debugLog_recordsDetailsWithoutLeakingClientId() {
        val prev = GoogleAuthManager.clientIdProvider
        val fakeSecret = "123456789012-supersecretvalueabcdef123456.apps.googleusercontent.com"
        try {
            GoogleSignInDebugLog.clear()
            GoogleAuthManager.clientIdProvider = { fakeSecret }
            GoogleSignInDebugLog.record(
                context = RuntimeEnvironment.getApplication(),
                outcome = "CANCELLED",
                exception = IllegalStateException("Developer console is not set up correctly"),
                extraNote = "test_note"
            )
            val report = GoogleSignInDebugLog.formattedReport()
            assertTrue(report.contains("OUTCOME: CANCELLED"))
            assertTrue(report.contains("Installed SHA-1:"))
            assertTrue(report.contains("Developer console is not set up correctly"))
            assertFalse("Debug log must never leak Web Client ID", report.contains(fakeSecret))
            assertFalse("Debug log must never leak prefix digits", report.contains("123456789012"))
        } finally {
            GoogleSignInDebugLog.clear()
            GoogleAuthManager.clientIdProvider = prev
        }
    }
}
