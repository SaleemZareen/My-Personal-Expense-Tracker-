package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferences
import com.example.util.Formatters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsParityTest {

    @Test
    fun formatAmountWithPrecision_supportsZeroToThreeDecimalsInPkAndIntl() {
        assertEquals("Rs. 1,25,001", Formatters.formatAmountWithPrecision(125000.5, "Rs.", "PK", decimalPlaces = 0))
        assertEquals("Rs. 1,25,000.5", Formatters.formatAmountWithPrecision(125000.5, "Rs.", "PK", decimalPlaces = 1))
        assertEquals("Rs. 1,25,000.50", Formatters.formatAmountWithPrecision(125000.5, "Rs.", "PK", decimalPlaces = 2))
        assertEquals("Rs. 1,25,000.500", Formatters.formatAmountWithPrecision(125000.5, "Rs.", "PK", decimalPlaces = 3))

        assertEquals("Rs. 125,000.500", Formatters.formatAmountWithPrecision(125000.5, "Rs.", "INTL", decimalPlaces = 3))
        assertEquals("-Rs. 12,345.675", Formatters.formatAmountWithPrecision(-12345.675, "Rs.", "INTL", decimalPlaces = 3))
        assertEquals("Rs. ••••••", Formatters.formatAmountWithPrecision(500.0, "Rs.", "PK", decimalPlaces = 2, hidden = true))
    }

    @Test
    fun userPreferences_persistsExtendedProfileAddressDecimalsTravelDatesAndDashboardSwitches() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = UserPreferences(context)

        prefs.setProfileDetails("Ali Raza", "ali@example.com", "+92 300 1234567", "14 Aug 1995", "Male", "Salaried")
        prefs.setAddress("Karachi", "DHA Phase 6", "Street 4")
        prefs.setLocationTaggingEnabled(true)
        prefs.setDecimalPlaces(3)
        prefs.setNotificationPreferences(notificationsEnabled = true, budgetAlertsEnabled = false, reminderAutoPostEnabled = true)
        prefs.setTravelMode(true, "AED", "AED", 76.5, "Dubai", 1_765_000_000_000L, 1_765_500_000_000L)
        prefs.setDashboardSections(
            overview = false,
            accounts = true,
            expenseBreakdown = false,
            incomeBreakdown = true,
            budgets = false,
            recentTransactions = true
        )

        val saved = prefs.settings.first()
        assertEquals("Ali Raza", saved.profileName)
        assertEquals("ali@example.com", saved.profileEmail)
        assertEquals("+92 300 1234567", saved.profilePhone)
        assertEquals("14 Aug 1995", saved.profileDob)
        assertEquals("Male", saved.profileGender)
        assertEquals("Salaried", saved.profileUserType)

        assertEquals("Karachi", saved.addressCity)
        assertEquals("DHA Phase 6", saved.addressArea)
        assertEquals("Street 4", saved.addressStreet)
        assertTrue(saved.locationTaggingEnabled)

        assertEquals(3, saved.decimalPlaces)
        assertTrue(saved.notificationsEnabled)
        assertFalse(saved.budgetAlertsEnabled)
        assertTrue(saved.reminderAutoPostEnabled)

        assertTrue(saved.travelModeEnabled)
        assertEquals(1_765_000_000_000L, saved.travelStartDateMillis)
        assertEquals(1_765_500_000_000L, saved.travelEndDateMillis)

        assertFalse(saved.dashShowOverview)
        assertTrue(saved.dashShowAccounts)
        assertFalse(saved.dashShowExpenseBreakdown)
        assertTrue(saved.dashShowIncomeBreakdown)
        assertFalse(saved.dashShowBudgets)
        assertTrue(saved.dashShowRecentTransactions)
    }
}
