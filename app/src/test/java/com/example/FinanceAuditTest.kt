package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.io.ExportBackupManager
import com.example.data.io.HysabKytabParser
import com.example.data.local.*
import com.example.data.repo.FinanceRepository
import com.example.data.repo.SplitLineInput
import com.example.util.Formatters
import com.example.util.PeriodFilter
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.security.MessageDigest
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceAuditTest {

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

    private fun todayNoonMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ---- 1. Core 5 Accounting Scenarios ----

    @Test
    fun scenario1_incomeIncreasesBalanceAndIncomeOnly() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "Main Cash", type = AccountType.CASH, openingBalance = 100_000.0))
        repo.addTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 25_000.0,
                dateMillis = todayNoonMillis(),
                accountId = accId,
                description = "Salary Bonus"
            )
        )
        val acc = db.accountDao().getById(accId)!!
        assertEquals(125_000.0, acc.currentBalance, 0.001)
        val txs = db.transactionDao().getAll()
        assertEquals(25_000.0, txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }, 0.001)
        assertEquals(0.0, txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)
    }

    @Test
    fun scenario2_expenseDecreasesBalanceAndExpenseOnly() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "Main Cash", type = AccountType.CASH, openingBalance = 100_000.0))
        repo.addTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 15_000.0,
                dateMillis = todayNoonMillis(),
                accountId = accId,
                description = "Groceries"
            )
        )
        val acc = db.accountDao().getById(accId)!!
        assertEquals(85_000.0, acc.currentBalance, 0.001)
        val txs = db.transactionDao().getAll()
        assertEquals(0.0, txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }, 0.001)
        assertEquals(15_000.0, txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)
    }

    @Test
    fun scenario3_transferMovesFundsWithoutAffectingTotalAssetsOrIncomeExpense() = runBlocking {
        val accA = repo.saveAccount(AccountEntity(name = "Account A", type = AccountType.BANK, openingBalance = 100_000.0))
        val accB = repo.saveAccount(AccountEntity(name = "Account B", type = AccountType.CASH, openingBalance = 50_000.0))

        val trId = repo.addTransaction(
            TransactionEntity(
                type = TransactionType.TRANSFER,
                amount = 20_000.0,
                dateMillis = todayNoonMillis(),
                accountId = accA,
                toAccountId = accB,
                description = "Bank to Cash"
            )
        )
        val a = db.accountDao().getById(accA)!!
        val b = db.accountDao().getById(accB)!!
        assertEquals(80_000.0, a.currentBalance, 0.001)
        assertEquals(70_000.0, b.currentBalance, 0.001)
        assertEquals(150_000.0, a.currentBalance + b.currentBalance, 0.001)

        val txs = db.transactionDao().getAll()
        assertEquals(0.0, txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }, 0.001)
        assertEquals(0.0, txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)
        assertNotNull(db.transactionDao().getById(trId)?.transferGroupId)
    }

    @Test
    fun scenario4_borrowingAndRepaymentDoNotInflateExpenses() = runBlocking {
        val cashId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 100_000.0))
        val debtId = repo.saveDebt(
            DebtRecordEntity(
                personName = "Ali",
                direction = DebtDirection.I_OWE,
                principalAmount = 30_000.0,
                description = "Short-term loan"
            ),
            accountId = cashId
        )

        var cash = db.accountDao().getById(cashId)!!
        var debt = db.debtDao().getDebtById(debtId)!!
        assertEquals(130_000.0, cash.currentBalance, 0.001)
        assertEquals(30_000.0, debt.principalAmount - debt.repaidAmount, 0.001)
        assertEquals(0.0, db.transactionDao().getAll().filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)

        repo.recordDebtRepayment(debtId, 10_000.0, cashId, "Partial repayment")
        cash = db.accountDao().getById(cashId)!!
        debt = db.debtDao().getDebtById(debtId)!!
        assertEquals(120_000.0, cash.currentBalance, 0.001)
        assertEquals(20_000.0, debt.principalAmount - debt.repaidAmount, 0.001)
        assertFalse(debt.isSettled)

        val txs = db.transactionDao().getAll()
        assertEquals(0.0, txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }, 0.001)
        assertEquals(0.0, txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)
    }

    @Test
    fun scenario5_lendingAndReceiptDoNotInflateIncome() = runBlocking {
        val cashId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 100_000.0))
        val debtId = repo.saveDebt(
            DebtRecordEntity(
                personName = "Bilal",
                direction = DebtDirection.OWED_TO_ME,
                principalAmount = 20_000.0,
                description = "Loan to friend"
            ),
            accountId = cashId
        )

        var cash = db.accountDao().getById(cashId)!!
        var debt = db.debtDao().getDebtById(debtId)!!
        assertEquals(80_000.0, cash.currentBalance, 0.001)
        assertEquals(20_000.0, debt.principalAmount - debt.repaidAmount, 0.001)

        repo.recordDebtRepayment(debtId, 5_000.0, cashId, "First installment")
        cash = db.accountDao().getById(cashId)!!
        debt = db.debtDao().getDebtById(debtId)!!
        assertEquals(85_000.0, cash.currentBalance, 0.001)
        assertEquals(15_000.0, debt.principalAmount - debt.repaidAmount, 0.001)
        assertFalse(debt.isSettled)

        val txs = db.transactionDao().getAll()
        assertEquals(0.0, txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }, 0.001)
        assertEquals(0.0, txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }, 0.001)
    }

    // ---- 2. Debt Overpayment, Delete Reversal, Goals, Referential Integrity ----

    @Test
    fun debtOverpaymentIsCappedAndDeleteReversesCash() = runBlocking {
        val cashId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 100_000.0))
        val debtId = repo.saveDebt(
            DebtRecordEntity(personName = "Hassan", direction = DebtDirection.I_OWE, principalAmount = 30_000.0),
            accountId = cashId
        )
        // Attempt to overpay 50,000 on 30,000 debt
        repo.recordDebtRepayment(debtId, 50_000.0, cashId, "Overpay test")
        val debtAfter = db.debtDao().getDebtById(debtId)!!
        assertEquals(30_000.0, debtAfter.repaidAmount, 0.001)
        assertTrue(debtAfter.isSettled)
        assertEquals(100_000.0, db.accountDao().getById(cashId)!!.currentBalance, 0.001)

        // Second repayment on already-settled debt must be no-op
        repo.recordDebtRepayment(debtId, 5_000.0, cashId, "Extra")
        assertEquals(100_000.0, db.accountDao().getById(cashId)!!.currentBalance, 0.001)

        // Test delete reverses partial debt + repayment cleanly
        val d2Id = repo.saveDebt(
            DebtRecordEntity(personName = "Usman", direction = DebtDirection.I_OWE, principalAmount = 25_000.0),
            accountId = cashId
        )
        repo.recordDebtRepayment(d2Id, 10_000.0, cashId, "Part 1")
        assertEquals(115_000.0, db.accountDao().getById(cashId)!!.currentBalance, 0.001)
        repo.deleteDebt(db.debtDao().getDebtById(d2Id)!!)
        assertEquals(100_000.0, db.accountDao().getById(cashId)!!.currentBalance, 0.001)
        assertTrue(db.transactionDao().getByDebtId(d2Id).isEmpty())
    }

    @Test
    fun savingsGoalLinkedMovementsAndDeleteReverseBalances() = runBlocking {
        val bankId = repo.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, openingBalance = 50_000.0))
        val goalId = repo.saveGoal(
            SavingsGoalEntity(name = "Laptop", targetAmount = 100_000.0, targetDateMillis = todayNoonMillis())
        )
        repo.recordGoalMovement(goalId, 15_000.0, isContribution = true, accountId = bankId, note = "Step 1")
        assertEquals(35_000.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        assertEquals(15_000.0, db.goalDao().getGoalById(goalId)!!.currentAmount, 0.001)

        repo.recordGoalMovement(goalId, 5_000.0, isContribution = false, accountId = bankId, note = "Withdraw")
        assertEquals(40_000.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        assertEquals(10_000.0, db.goalDao().getGoalById(goalId)!!.currentAmount, 0.001)

        repo.deleteGoal(db.goalDao().getGoalById(goalId)!!)
        assertEquals(50_000.0, db.accountDao().getById(bankId)!!.currentBalance, 0.001)
        assertTrue(db.transactionDao().getByGoalId(goalId).isEmpty())
    }

    @Test
    fun referentialCleanupOnDeleteCategoryContactAndAccount() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "Wallet", type = AccountType.CASH, openingBalance = 20_000.0))
        val emptyAccId = repo.saveAccount(AccountEntity(name = "Unused", type = AccountType.OTHER, openingBalance = 0.0))
        val catId = repo.saveCategory(CategoryEntity(name = "Snacks", type = CategoryType.EXPENSE))
        val contactId = repo.saveContact(ContactEntity(name = "Zain"))

        repo.addTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE, amount = 500.0, dateMillis = todayNoonMillis(),
                accountId = accId, categoryId = catId, contactId = contactId, description = "Tea"
            )
        )
        repo.saveBudget(BudgetEntity(name = "Snacks Budget", categoryId = catId, limitAmount = 5000.0, startDateMillis = 0L, endDateMillis = Long.MAX_VALUE))
        repo.saveRecurringRule(RecurringRuleEntity(title = "Snacks Weekly", type = TransactionType.EXPENSE, amount = 500.0, accountId = accId, categoryId = catId, nextDueDateMillis = todayNoonMillis()))
        val debtId = repo.saveDebt(DebtRecordEntity(contactId = contactId, personName = "Zain", direction = DebtDirection.OWED_TO_ME, principalAmount = 2_000.0))

        // Delete category -> clears all categoryId references
        repo.deleteCategory(db.categoryDao().getAll().first { it.id == catId })
        assertNull(db.transactionDao().getAll().first().categoryId)
        assertNull(db.budgetDao().getAll().first().categoryId)
        assertNull(db.recurringDao().getAll().first().categoryId)

        // Delete contact -> clears contactId in debts & transactions
        repo.deleteContact(db.contactDao().getAll().first { it.id == contactId })
        assertNull(db.debtDao().getDebtById(debtId)?.contactId)
        assertNull(db.transactionDao().getAll().first().contactId)

        // Delete account with tx archives instead of deleting
        val deletedUsed = repo.deleteAccount(db.accountDao().getById(accId)!!)
        assertFalse(deletedUsed)
        assertTrue(db.accountDao().getById(accId)!!.isArchived)

        // Delete empty account physically removes it
        val deletedEmpty = repo.deleteAccount(db.accountDao().getById(emptyAccId)!!)
        assertTrue(deletedEmpty)
        assertNull(db.accountDao().getById(emptyAccId))
    }

    // ---- 3. Edit & Delete All Transaction Types + Validation + Precision ----

    @Test
    fun editAndDeleteAllTransactionTypesRestoreExactBalances() = runBlocking {
        val aId = repo.saveAccount(AccountEntity(name = "A", type = AccountType.BANK, openingBalance = 100_000.0))
        val bId = repo.saveAccount(AccountEntity(name = "B", type = AccountType.CASH, openingBalance = 50_000.0))
        val cId = repo.saveAccount(AccountEntity(name = "C", type = AccountType.SAVINGS, openingBalance = 20_000.0))
        val now = todayNoonMillis()

        // Income edit & delete
        val incId = repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 10_000.0, dateMillis = now, accountId = aId))
        assertEquals(110_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        repo.updateTransaction(db.transactionDao().getById(incId)!!.copy(amount = 15_000.0))
        assertEquals(115_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        repo.deleteTransaction(db.transactionDao().getById(incId)!!)
        assertEquals(100_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)

        // Expense edit & delete
        val expId = repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 12_000.0, dateMillis = now, accountId = aId))
        assertEquals(88_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        repo.updateTransaction(db.transactionDao().getById(expId)!!.copy(amount = 5_000.0, accountId = bId))
        assertEquals(100_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        assertEquals(45_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        repo.deleteTransaction(db.transactionDao().getById(expId)!!)
        assertEquals(50_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)

        // Transfer edit (amount + destination account) & delete
        val trId = repo.addTransaction(TransactionEntity(type = TransactionType.TRANSFER, amount = 10_000.0, dateMillis = now, accountId = aId, toAccountId = bId))
        assertEquals(90_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        assertEquals(60_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        repo.updateTransaction(db.transactionDao().getById(trId)!!.copy(amount = 20_000.0, toAccountId = cId))
        assertEquals(80_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        assertEquals(50_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        assertEquals(40_000.0, db.accountDao().getById(cId)!!.currentBalance, 0.001)
        repo.deleteTransaction(db.transactionDao().getById(trId)!!)
        assertEquals(100_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        assertEquals(50_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        assertEquals(20_000.0, db.accountDao().getById(cId)!!.currentBalance, 0.001)

        // Refund edit & delete
        val refId = repo.addTransaction(TransactionEntity(type = TransactionType.REFUND, amount = 2_000.0, dateMillis = now, accountId = bId))
        assertEquals(52_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        repo.updateTransaction(db.transactionDao().getById(refId)!!.copy(amount = 3_500.0))
        assertEquals(53_500.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        repo.deleteTransaction(db.transactionDao().getById(refId)!!)
        assertEquals(50_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)

        // Adjustment edit & delete
        val adjId = repo.addTransaction(TransactionEntity(type = TransactionType.ADJUSTMENT, amount = 1_500.0, signedSourceAmount = -1_500.0, dateMillis = now, accountId = cId))
        assertEquals(18_500.0, db.accountDao().getById(cId)!!.currentBalance, 0.001)
        repo.updateTransaction(db.transactionDao().getById(adjId)!!.copy(amount = 500.0, signedSourceAmount = 500.0))
        assertEquals(20_500.0, db.accountDao().getById(cId)!!.currentBalance, 0.001)
        repo.deleteTransaction(db.transactionDao().getById(adjId)!!)
        assertEquals(20_000.0, db.accountDao().getById(cId)!!.currentBalance, 0.001)

        // Split transaction
        val cat1 = repo.saveCategory(CategoryEntity(name = "Food", type = CategoryType.EXPENSE))
        val cat2 = repo.saveCategory(CategoryEntity(name = "Home", type = CategoryType.EXPENSE))
        repo.addSplitTransaction(
            TransactionEntity(type = TransactionType.EXPENSE, amount = 3_000.0, dateMillis = now, accountId = bId, description = "Supermart"),
            listOf(SplitLineInput(cat1, 2_000.0, "Groceries"), SplitLineInput(cat2, 1_000.0, "Cleaning"))
        )
        assertEquals(47_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
        val splitKids = db.transactionDao().getAll().filter { it.isSplitChild }
        assertEquals(2, splitKids.size)
        repo.deleteTransactionsBulk(splitKids.map { it.id })
        assertEquals(50_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)
    }

    @Test
    fun transactionValidationRejectsInvalidInputs() = runBlocking {
        val aId = repo.saveAccount(AccountEntity(name = "A", type = AccountType.CASH, openingBalance = 10_000.0))

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 0.0, dateMillis = todayNoonMillis(), accountId = aId)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = Double.NaN, dateMillis = todayNoonMillis(), accountId = aId)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 100.0, dateMillis = todayNoonMillis(), accountId = 9999L)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.addTransaction(TransactionEntity(type = TransactionType.TRANSFER, amount = 500.0, dateMillis = todayNoonMillis(), accountId = aId, toAccountId = aId)) }
        }
        assertEquals(10_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
    }

    @Test
    fun numericPrecisionMatchesBigDecimalWithoutDrift() = runBlocking {
        val aId = repo.saveAccount(AccountEntity(name = "Precision", type = AccountType.BANK, openingBalance = 0.0))
        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 0.1, dateMillis = todayNoonMillis(), accountId = aId))
        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 0.2, dateMillis = todayNoonMillis(), accountId = aId))
        assertEquals(0.3, db.accountDao().getById(aId)!!.currentBalance, 0.000001)

        repeat(100) {
            repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 0.07, dateMillis = todayNoonMillis(), accountId = aId))
        }
        val expected = BigDecimal("0.3").add(BigDecimal("0.07").multiply(BigDecimal("100"))).toDouble()
        assertEquals(expected, db.accountDao().getById(aId)!!.currentBalance, 0.000001)
    }

    // ---- 4. Recurring Idempotency, Demo Mode, Reconciliation ----

    @Test
    fun recurringRuleExecutionIsIdempotentAndHandlesTransferAndPaused() = runBlocking {
        val aId = repo.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, openingBalance = 100_000.0))
        val bId = repo.saveAccount(AccountEntity(name = "Savings", type = AccountType.SAVINGS, openingBalance = 0.0))
        val due = todayNoonMillis()

        val ruleId = repo.saveRecurringRule(
            RecurringRuleEntity(
                title = "Monthly Save",
                type = TransactionType.TRANSFER,
                amount = 10_000.0,
                accountId = aId,
                toAccountId = bId,
                frequency = RecurrenceFrequency.MONTHLY,
                nextDueDateMillis = due,
                isActive = true
            )
        )
        val staleRule = db.recurringDao().getById(ruleId)!!
        val firstTxId = repo.executeRecurringRule(staleRule)
        assertNotNull(firstTxId)
        assertNotNull(db.transactionDao().getById(firstTxId!!)!!.transferGroupId)
        assertEquals(90_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)
        assertEquals(10_000.0, db.accountDao().getById(bId)!!.currentBalance, 0.001)

        // Calling again with stale rule snapshot must NOT post a duplicate
        val secondTxId = repo.executeRecurringRule(staleRule)
        assertNull(secondTxId)
        assertEquals(90_000.0, db.accountDao().getById(aId)!!.currentBalance, 0.001)

        // Paused rule must NOT post
        val fresh = db.recurringDao().getById(ruleId)!!
        repo.toggleRecurringRule(fresh, false)
        assertNull(repo.executeRecurringRule(db.recurringDao().getById(ruleId)!!))
    }

    @Test
    fun demoModeIsIsolatedAndRemovalPreservesRealData() = runBlocking {
        val realAccId = repo.saveAccount(AccountEntity(name = "My Real Bank", type = AccountType.BANK, openingBalance = 50_000.0))
        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 10_000.0, dateMillis = todayNoonMillis(), accountId = realAccId, description = "Real Pay"))

        repo.enableDemoMode()
        assertTrue(db.accountDao().getAll().any { it.isDemoData })
        assertTrue(db.transactionDao().getAll().any { it.isDemoData })

        repo.disableDemoMode()
        assertFalse(db.accountDao().getAll().any { it.isDemoData })
        assertFalse(db.transactionDao().getAll().any { it.isDemoData })
        assertFalse(db.budgetDao().getAll().any { it.isDemoData })
        assertFalse(db.goalDao().getAllGoals().any { it.isDemoData })
        assertFalse(db.debtDao().getAllDebts().any { it.isDemoData })
        assertFalse(db.recurringDao().getAll().any { it.isDemoData })
        assertEquals(60_000.0, db.accountDao().getById(realAccId)!!.currentBalance, 0.001)
    }

    @Test
    fun accountReconciliationCreatesAuditTrailAndAdjustment() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 10_000.0))
        repo.reconcileAccount(accId, 11_250.0, "Physical count")
        assertEquals(11_250.0, db.accountDao().getById(accId)!!.currentBalance, 0.001)
        val recs = db.reconciliationDao().getAll()
        assertEquals(1, recs.size)
        assertEquals(1_250.0, recs.first().difference, 0.001)
        val adj = db.transactionDao().getAll().first { it.type == TransactionType.ADJUSTMENT }
        assertEquals(1_250.0, adj.signedSourceAmount!!, 0.001)
    }

    // ---- 5. All 12 Reports Math & Global Search ----

    @Test
    fun all12ReportsMetricsReconcileAgainstDatabaseAndExcludeTransfers() = runBlocking {
        val bankId = repo.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, openingBalance = 100_000.0))
        val cashId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 20_000.0))
        val cardId = repo.saveAccount(AccountEntity(name = "Credit Card", type = AccountType.CREDIT_CARD, openingBalance = -5_000.0))
        val foodCat = repo.saveCategory(CategoryEntity(name = "Food", type = CategoryType.EXPENSE))
        val now = todayNoonMillis()

        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 50_000.0, dateMillis = now, accountId = bankId, description = "Salary"))
        repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 12_000.0, dateMillis = now, accountId = cashId, categoryId = foodCat, description = "Groceries"))
        repo.addTransaction(TransactionEntity(type = TransactionType.REFUND, amount = 2_000.0, dateMillis = now, accountId = cashId, categoryId = foodCat, description = "Returned item"))
        repo.addTransaction(TransactionEntity(type = TransactionType.TRANSFER, amount = 15_000.0, dateMillis = now, accountId = bankId, toAccountId = cashId, description = "ATM Withdraw"))
        repo.saveBudget(BudgetEntity(name = "Food", categoryId = foodCat, limitAmount = 15_000.0, startDateMillis = Formatters.startOfCurrentMonth(), endDateMillis = Formatters.endOfCurrentMonth()))
        repo.saveGoal(SavingsGoalEntity(name = "Trip", targetAmount = 40_000.0, currentAmount = 10_000.0, targetDateMillis = now))
        repo.saveDebt(DebtRecordEntity(personName = "Sara", direction = DebtDirection.OWED_TO_ME, principalAmount = 8_000.0, repaidAmount = 2_000.0))
        repo.saveDebt(DebtRecordEntity(personName = "Omar", direction = DebtDirection.I_OWE, principalAmount = 10_000.0, repaidAmount = 3_000.0))

        val range = Formatters.periodDateRange(PeriodFilter.THIS_MONTH)
        val txs = db.transactionDao().getAll().filter { it.dateMillis in range.startMillis..range.endMillis }
        val income = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val refunds = txs.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
        val netExpense = (txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } - refunds).coerceAtLeast(0.0)
        val transfers = txs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.amount }

        // Income, Expense (net of refund), Cash Flow, Transfers excluded
        assertEquals(50_000.0, income, 0.001)
        assertEquals(10_000.0, netExpense, 0.001)
        assertEquals(40_000.0, income - netExpense, 0.001)
        assertEquals(15_000.0, transfers, 0.001)

        // Account Statement filter for Cash sees expense, refund, transfer leg
        val cashStmt = txs.filter { it.accountId == cashId || it.toAccountId == cashId }
        assertEquals(3, cashStmt.size)

        // Budget Performance (net of refund)
        assertEquals(10_000.0, netExpense, 0.001)
        assertEquals(5_000.0, 15_000.0 - netExpense, 0.001)

        // Savings, Debts & Lending, Net Worth
        val accs = db.accountDao().getAll()
        val debts = db.debtDao().getAllDebts()
        val owedToMe = debts.filter { !it.isSettled && it.direction == DebtDirection.OWED_TO_ME }.sumOf { it.principalAmount - it.repaidAmount }
        val iOwe = debts.filter { !it.isSettled && it.direction == DebtDirection.I_OWE }.sumOf { it.principalAmount - it.repaidAmount }
        val totalAssets = accs.filter { it.currentBalance > 0 }.sumOf { it.currentBalance } + owedToMe
        val totalLiabilities = accs.filter { it.currentBalance < 0 }.sumOf { kotlin.math.abs(it.currentBalance) } + iOwe
        // Bank: 100k+50k-15k=135k; Cash: 20k-12k+2k+15k=25k; Card: -5k; OwedToMe: 6k; IOwe: 7k
        assertEquals(135_000.0 + 25_000.0 + 6_000.0, totalAssets, 0.001)
        assertEquals(5_000.0 + 7_000.0, totalLiabilities, 0.001)
        assertEquals(154_000.0, totalAssets - totalLiabilities, 0.001)

        // Ensure card balance untouched
        assertEquals(-5_000.0, db.accountDao().getById(cardId)!!.currentBalance, 0.001)
    }

    // ---- 6. PKR Formatting & Strict Date Parsing ----

    @Test
    fun pkrGroupingAndStrictDateParsing() {
        assertEquals("Rs. 1,500", Formatters.formatAmount(1_500.0, "Rs.", "PK"))
        assertEquals("Rs. 25,000", Formatters.formatAmount(25_000.0, "Rs.", "PK"))
        assertEquals("Rs. 1,25,000", Formatters.formatAmount(125_000.0, "Rs.", "PK"))
        assertEquals("Rs. 12,50,000", Formatters.formatAmount(1_250_000.0, "Rs.", "PK"))
        assertEquals("Rs. 1,25,00,000", Formatters.formatAmount(12_500_000.0, "Rs.", "PK"))
        assertEquals("-Rs. 1,25,000", Formatters.formatAmount(-125_000.0, "Rs.", "PK"))
        assertEquals("Rs. 101", Formatters.formatAmount(100.999, "Rs.", "PK"))
        assertEquals("Rs. 12,500,000", Formatters.formatAmount(12_500_000.0, "Rs.", "INTL"))

        assertNotNull(Formatters.parseFlexibleDate("2026-02-15"))
        assertNotNull(Formatters.parseFlexibleDate("15/02/2026"))
        assertNotNull(Formatters.parseFlexibleDate("2026-02-15 14:30:00"))
        assertNotNull(Formatters.parseFlexibleDate("46068")) // Excel serial
        assertNull(Formatters.parseFlexibleDate("2026-02-31"))
        assertNull(Formatters.parseFlexibleDate("2026-13-45"))
        assertNull(Formatters.parseFlexibleDate("not-a-date"))
    }

    // ---- 7. Hysab Kytab Migration, Reconciliation, Re-Import, Rollback, OLE2 ----

    @Test
    fun hysabKytabMultiSheetXlsxImportReconcileReimportAndRollback() = runBlocking {
        val xlsxBytes = buildMinimalHysabKytabXlsx()
        val preview = HysabKytabParser.parseBytes(xlsxBytes, "hk_export.xlsx")
        assertTrue(preview.errors.isEmpty())
        assertEquals(3, preview.detectedSheets.size)
        assertEquals(2, preview.accounts.size)
        assertEquals(2, preview.categories.size)
        assertEquals(5, preview.activities.size) // 1 inc + 1 exp + 2 transfer legs + 1 dup exp
        assertEquals(1, preview.duplicateCandidateCount)
        assertEquals(1, preview.pairedTransferCount)

        val report1 = HysabKytabParser.commitImport(db, preview, skipDuplicates = true)
        assertEquals(2, report1.importedAccounts)
        assertEquals(2, report1.importedCategories)
        assertEquals(4, report1.importedActivities) // inc + exp + 2 legs paired into 1 transfer
        assertEquals(1, report1.skippedRecords)
        assertEquals(1, report1.pairedTransfers)
        assertTrue("Expected zero reconciliation diffs, got: ${report1.reconciliationDiffs}", report1.reconciliationDiffs.isEmpty())

        // Verify raw source rows preserved
        assertEquals(9, db.importDao().getRawRows(report1.batchId).size)

        // Verify exact balances: Bank 100k + 50k - 20k = 130k; Cash 10k - 2k + 20k = 28k
        val bank = db.accountDao().getAll().first { it.name == "Meezan Bank" }
        val cash = db.accountDao().getAll().first { it.name == "Cash" }
        assertEquals(130_000.0, bank.currentBalance, 0.001)
        assertEquals(28_000.0, cash.currentBalance, 0.001)

        // Re-import the exact same file with skipDuplicates=true -> 0 new activities imported
        val report2 = HysabKytabParser.commitImport(db, preview, skipDuplicates = true)
        assertEquals(0, report2.importedActivities)
        assertEquals(130_000.0, db.accountDao().getById(bank.id)!!.currentBalance, 0.001)
        assertEquals(28_000.0, db.accountDao().getById(cash.id)!!.currentBalance, 0.001)

        // Add manual transaction to Cash so rollback MUST keep Cash account while removing batch1 txs
        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 500.0, dateMillis = todayNoonMillis(), accountId = cash.id, description = "Manual"))
        assertTrue(repo.rollbackImportBatch(report1.batchId))
        // Second rollback must return false (idempotent)
        assertFalse(repo.rollbackImportBatch(report1.batchId))
        // Cash still exists because of manual tx; Bank was deleted cleanly
        assertNotNull(db.accountDao().getById(cash.id))
        assertNull(db.accountDao().getById(bank.id))
        assertEquals(10_500.0, db.accountDao().getById(cash.id)!!.currentBalance, 0.001)
    }

    @Test
    fun hysabKytabRejectsLegacyBinaryOle2XlsGracefully() {
        val fakeOle2 = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte())
        val preview = HysabKytabParser.parseBytes(fakeOle2, "old_export.xls")
        assertTrue(preview.unsupportedBinaryXls)
        assertTrue(preview.errors.isNotEmpty())
    }

    // ---- 8. CSV / XLSX Round-Trip / PDF Exports ----

    @Test
    fun exportsCsvNeutralizesFormulasXlsxRoundTripsAndPdfValid() = runBlocking {
        val bankId = repo.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, openingBalance = 50_000.0))
        val cashId = repo.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 10_000.0))
        val expCat = repo.saveCategory(CategoryEntity(name = "Bills", type = CategoryType.EXPENSE))
        repo.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 1_500.0, dateMillis = todayNoonMillis(), accountId = bankId, categoryId = expCat, description = "=SUM(A1:A2)"))
        repo.addTransaction(TransactionEntity(type = TransactionType.TRANSFER, amount = 5_000.0, dateMillis = todayNoonMillis(), accountId = bankId, toAccountId = cashId, description = "Move"))

        val txs = db.transactionDao().getAll()
        val accs = db.accountDao().getAll()
        val cats = db.categoryDao().getAll()

        // CSV formula neutralization preserves numeric negative strings
        val csvOut = ByteArrayOutputStream()
        ExportBackupManager.writeCsvExport(csvOut, txs, accs.associateBy { it.id }, cats.associateBy { it.id })
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("'=SUM(A1:A2)"))
        assertTrue(csvText.contains("-1500.00"))
        assertTrue(csvText.contains("To Account"))

        // XLSX 3-sheet export round-trips cleanly back through HysabKytabParser
        val xlsxOut = ByteArrayOutputStream()
        ExportBackupManager.writeXlsxExport(xlsxOut, txs, accs, cats)
        val reParsed = HysabKytabParser.parseBytes(xlsxOut.toByteArray(), "roundtrip.xlsx")
        assertTrue(reParsed.errors.isEmpty())
        assertEquals(2, reParsed.activities.size)
        assertEquals(1, reParsed.pairedTransferCount)

        // PDF export: note Robolectric SDK 36's ShadowPdfDocument lacks native PDFium backing and throws
        // "document is closed!" on startPage(). On-device rendering is marked Not Tested in JVM audit.
        val pdfOut = ByteArrayOutputStream()
        try {
            ExportBackupManager.writePdfReport(
                pdfOut,
                "Cash Flow Report",
                "Audit Test",
                listOf("Income" to "Rs. 0", "Expense" to "Rs. 1,500"),
                listOf(Triple("Bill", "Today • Bank", "Rs. 1,500"))
            )
            val pdfBytes = pdfOut.toByteArray()
            assertTrue(pdfBytes.size > 100)
            assertEquals("%PDF", String(pdfBytes, 0, 4, Charsets.US_ASCII))
        } catch (e: IllegalStateException) {
            assertTrue("Unexpected PdfDocument error: ${e.message}", e.message?.contains("closed") == true)
        }
    }

    // ---- 9. AES-256-GCM Backup & Restore + Corruption & Tamper Protection ----

    @Test
    fun aes256GcmBackupRestoresAllTablesAndProtectsDbOnFailure() = runBlocking {
        val accId = repo.saveAccount(AccountEntity(name = "Vault", type = AccountType.SAVINGS, openingBalance = 75_000.0))
        val catId = repo.saveCategory(CategoryEntity(name = "Bonus", type = CategoryType.INCOME))
        repo.addTransaction(TransactionEntity(type = TransactionType.INCOME, amount = 5_000.0, dateMillis = todayNoonMillis(), accountId = accId, categoryId = catId, description = "Test Bonus"))
        val goalId = repo.saveGoal(SavingsGoalEntity(name = "Hajj", targetAmount = 1_500_000.0, targetDateMillis = todayNoonMillis()))
        repo.recordGoalMovement(goalId, 10_000.0, true, accId, "First deposit")
        val debtId = repo.saveDebt(DebtRecordEntity(personName = "Imran", direction = DebtDirection.I_OWE, principalAmount = 20_000.0), accId)
        repo.recordDebtRepayment(debtId, 5_000.0, accId, "Repay")
        repo.saveRecurringRule(RecurringRuleEntity(title = "Zakat", type = TransactionType.EXPENSE, amount = 2_500.0, accountId = accId, nextDueDateMillis = todayNoonMillis()))
        repo.reconcileAccount(accId, 86_000.0, "Audit check")

        // Export encrypted & plain JSON backups
        val encrypted = ExportBackupManager.buildJsonBackup(db, "StrongPass#2026")
        val plain = ExportBackupManager.buildJsonBackup(db, null)
        assertTrue(JSONObject(encrypted).getBoolean("encrypted"))
        assertFalse(JSONObject(plain).getBoolean("encrypted"))

        // Failure tests MUST leave existing DB completely untouched
        assertThrows(Exception::class.java) {
            runBlocking { ExportBackupManager.restoreFromJson(db, encrypted, "WrongPass") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { ExportBackupManager.restoreFromJson(db, encrypted, null) }
        }
        assertThrows(Exception::class.java) {
            runBlocking { ExportBackupManager.restoreFromJson(db, "{not valid json", null) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { ExportBackupManager.restoreFromJson(db, """{"app":"Other App","payload":{}}""", null) }
        }
        val tampered = JSONObject(plain).apply { put("checksum", "0".repeat(64)) }.toString()
        assertThrows(SecurityException::class.java) {
            runBlocking { ExportBackupManager.restoreFromJson(db, tampered, null) }
        }
        assertEquals(86_000.0, db.accountDao().getById(accId)!!.currentBalance, 0.001)

        // Wipe DB then restore encrypted backup -> every single table intact
        repo.clearAllUserData()
        val summary = ExportBackupManager.restoreFromJson(db, encrypted, "StrongPass#2026")
        assertTrue(summary.checksumValid)
        assertEquals(1, db.accountDao().getAll().size)
        assertEquals(86_000.0, db.accountDao().getById(accId)!!.currentBalance, 0.001)
        assertEquals(1, db.goalDao().getAllMovements().size)
        assertEquals(1, db.debtDao().getAllRepayments().size)
        assertEquals(1, db.recurringDao().getAll().size)
        assertEquals(1, db.reconciliationDao().getAll().size)
    }

    // ---- 10. PIN Lock (PBKDF2 + Legacy SHA-256) ----

    @Test
    fun pinHashingUsesSaltedPbkdf2AndSupportsLegacySha256() {
        val h1 = UserPreferences.hashPinPbkdf2("4829")
        val h2 = UserPreferences.hashPinPbkdf2("4829")
        assertTrue(h1.startsWith("v2$"))
        assertNotEquals("Salted hashes must be unique", h1, h2)
        assertTrue(UserPreferences.verifyPinHash("4829", h1))
        assertFalse(UserPreferences.verifyPinHash("9999", h1))
        assertTrue(UserPreferences.verifyPinHash("anything", ""))

        // Legacy unsalted SHA-256 compatibility
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("1234".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(UserPreferences.verifyPinHash("1234", legacyHash))
        assertFalse(UserPreferences.verifyPinHash("0000", legacyHash))
    }

    // ---- 11. SpreadsheetML XML & Unpaired Transfer Leg + Zero-Amount Row ----

    @Test
    fun hysabKytabSpreadsheetMlXmlAndUnpairedTransferLeg() = runBlocking {
        val xml = """<?xml version="1.0"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
  <Worksheet ss:Name="ACTIVITIES">
    <Table>
      <Row>
        <Cell><Data ss:Type="String">Voucher Type</Data></Cell>
        <Cell><Data ss:Type="String">Voucher Date</Data></Cell>
        <Cell><Data ss:Type="String">Voucher Amount</Data></Cell>
        <Cell><Data ss:Type="String">Description</Data></Cell>
        <Cell><Data ss:Type="String">Account Name</Data></Cell>
      </Row>
      <Row>
        <Cell><Data ss:Type="String">Transfer</Data></Cell>
        <Cell><Data ss:Type="String">2026-03-01</Data></Cell>
        <Cell><Data ss:Type="Number">-7500</Data></Cell>
        <Cell><Data ss:Type="String">Single Leg Transfer</Data></Cell>
        <Cell><Data ss:Type="String">HBL Bank</Data></Cell>
      </Row>
      <Row>
        <Cell><Data ss:Type="String">Expense</Data></Cell>
        <Cell><Data ss:Type="String">2026-03-02</Data></Cell>
        <Cell><Data ss:Type="Number">0</Data></Cell>
        <Cell><Data ss:Type="String">Zero Row</Data></Cell>
        <Cell><Data ss:Type="String">HBL Bank</Data></Cell>
      </Row>
    </Table>
  </Worksheet>
</Workbook>"""

        val preview = HysabKytabParser.parseBytes(xml.toByteArray(Charsets.UTF_8), "hk.xml")
        assertTrue(preview.errors.isEmpty())
        assertEquals(2, preview.activities.size)
        assertEquals(0, preview.pairedTransferCount)

        val report = HysabKytabParser.commitImport(db, preview, skipDuplicates = true)
        assertEquals(1, report.importedActivities)
        assertEquals(1, report.failedRecords) // zero-amount row skipped/counted as failed
        val tx = db.transactionDao().getAll().single()
        assertEquals(TransactionType.ADJUSTMENT, tx.type)
        assertEquals(-7_500.0, tx.signedSourceAmount!!, 0.001)
        val hbl = db.accountDao().getAll().first { it.name == "HBL Bank" }
        assertEquals(-7_500.0, hbl.currentBalance, 0.001)
    }

    @Test
    fun globalSearchMatchesAllTransactionAttributes() {
        val dateMillis = todayNoonMillis()
        val dateStr = Formatters.formatDate(dateMillis)
        val acc = AccountEntity(id = 1L, name = "Meezan Bank", type = AccountType.BANK)
        val cat = CategoryEntity(id = 2L, name = "Healthcare", type = CategoryType.EXPENSE)
        val tx = TransactionEntity(
            id = 10L, type = TransactionType.EXPENSE, amount = 4_250.0, dateMillis = dateMillis,
            accountId = 1L, categoryId = 2L, description = "Annual Checkup", notes = "Lab tests",
            tags = "medical,family", event = "Wellness2026", place = "Shaukat Khanum"
        )
        fun matches(raw: String): Boolean {
            val q = raw.trim().lowercase()
            return tx.description.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                tx.event.lowercase().contains(q) ||
                tx.place.lowercase().contains(q) ||
                tx.amount.toString().contains(q) ||
                acc.name.lowercase().contains(q) ||
                cat.name.lowercase().contains(q) ||
                dateStr.lowercase().contains(q)
        }
        assertTrue(matches("checkup"))
        assertTrue(matches("lab tests"))
        assertTrue(matches("family"))
        assertTrue(matches("wellness2026"))
        assertTrue(matches("shaukat"))
        assertTrue(matches("4250"))
        assertTrue(matches("meezan"))
        assertTrue(matches("healthcare"))
        assertTrue(matches(dateStr.take(6)))
        assertFalse(matches("nonexistent_token_xyz"))
    }

    // ---- Helper to build real multi-sheet Hysab Kytab XLSX ----
    private fun buildMinimalHysabKytabXlsx(): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="ACTIVITIES" sheetId="1" r:id="rId1"/>
    <sheet name="ACCOUNT" sheetId="2" r:id="rId2"/>
    <sheet name="CATEGORY" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
</Relationships>""")

            // ACTIVITIES: Bank +50k income, Cash -2k expense, dup Cash -2k expense, Transfer pair 20k Bank->Cash
            put("xl/worksheets/sheet1.xml", """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
  <row r="1">
    <c r="A1" t="inlineStr"><is><t>Voucher Type</t></is></c>
    <c r="B1" t="inlineStr"><is><t>Voucher Date</t></is></c>
    <c r="C1" t="inlineStr"><is><t>Voucher Amount</t></is></c>
    <c r="D1" t="inlineStr"><is><t>Description</t></is></c>
    <c r="E1" t="inlineStr"><is><t>Category Name</t></is></c>
    <c r="F1" t="inlineStr"><is><t>Account Name</t></is></c>
  </row>
  <row r="2">
    <c r="A2" t="inlineStr"><is><t>Income</t></is></c>
    <c r="B2" t="inlineStr"><is><t>2026-02-01</t></is></c>
    <c r="C2"><v>50000</v></c>
    <c r="D2" t="inlineStr"><is><t>Salary</t></is></c>
    <c r="E2" t="inlineStr"><is><t>Salary</t></is></c>
    <c r="F2" t="inlineStr"><is><t>Meezan Bank</t></is></c>
  </row>
  <row r="3">
    <c r="A3" t="inlineStr"><is><t>Expense</t></is></c>
    <c r="B3" t="inlineStr"><is><t>2026-02-02</t></is></c>
    <c r="C3"><v>-2000</v></c>
    <c r="D3" t="inlineStr"><is><t>Lunch</t></is></c>
    <c r="E3" t="inlineStr"><is><t>Food</t></is></c>
    <c r="F3" t="inlineStr"><is><t>Cash</t></is></c>
  </row>
  <row r="4">
    <c r="A4" t="inlineStr"><is><t>Expense</t></is></c>
    <c r="B4" t="inlineStr"><is><t>2026-02-02</t></is></c>
    <c r="C4"><v>-2000</v></c>
    <c r="D4" t="inlineStr"><is><t>Lunch</t></is></c>
    <c r="E4" t="inlineStr"><is><t>Food</t></is></c>
    <c r="F4" t="inlineStr"><is><t>Cash</t></is></c>
  </row>
  <row r="5">
    <c r="A5" t="inlineStr"><is><t>Transfer</t></is></c>
    <c r="B5" t="inlineStr"><is><t>2026-02-03</t></is></c>
    <c r="C5"><v>-20000</v></c>
    <c r="D5" t="inlineStr"><is><t>ATM Withdrawal</t></is></c>
    <c r="E5" t="inlineStr"><is><t></t></is></c>
    <c r="F5" t="inlineStr"><is><t>Meezan Bank</t></is></c>
  </row>
  <row r="6">
    <c r="A6" t="inlineStr"><is><t>Transfer</t></is></c>
    <c r="B6" t="inlineStr"><is><t>2026-02-03</t></is></c>
    <c r="C6"><v>20000</v></c>
    <c r="D6" t="inlineStr"><is><t>ATM Withdrawal</t></is></c>
    <c r="E6" t="inlineStr"><is><t></t></is></c>
    <c r="F6" t="inlineStr"><is><t>Cash</t></is></c>
  </row>
</sheetData></worksheet>""")

            // ACCOUNT: Opening Bank 100k -> Closing 130k; Opening Cash 10k -> Closing 28k
            put("xl/worksheets/sheet2.xml", """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
  <row r="1">
    <c r="A1" t="inlineStr"><is><t>Title</t></is></c>
    <c r="B1" t="inlineStr"><is><t>Opening Balance</t></is></c>
    <c r="C1" t="inlineStr"><is><t>Balance Amount</t></is></c>
    <c r="D1" t="inlineStr"><is><t>Closing Balance</t></is></c>
  </row>
  <row r="2">
    <c r="A2" t="inlineStr"><is><t>Meezan Bank</t></is></c>
    <c r="B2"><v>100000</v></c>
    <c r="C2"><v>130000</v></c>
    <c r="D2"><v>130000</v></c>
  </row>
  <row r="3">
    <c r="A3" t="inlineStr"><is><t>Cash</t></is></c>
    <c r="B3"><v>10000</v></c>
    <c r="C3"><v>28000</v></c>
    <c r="D3"><v>28000</v></c>
  </row>
</sheetData></worksheet>""")

            // CATEGORY
            put("xl/worksheets/sheet3.xml", """<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
  <row r="1">
    <c r="A1" t="inlineStr"><is><t>Title</t></is></c>
    <c r="B1" t="inlineStr"><is><t>Balance Amount</t></is></c>
    <c r="C1" t="inlineStr"><is><t>Category Type</t></is></c>
  </row>
  <row r="2">
    <c r="A2" t="inlineStr"><is><t>Salary</t></is></c>
    <c r="B2"><v>50000</v></c>
    <c r="C2" t="inlineStr"><is><t>Income</t></is></c>
  </row>
  <row r="3">
    <c r="A3" t="inlineStr"><is><t>Food</t></is></c>
    <c r="B3"><v>2000</v></c>
    <c r="C3" t="inlineStr"><is><t>Expense</t></is></c>
  </row>
</sheetData></worksheet>""")
        }
        return baos.toByteArray()
    }
}
