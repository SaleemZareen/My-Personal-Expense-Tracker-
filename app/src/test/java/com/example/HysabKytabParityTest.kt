package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.io.ExportBackupManager
import com.example.data.local.*
import com.example.data.repo.AccountingEngine
import com.example.data.repo.FinanceRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HysabKytabParityTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: UserPreferences
    private lateinit var repo: FinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferences(context)
        repo = FinanceRepository(db, prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // ---- 1. Opening / Closing Balance & Transfers & Same-Date Transactions ----

    @Test
    fun openingAndClosingBalance_handlesTransfersAdjustmentsAndSameDate() {
        val cash = AccountEntity(id = 1L, name = "Cash", type = AccountType.CASH, openingBalance = 1_000.0)
        val bank = AccountEntity(id = 2L, name = "ABL", type = AccountType.BANK, openingBalance = 5_000.0)
        val archived = AccountEntity(id = 3L, name = "Old", type = AccountType.BANK, openingBalance = 9_999.0, isArchived = true)
        val accounts = listOf(cash, bank, archived)

        val beforeStart = dateMillis(2026, Calendar.APRIL, 30, 23, 0)
        val periodStart = dateMillis(2026, Calendar.MAY, 1, 0, 0)
        val sameDayMorning = dateMillis(2026, Calendar.MAY, 10, 9, 0)
        val sameDayEvening = dateMillis(2026, Calendar.MAY, 10, 18, 30)
        val periodEnd = dateMillis(2026, Calendar.MAY, 31, 23, 59)
        val afterEnd = dateMillis(2026, Calendar.JUNE, 1, 1, 0)

        val txs = listOf(
            // Prior to May
            TransactionEntity(id = 1, type = TransactionType.INCOME, amount = 500.0, dateMillis = beforeStart, accountId = 1L),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 200.555, dateMillis = beforeStart, accountId = 2L),
            TransactionEntity(id = 3, type = TransactionType.TRANSFER, amount = 300.0, dateMillis = beforeStart, accountId = 2L, toAccountId = 1L),
            // Exactly on May 1 00:00 (must be in May, NOT in opening balance)
            TransactionEntity(id = 4, type = TransactionType.EXPENSE, amount = 50.0, dateMillis = periodStart, accountId = 1L),
            // Same-date multiple transactions on May 10
            TransactionEntity(id = 5, type = TransactionType.INCOME, amount = 100.25, dateMillis = sameDayMorning, accountId = 1L),
            TransactionEntity(id = 6, type = TransactionType.REFUND, amount = 20.10, dateMillis = sameDayMorning, accountId = 2L),
            TransactionEntity(id = 7, type = TransactionType.TRANSFER, amount = 400.0, dateMillis = sameDayEvening, accountId = 1L, toAccountId = 2L),
            TransactionEntity(id = 8, type = TransactionType.ADJUSTMENT, amount = -15.35, signedSourceAmount = -15.35, dateMillis = sameDayEvening, accountId = 2L),
            // After May (must NOT be in closing balance)
            TransactionEntity(id = 9, type = TransactionType.INCOME, amount = 777.0, dateMillis = afterEnd, accountId = 1L)
        )

        // Portfolio opening balance (excludes archived 9999):
        // base = 1000 + 5000 = 6000; beforeStart = +500 - 200.56 + 0 (transfer cancels) = +299.44 => 6299.44
        assertEquals(6_299.44, AccountingEngine.periodOpeningBalance(accounts, txs, periodStart), 0.001)
        // Cash opening: 1000 + 500 + 300 = 1800
        assertEquals(1_800.00, AccountingEngine.periodOpeningBalance(accounts, txs, periodStart, accountId = 1L), 0.001)
        // Bank opening: 5000 - 200.56 - 300 = 4499.44
        assertEquals(4_499.44, AccountingEngine.periodOpeningBalance(accounts, txs, periodStart, accountId = 2L), 0.001)

        // Portfolio closing: 6299.44 - 50 + 100.25 + 20.10 + 0 - 15.35 = 6354.44
        assertEquals(6_354.44, AccountingEngine.periodClosingBalance(accounts, txs, periodEnd), 0.001)
        // Cash closing: 1800 - 50 + 100.25 - 400 = 1450.25
        assertEquals(1_450.25, AccountingEngine.periodClosingBalance(accounts, txs, periodEnd, accountId = 1L), 0.001)
        // Bank closing: 4499.44 + 20.10 + 400 - 15.35 = 4904.19
        assertEquals(4_904.19, AccountingEngine.periodClosingBalance(accounts, txs, periodEnd, accountId = 2L), 0.001)
        // Sum of active account closings equals portfolio closing
        val sumLegs = AccountingEngine.periodClosingBalance(accounts, txs, periodEnd, 1L) +
            AccountingEngine.periodClosingBalance(accounts, txs, periodEnd, 2L)
        assertEquals(6_354.44, sumLegs, 0.001)
    }

    @Test
    fun signedBalanceEffect_transferCancelsPortfolioWideAndAdjustsBothLegs() {
        val transfer = TransactionEntity(
            type = TransactionType.TRANSFER,
            amount = 250.75,
            dateMillis = 1000L,
            accountId = 10L,
            toAccountId = 20L
        )
        assertEquals(0.0, AccountingEngine.signedBalanceEffect(transfer, accountId = null), 0.001)
        assertEquals(-250.75, AccountingEngine.signedBalanceEffect(transfer, accountId = 10L), 0.001)
        assertEquals(250.75, AccountingEngine.signedBalanceEffect(transfer, accountId = 20L), 0.001)
        assertEquals(0.0, AccountingEngine.signedBalanceEffect(transfer, accountId = 30L), 0.001)
    }

    // ---- 2. Refund Netting, Income Categories, Rounding & Percentage Share ----

    @Test
    fun netExpenseByCategory_netsRefundsDropsZeroOrNegativeAndExcludesTransfersAdjustments() {
        val txs = listOf(
            // Food: 100.10 + 50.005 (=50.01) - 30.11 = 120.00
            TransactionEntity(id = 1, type = TransactionType.EXPENSE, amount = 100.10, dateMillis = 1L, accountId = 1L, categoryId = 1L),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 50.005, dateMillis = 2L, accountId = 1L, categoryId = 1L),
            TransactionEntity(id = 3, type = TransactionType.REFUND, amount = 30.11, dateMillis = 3L, accountId = 1L, categoryId = 1L),
            // Shopping: fully refunded (omitted)
            TransactionEntity(id = 4, type = TransactionType.EXPENSE, amount = 200.0, dateMillis = 4L, accountId = 1L, categoryId = 2L),
            TransactionEntity(id = 5, type = TransactionType.REFUND, amount = 200.0, dateMillis = 5L, accountId = 1L, categoryId = 2L),
            // Fuel: over-refunded (omitted)
            TransactionEntity(id = 6, type = TransactionType.EXPENSE, amount = 50.0, dateMillis = 6L, accountId = 1L, categoryId = 3L),
            TransactionEntity(id = 7, type = TransactionType.REFUND, amount = 75.0, dateMillis = 7L, accountId = 1L, categoryId = 3L),
            // Ignored types
            TransactionEntity(id = 8, type = TransactionType.TRANSFER, amount = 900.0, dateMillis = 8L, accountId = 1L, toAccountId = 2L, categoryId = 1L),
            TransactionEntity(id = 9, type = TransactionType.ADJUSTMENT, amount = 500.0, signedSourceAmount = -500.0, dateMillis = 9L, accountId = 1L, categoryId = 1L),
            TransactionEntity(id = 10, type = TransactionType.INCOME, amount = 5_000.0, dateMillis = 10L, accountId = 1L, categoryId = 99L)
        )

        val netExp = AccountingEngine.netExpenseByCategory(txs)
        assertEquals(1, netExp.size)
        assertEquals(120.00, netExp[1L]!!, 0.001)
        assertFalse(netExp.containsKey(2L))
        assertFalse(netExp.containsKey(3L))

        val inc = AccountingEngine.incomeByCategory(txs)
        assertEquals(1, inc.size)
        assertEquals(5_000.0, inc[99L]!!, 0.001)
    }

    @Test
    fun percentageShareAndRounding_safeOnEmptyZeroAndNonFinite() {
        assertEquals(0.0, AccountingEngine.percentageShare(50.0, 0.0), 0.001)
        assertEquals(0.0, AccountingEngine.percentageShare(50.0, -10.0), 0.001)
        assertEquals(0.0, AccountingEngine.percentageShare(Double.NaN, 100.0), 0.001)
        assertEquals(0.0, AccountingEngine.percentageShare(10.0, Double.POSITIVE_INFINITY), 0.001)
        assertEquals(33.33, AccountingEngine.percentageShare(1.0, 3.0), 0.001)
        assertEquals(0.0, AccountingEngine.roundMoney(Double.NaN), 0.001)
        assertEquals(12.35, AccountingEngine.roundMoney(12.345), 0.001)
    }

    // ---- 3. Goals Minimum Monthly Saving ----

    @Test
    fun goalMonthlyMinimum_handlesFutureCompletedAndPastDue() {
        val now = dateMillis(2026, Calendar.MAY, 1)
        val sixtyDaysLater = now + 60L * 86_400_000L
        val pastDate = now - 10L * 86_400_000L

        val activeGoal = SavingsGoalEntity(name = "Laptop", targetAmount = 1000.0, currentAmount = 400.0, targetDateMillis = sixtyDaysLater)
        assertEquals(300.0, AccountingEngine.goalMonthlyMinimum(activeGoal, now), 0.001)

        val completedGoal = activeGoal.copy(isCompleted = true)
        assertEquals(0.0, AccountingEngine.goalMonthlyMinimum(completedGoal, now), 0.001)

        val fundedGoal = activeGoal.copy(currentAmount = 1200.0)
        assertEquals(0.0, AccountingEngine.goalMonthlyMinimum(fundedGoal, now), 0.001)

        val overdueGoal = SavingsGoalEntity(name = "Urgent", targetAmount = 500.0, currentAmount = 200.0, targetDateMillis = pastDate)
        assertEquals(300.0, AccountingEngine.goalMonthlyMinimum(overdueGoal, now), 0.001)
    }

    // ---- 4. Recurring Reminders & Budget Multi-Interval Ranges ----

    @Test
    fun nextReminderDueMillis_andCompleteReminderAndAdvance() = runBlocking {
        val base = dateMillis(2026, Calendar.JANUARY, 15, 9, 30)
        assertNull(AccountingEngine.nextReminderDueMillis(base, ReminderRecurrence.NEVER))
        assertEquals(dateMillis(2026, Calendar.JANUARY, 16, 9, 30), AccountingEngine.nextReminderDueMillis(base, ReminderRecurrence.DAILY))
        assertEquals(dateMillis(2026, Calendar.JANUARY, 22, 9, 30), AccountingEngine.nextReminderDueMillis(base, ReminderRecurrence.WEEKLY))
        assertEquals(dateMillis(2026, Calendar.FEBRUARY, 15, 9, 30), AccountingEngine.nextReminderDueMillis(base, ReminderRecurrence.MONTHLY))

        val accId = repo.saveAccount(AccountEntity(name = "Meezan", type = AccountType.BANK))
        val catId = db.categoryDao().insert(CategoryEntity(name = "Bills", type = CategoryType.EXPENSE))

        val remId = repo.saveReminder(
            ReminderEntity(
                title = "Internet Bill",
                notes = "PTCL",
                amount = 4500.0,
                dateMillis = base,
                timeText = "09:30",
                recurrence = ReminderRecurrence.MONTHLY,
                accountId = accId,
                categoryId = catId,
                vchType = TransactionType.EXPENSE
            )
        )
        val original = db.reminderDao().getAll().first { it.id == remId }
        val nextId = repo.completeReminderAndAdvance(original)
        assertNotNull(nextId)

        val all = db.reminderDao().getAll()
        assertEquals(2, all.size)
        val doneOne = all.first { it.id == remId }
        val nextOne = all.first { it.id == nextId }
        assertTrue(doneOne.isCompleted)
        assertFalse(nextOne.isCompleted)
        assertEquals(dateMillis(2026, Calendar.FEBRUARY, 15, 9, 30), nextOne.dateMillis)
        assertEquals(accId, nextOne.accountId)
        assertEquals(catId, nextOne.categoryId)
        assertEquals(ReminderRecurrence.MONTHLY, nextOne.recurrence)
        assertEquals(TransactionType.EXPENSE, nextOne.vchType)

        // One-time reminder marks done and does NOT spawn a new row
        val oneTimeId = repo.saveReminder(
            ReminderEntity(title = "Call Accountant", dateMillis = base, recurrence = ReminderRecurrence.NEVER)
        )
        val oneTime = db.reminderDao().getAll().first { it.id == oneTimeId }
        assertNull(repo.completeReminderAndAdvance(oneTime))
        assertEquals(3, db.reminderDao().getAll().size)
        assertTrue(db.reminderDao().getAll().first { it.id == oneTimeId }.isCompleted)
    }

    @Test
    fun budgetRangeForPeriod_coversAllFourIntervals() {
        for (period in BudgetPeriodType.all) {
            val (start, end) = AccountingEngine.budgetRangeForPeriod(period)
            assertTrue("Expected start <= end for $period", start <= end)
            val days = (end - start) / 86_400_000L
            when (period) {
                BudgetPeriodType.MONTHLY -> assertTrue("Monthly days=$days", days in 27..31)
                BudgetPeriodType.QUARTERLY -> assertTrue("Quarterly days=$days", days in 88..93)
                BudgetPeriodType.HALF_YEARLY -> assertTrue("Half-yearly days=$days", days in 179..185)
                BudgetPeriodType.YEARLY -> assertTrue("Yearly days=$days", days in 364..366)
            }
        }
    }

    // ---- 5. Starter Categories Parity (Insurance, Committee, Installment) ----

    @Test
    fun starterCategories_includeHysabKytabAdditions() = runBlocking {
        repo.ensureStarterCategoriesSynced()
        val expenseNames = db.categoryDao().getAll()
            .filter { it.type == CategoryType.EXPENSE && it.parentId == null }
            .map { it.name }
            .toSet()
        assertTrue(expenseNames.contains("Insurance"))
        assertTrue(expenseNames.contains("Committee"))
        assertTrue(expenseNames.contains("Installment"))
    }

    // ---- 6. Room MIGRATION_3_4 Non-Destructive Schema Upgrade ----

    @Test
    fun migration3To4_preservesLegacyRemindersAndAppliesColumnDefaults() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite DB
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `reminders` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `amount` REAL,
                                `dateMillis` INTEGER NOT NULL,
                                `timeText` TEXT NOT NULL,
                                `isCompleted` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_dateMillis` ON `reminders` (`dateMillis`)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val sqlDb = helper.writableDatabase
            sqlDb.execSQL(
                "INSERT INTO reminders (title, notes, amount, dateMillis, timeText, isCompleted, createdAt) " +
                    "VALUES ('Electricity Bill', 'LESCO', 8500.5, 1700000000000, '10:00', 0, 1699999999000)"
            )

            AppDatabase.MIGRATION_3_4.migrate(sqlDb)

            sqlDb.query(
                "SELECT title, notes, amount, dateMillis, timeText, isCompleted, recurrence, accountId, categoryId, vchType FROM reminders"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Electricity Bill", cursor.getString(0))
                assertEquals("LESCO", cursor.getString(1))
                assertEquals(8500.5, cursor.getDouble(2), 0.001)
                assertEquals(1700000000000L, cursor.getLong(3))
                assertEquals("10:00", cursor.getString(4))
                assertEquals(0, cursor.getInt(5))
                assertEquals(ReminderRecurrence.NEVER, cursor.getString(6))
                assertTrue(cursor.isNull(7))
                assertTrue(cursor.isNull(8))
                assertEquals(TransactionType.EXPENSE, cursor.getString(9))
                assertFalse(cursor.moveToNext())
            }
        } finally {
            helper.close()
        }
    }

    // ---- 7. Backup & Restore Round-Trip (v4 Reminders + Legacy Compatibility) ----

    @Test
    fun backupRestore_preservesReminderMetadataAndSupportsLegacyJson() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "HBL", type = AccountType.BANK, openingBalance = 10_000.0))
        val catId = db.categoryDao().insert(CategoryEntity(name = "Insurance", type = CategoryType.EXPENSE))
        repo.saveReminder(
            ReminderEntity(
                title = "Life Insurance",
                notes = "Annual",
                amount = 25_000.0,
                dateMillis = dateMillis(2026, Calendar.JULY, 1),
                timeText = "11:00",
                recurrence = ReminderRecurrence.MONTHLY,
                accountId = accId,
                categoryId = catId,
                vchType = TransactionType.EXPENSE
            )
        )

        val encryptedJson = ExportBackupManager.buildJsonBackup(db, passphrase = "StrongPassword#2026")
        db.reminderDao().deleteAll()
        db.accountDao().deleteAll()
        db.categoryDao().deleteAll()

        val summary = ExportBackupManager.restoreFromJson(db, encryptedJson, passphrase = "StrongPassword#2026")
        assertTrue(summary.checksumValid)
        val restored = db.reminderDao().getAll().single()
        assertEquals("Life Insurance", restored.title)
        assertEquals(ReminderRecurrence.MONTHLY, restored.recurrence)
        assertEquals(accId, restored.accountId)
        assertEquals(catId, restored.categoryId)
        assertEquals(TransactionType.EXPENSE, restored.vchType)

        // Legacy backup missing recurrence/accountId/categoryId/vchType fields
        val legacyRoot = JSONObject().apply {
            put("app", "My Finance Manager")
            put("version", 2)
            put("encrypted", false)
            put("payload", JSONObject().apply {
                put("accounts", JSONArray())
                put("transactions", JSONArray())
                put("reminders", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", 10L)
                        put("title", "Legacy Reminder")
                        put("dateMillis", 1700000000000L)
                        put("isCompleted", false)
                    })
                })
            })
        }
        ExportBackupManager.restoreFromJson(db, legacyRoot.toString())
        val legacyRestored = db.reminderDao().getAll().single()
        assertEquals("Legacy Reminder", legacyRestored.title)
        assertEquals(ReminderRecurrence.NEVER, legacyRestored.recurrence)
        assertNull(legacyRestored.accountId)
        assertNull(legacyRestored.categoryId)
        assertEquals(TransactionType.EXPENSE, legacyRestored.vchType)
    }

    // ---- 8. Repository Edit / Delete / People Action Accounting Consistency ----

    @Test
    fun repository_refundAndPeopleActionKeepBalancesConsistent() = runBlocking {
        val bankId = repo.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, openingBalance = 50_000.0))
        val catId = db.categoryDao().insert(CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE))

        val expId = repo.addTransaction(
            TransactionEntity(type = TransactionType.EXPENSE, amount = 4_000.0, dateMillis = dateMillis(2026, Calendar.MAY, 5), accountId = bankId, categoryId = catId)
        )
        repo.addTransaction(
            TransactionEntity(type = TransactionType.REFUND, amount = 1_500.0, dateMillis = dateMillis(2026, Calendar.MAY, 6), accountId = bankId, categoryId = catId)
        )
        assertEquals(47_500.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        assertEquals(2_500.0, AccountingEngine.netExpenseByCategory(db.transactionDao().getAll())[catId]!!, 0.001)

        // Delete the original expense -> balance jumps back by 4000
        val expTx = db.transactionDao().getById(expId)!!
        repo.deleteTransaction(expTx)
        assertEquals(51_500.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)

        // Lending (OWED_TO_ME) decreases bank balance as ADJUSTMENT (does not distort expense totals)
        val debtId = repo.saveDebt(
            DebtRecordEntity(
                personName = "Ali",
                direction = DebtDirection.OWED_TO_ME,
                principalAmount = 5_000.0,
                description = "Friendly loan",
                createdAt = dateMillis(2026, Calendar.MAY, 7)
            ),
            accountId = bankId
        )
        assertEquals(46_500.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        assertEquals(0.0, AccountingEngine.netExpenseByCategory(db.transactionDao().getAll()).values.sum(), 0.001)

        // Repayment restores cash and settles debt (over-repayment capped to remaining principal)
        repo.recordDebtRepayment(debtId = debtId, amount = 6_000.0, accountId = bankId, note = "Settled")
        assertEquals(51_500.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        val settled = db.debtDao().getDebtById(debtId)!!
        assertEquals(5_000.0, settled.repaidAmount, 0.001)
        assertTrue(settled.isSettled)
    }
}
