package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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

    private fun dismissWelcomeIfPresent() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_skip_button").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("fab_add_transaction").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("welcome_skip_button").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("welcome_skip_button").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("fab_add_transaction").fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun mainTabsAndReportsExportsRenderCleanly() {
        dismissWelcomeIfPresent()

        // Home tab & centered Add Transaction button render
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithTag("fab_add_transaction").assertIsDisplayed()

        // Navigate to Ledger tab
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

        // Bottom menu no longer shows More
        assert(composeRule.onAllNodesWithText("More").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun drawerNavigationClosesCleanlyAndSupportsPinning() {
        dismissWelcomeIfPresent()

        // Open side drawer
        composeRule.onNodeWithTag("header_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_close_button").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_item_budgets").assertExists()

        // Close drawer via explicit close button
        composeRule.onNodeWithTag("drawer_close_button").performClick()
        composeRule.waitForIdle()
        assert(composeRule.onAllNodesWithTag("drawer_close_button").fetchSemanticsNodes().isEmpty())

        // Open drawer again and navigate to Category
        composeRule.onNodeWithTag("header_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_item_category").performClick()
        composeRule.waitForIdle()

        // Drawer must stay closed and target screen must stay open
        assert(composeRule.onAllNodesWithTag("drawer_close_button").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Manage Categories").assertIsDisplayed()

        // Go back to Home, open drawer, pin it as icon-only rail, then unpin
        composeRule.onNodeWithText("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_pin_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pinned_unpin_button").assertIsDisplayed()
        assert(composeRule.onAllNodesWithTag("pinned_expand_button").fetchSemanticsNodes().isEmpty())
        assert(composeRule.onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().size == 1)
        composeRule.onNodeWithText("My Finance Manager").assertIsDisplayed()

        // Navigating via pinned sidebar must keep the frozen header locked on top (no duplicate menu button)
        composeRule.onNodeWithTag("pinned_item_accounts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("My Finance Manager").assertIsDisplayed()
        assert(composeRule.onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().size == 1)

        // Pressing Home from the pinned sidebar returns to Dashboard right underneath the frozen header
        composeRule.onNodeWithTag("pinned_item_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("My Finance Manager").assertIsDisplayed()
        assert(composeRule.onAllNodesWithContentDescription("Open menu").fetchSemanticsNodes().size == 1)

        composeRule.onNodeWithTag("pinned_unpin_button").performClick()
        composeRule.waitForIdle()
        assert(composeRule.onAllNodesWithTag("pinned_unpin_button").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun centerAddOpensHorizontalCategoryAndAccountGrids() {
        dismissWelcomeIfPresent()

        composeRule.onNodeWithTag("fab_add_transaction").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_horizontal_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_scroll_list")
            .performScrollToNode(hasTestTag("account_horizontal_grid"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_horizontal_grid").assertIsDisplayed()
    }

    @Test
    fun dashboardPeriodWaterDropSelectsAllFourPeriods() {
        dismissWelcomeIfPresent()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("dashboard_period_selector"))
        composeRule.waitForIdle()

        val todayTab = hasText("Today") and isSelectable()
        val weekTab = hasText("Week") and isSelectable()
        val monthTab = hasText("Month") and isSelectable()
        val yearTab = hasText("Year") and isSelectable()

        composeRule.onNode(todayTab).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(todayTab).assertIsSelected()

        composeRule.onNode(weekTab).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(weekTab).assertIsSelected()

        composeRule.onNode(monthTab).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(monthTab).assertIsSelected()

        composeRule.onNode(yearTab).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(yearTab).assertIsSelected()
    }

    @Test
    fun welcomeWalkthroughShowsSlidesGoogleSignInAndOfflineOption() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_pager").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("fab_add_transaction").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("welcome_pager").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Track Every Rupee Effortlessly").assertIsDisplayed()
            repeat(4) {
                composeRule.onNodeWithTag("welcome_next_button").performClick()
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithTag("welcome_google_sign_in_button").assertIsDisplayed()
            composeRule.onNodeWithTag("welcome_continue_offline").assertIsDisplayed()
            composeRule.onNodeWithTag("welcome_continue_offline").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("fab_add_transaction").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("fab_add_transaction").assertIsDisplayed()
        }
    }
}
