package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceUiAuditTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainTabsAndReportsExportsRenderCleanly() {
        composeRule.waitForIdle()

        // Home tab renders
        composeRule.onNodeWithText("Home").assertIsDisplayed()

        // Navigate to Ledger tab & verify quick-add FAB
        composeRule.onNodeWithText("Ledger").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fab_add_transaction").assertIsDisplayed()

        // Navigate to Accounts tab
        composeRule.onNodeWithText("Accounts").performClick()
        composeRule.waitForIdle()
        assert(composeRule.onAllNodesWithText("Accounts").fetchSemanticsNodes().isNotEmpty())

        // Navigate to Reports tab & verify PDF/XLSX/CSV export actions
        composeRule.onNodeWithText("Reports").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_xlsx_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_csv_button").assertIsDisplayed()

        // Navigate to More hub
        composeRule.onNodeWithText("More").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("More Modules").assertIsDisplayed()
        assert(composeRule.onAllNodesWithText("Categories").fetchSemanticsNodes().isNotEmpty())
        assert(composeRule.onAllNodesWithText("Budgets").fetchSemanticsNodes().isNotEmpty())
    }
}
