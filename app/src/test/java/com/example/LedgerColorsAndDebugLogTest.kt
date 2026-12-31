package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.ui.components.LedgerTextColors
import com.example.ui.theme.AppThemeOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
    fun appThemeOption_mapsValidAndFallbackIds() {
        assertEquals(AppThemeOption.PEARL_WHITE, AppThemeOption.fromId("UNKNOWN"))
        assertEquals(AppThemeOption.OCEAN_BLUE, AppThemeOption.fromId("OCEAN_BLUE"))
        assertEquals(AppThemeOption.EMERALD, AppThemeOption.fromId("emerald"))
        assertEquals(AppThemeOption.WARM_SAND, AppThemeOption.fromId("WARM_SAND"))
        assertEquals(AppThemeOption.MIDNIGHT, AppThemeOption.fromId("MIDNIGHT"))
        assertEquals(true, AppThemeOption.MIDNIGHT.isDark)
        assertEquals(false, AppThemeOption.PEARL_WHITE.isDark)
    }
}
