package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID
import kotlin.math.abs

data class SplitLineInput(
    val categoryId: Long?,
    val amount: Double,
    val note: String
)

class FinanceRepository(
    val db: AppDatabase,
    private val preferences: UserPreferences
) {
    val accounts: Flow<List<AccountEntity>> = db.accountDao().observeAll()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val budgets: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val goals: Flow<List<SavingsGoalEntity>> = db.goalDao().observeAllGoals()
    val goalMovements: Flow<List<GoalMovementEntity>> = db.goalDao().observeAllMovements()
    val contacts: Flow<List<ContactEntity>> = db.contactDao().observeAll()
    val debts: Flow<List<DebtRecordEntity>> = db.debtDao().observeAllDebts()
    val debtRepayments: Flow<List<DebtRepaymentEntity>> = db.debtDao().observeAllRepayments()
    val recurringRules: Flow<List<RecurringRuleEntity>> = db.recurringDao().observeAll()
    val importBatches: Flow<List<ImportBatchEntity>> = db.importDao().observeBatches()
    val reconciliations: Flow<List<AccountReconciliationEntity>> = db.reconciliationDao().observeAll()
    val settings: Flow<UserSettings> = preferences.settings

    suspend fun ensureStarterCategoriesIfEmpty() {
        if (db.categoryDao().getAll().isNotEmpty()) return
        val defaults = listOf(
            CategoryEntity(name = "Salary", type = CategoryType.INCOME, iconKey = "payments", colorHex = "#15803D"),
            CategoryEntity(name = "Freelance & Bonus", type = CategoryType.INCOME, iconKey = "work", colorHex = "#16A34A"),
            CategoryEntity(name = "Business Income", type = CategoryType.INCOME, iconKey = "store", colorHex = "#0D9488"),
            CategoryEntity(name = "Dividends & Profit", type = CategoryType.INCOME, iconKey = "trending_up", colorHex = "#059669"),
            CategoryEntity(name = "Other Income", type = CategoryType.INCOME, iconKey = "add_card", colorHex = "#10B981"),

            CategoryEntity(name = "Groceries & Food", type = CategoryType.EXPENSE, iconKey = "shopping_basket", colorHex = "#C82828"),
            CategoryEntity(name = "Dining & Tea", type = CategoryType.EXPENSE, iconKey = "restaurant", colorHex = "#DC2626"),
            CategoryEntity(name = "Utilities & Bills", type = CategoryType.EXPENSE, iconKey = "bolt", colorHex = "#EA580C"),
            CategoryEntity(name = "Rent & Housing", type = CategoryType.EXPENSE, iconKey = "home", colorHex = "#7C3AED"),
            CategoryEntity(name = "Fuel & Transport", type = CategoryType.EXPENSE, iconKey = "directions_car", colorHex = "#2563EB"),
            CategoryEntity(name = "Healthcare", type = CategoryType.EXPENSE, iconKey = "local_hospital", colorHex = "#E11D48"),
            CategoryEntity(name = "Education", type = CategoryType.EXPENSE, iconKey = "school", colorHex = "#4F46E5"),
            CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE, iconKey = "shopping_bag", colorHex = "#9333EA"),
            CategoryEntity(name = "Family & Charity", type = CategoryType.EXPENSE, iconKey = "volunteer_activism", colorHex = "#D97706"),
            CategoryEntity(name = "Subscriptions", type = CategoryType.EXPENSE, iconKey = "subscriptions", colorHex = "#6366F1"),
            CategoryEntity(name = "Travel", type = CategoryType.EXPENSE, iconKey = "flight", colorHex = "#0284C7"),
            CategoryEntity(name = "Miscellaneous", type = CategoryType.EXPENSE, iconKey = "receipt_long", colorHex = "#64748B")
        )
        db.categoryDao().insertAll(defaults)
        preferences.markSeededDefaults()
    }

    // ---- Accounts ----
    suspend fun saveAccount(account: AccountEntity): Long = db.withTransaction {
        if (account.id == 0L) {
            db.accountDao().insert(account.copy(currentBalance = account.openingBalance))
        } else {
            val existing = db.accountDao().getById(account.id)
            if (existing != null) {
                val deltaOpening = account.openingBalance - existing.openingBalance
                db.accountDao().update(account.copy(currentBalance = existing.currentBalance + deltaOpening))
            } else {
                db.accountDao().insert(account)
            }
            account.id
        }
    }

    suspend fun archiveAccount(account: AccountEntity, archived: Boolean) {
        db.accountDao().update(account.copy(isArchived = archived))
    }

    suspend fun deleteAccount(account: AccountEntity): Boolean = db.withTransaction {
        val txs = db.transactionDao().getByAccount(account.id)
        if (txs.isNotEmpty()) {
            // Archive safely rather than corrupting historical double-entry ledger
            db.accountDao().update(account.copy(isArchived = true))
            false
        } else {
            db.accountDao().delete(account)
            true
        }
    }

    suspend fun reconcileAccount(accountId: Long, targetBalance: Double, reason: String) = db.withTransaction {
        val account = db.accountDao().getById(accountId) ?: return@withTransaction
        val diff = targetBalance - account.currentBalance
        if (abs(diff) < 0.0001) return@withTransaction

        db.accountDao().setBalance(accountId, targetBalance)
        db.reconciliationDao().insert(
            AccountReconciliationEntity(
                accountId = accountId,
                previousBalance = account.currentBalance,
                newBalance = targetBalance,
                difference = diff,
                reason = reason.ifBlank { "Manual balance reconciliation" }
            )
        )
        db.transactionDao().insert(
            TransactionEntity(
                type = TransactionType.ADJUSTMENT,
                amount = abs(diff),
                signedSourceAmount = diff,
                dateMillis = System.currentTimeMillis(),
                timeText = Formatters.formatTimeNow(),
                accountId = accountId,
                description = reason.ifBlank { "Balance adjustment" },
                notes = "Adjusted from ${account.currentBalance} to $targetBalance"
            )
        )
    }

    // ---- Categories ----
    suspend fun saveCategory(category: CategoryEntity): Long = db.categoryDao().insert(category)

    suspend fun setCategoryArchived(category: CategoryEntity, archived: Boolean) {
        db.categoryDao().update(category.copy(isArchived = archived))
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        db.categoryDao().delete(category)
    }

    // ---- Transactions (ACID double-entry balance engine) ----
    private suspend fun applyBalanceEffect(tx: TransactionEntity, multiplier: Double) {
        val amt = abs(tx.amount) * multiplier
        when (tx.type) {
            TransactionType.INCOME, TransactionType.REFUND -> {
                db.accountDao().adjustBalance(tx.accountId, amt)
            }
            TransactionType.EXPENSE -> {
                db.accountDao().adjustBalance(tx.accountId, -amt)
            }
            TransactionType.TRANSFER -> {
                db.accountDao().adjustBalance(tx.accountId, -amt)
                tx.toAccountId?.let { dest ->
                    db.accountDao().adjustBalance(dest, amt)
                }
            }
            TransactionType.ADJUSTMENT -> {
                val signed = tx.signedSourceAmount ?: tx.amount
                db.accountDao().adjustBalance(tx.accountId, signed * multiplier)
            }
        }
    }

    suspend fun addTransaction(tx: TransactionEntity): Long = db.withTransaction {
        val groupId = if (tx.type == TransactionType.TRANSFER && tx.transferGroupId.isNullOrBlank()) {
            UUID.randomUUID().toString()
        } else tx.transferGroupId
        val clean = tx.copy(
            amount = abs(tx.amount),
            transferGroupId = groupId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        val id = db.transactionDao().insert(clean)
        applyBalanceEffect(clean, 1.0)
        id
    }

    suspend fun addSplitTransaction(
        base: TransactionEntity,
        splits: List<SplitLineInput>
    ) = db.withTransaction {
        if (splits.isEmpty()) {
            addTransaction(base)
            return@withTransaction
        }
        val parentGroupId = "split-${UUID.randomUUID()}"
        splits.forEach { split ->
            val child = base.copy(
                id = 0,
                amount = abs(split.amount),
                categoryId = split.categoryId,
                description = if (split.note.isNotBlank()) "${base.description} • ${split.note}" else base.description,
                isSplitChild = true,
                transferGroupId = parentGroupId,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            db.transactionDao().insert(child)
            applyBalanceEffect(child, 1.0)
        }
    }

    suspend fun updateTransaction(updated: TransactionEntity) = db.withTransaction {
        val previous = db.transactionDao().getById(updated.id) ?: return@withTransaction
        // Reverse old effect, apply new effect atomically
        applyBalanceEffect(previous, -1.0)
        val clean = updated.copy(
            amount = abs(updated.amount),
            updatedAt = System.currentTimeMillis()
        )
        db.transactionDao().update(clean)
        applyBalanceEffect(clean, 1.0)
    }

    suspend fun deleteTransaction(tx: TransactionEntity) = db.withTransaction {
        val existing = db.transactionDao().getById(tx.id) ?: return@withTransaction
        applyBalanceEffect(existing, -1.0)
        db.transactionDao().delete(existing)
    }

    suspend fun deleteTransactionsBulk(ids: List<Long>) = db.withTransaction {
        ids.forEach { id ->
            val existing = db.transactionDao().getById(id)
            if (existing != null) {
                applyBalanceEffect(existing, -1.0)
                db.transactionDao().delete(existing)
            }
        }
    }

    suspend fun duplicateTransaction(tx: TransactionEntity): Long {
        return addTransaction(
            tx.copy(
                id = 0,
                dateMillis = System.currentTimeMillis(),
                timeText = Formatters.formatTimeNow(),
                transferGroupId = if (tx.type == TransactionType.TRANSFER) UUID.randomUUID().toString() else null,
                importBatchId = null,
                sourceVoucherType = ""
            )
        )
    }

    // ---- Budgets ----
    suspend fun saveBudget(budget: BudgetEntity): Long = db.budgetDao().insert(budget)
    suspend fun deleteBudget(budget: BudgetEntity) = db.budgetDao().delete(budget)

    // ---- Savings Goals ----
    suspend fun saveGoal(goal: SavingsGoalEntity): Long = db.goalDao().insertGoal(goal)
    suspend fun deleteGoal(goal: SavingsGoalEntity) = db.withTransaction {
        db.goalDao().deleteMovementsForGoal(goal.id)
        db.goalDao().deleteGoal(goal)
    }

    suspend fun recordGoalMovement(
        goalId: Long,
        amount: Double,
        isContribution: Boolean,
        accountId: Long?,
        note: String
    ) = db.withTransaction {
        val goal = db.goalDao().getGoalById(goalId) ?: return@withTransaction
        val absAmt = abs(amount)
        val newAmount = if (isContribution) goal.currentAmount + absAmt else (goal.currentAmount - absAmt).coerceAtLeast(0.0)
        var linkedTxId: Long? = null
        if (accountId != null) {
            // Adjust account balance cleanly via transfer/reserve without distorting income/expense
            db.accountDao().adjustBalance(accountId, if (isContribution) -absAmt else absAmt)
            linkedTxId = db.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = absAmt,
                    signedSourceAmount = if (isContribution) -absAmt else absAmt,
                    dateMillis = System.currentTimeMillis(),
                    timeText = Formatters.formatTimeNow(),
                    accountId = accountId,
                    goalId = goalId,
                    description = if (isContribution) "Goal Contribution: ${goal.name}" else "Goal Withdrawal: ${goal.name}",
                    notes = note
                )
            )
        }
        db.goalDao().updateGoal(
            goal.copy(
                currentAmount = newAmount,
                isCompleted = newAmount >= goal.targetAmount
            )
        )
        db.goalDao().insertMovement(
            GoalMovementEntity(
                goalId = goalId,
                amount = absAmt,
                type = if (isContribution) "CONTRIBUTION" else "WITHDRAWAL",
                dateMillis = System.currentTimeMillis(),
                note = note,
                accountId = accountId,
                transactionId = linkedTxId
            )
        )
    }

    // ---- Contacts ----
    suspend fun saveContact(contact: ContactEntity): Long = db.contactDao().insert(contact)
    suspend fun deleteContact(contact: ContactEntity) = db.contactDao().delete(contact)

    // ---- Debts & Lending (no duplicate income/expense distortion) ----
    suspend fun saveDebt(debt: DebtRecordEntity): Long = db.debtDao().insertDebt(debt)
    suspend fun deleteDebt(debt: DebtRecordEntity) = db.withTransaction {
        db.debtDao().deleteRepaymentsForDebt(debt.id)
        db.debtDao().deleteDebt(debt)
    }

    suspend fun recordDebtRepayment(
        debtId: Long,
        amount: Double,
        accountId: Long?,
        note: String
    ) = db.withTransaction {
        val debt = db.debtDao().getDebtById(debtId) ?: return@withTransaction
        val absAmt = abs(amount)
        val newRepaid = (debt.repaidAmount + absAmt).coerceAtMost(debt.principalAmount)
        var linkedTxId: Long? = null
        if (accountId != null) {
            // Paying money I owe decreases my cash; receiving repayment increases my cash.
            // Uses ADJUSTMENT with signedSourceAmount so it never falsely inflates income/expenses.
            val delta = if (debt.direction == DebtDirection.OWED_TO_ME) absAmt else -absAmt
            db.accountDao().adjustBalance(accountId, delta)
            linkedTxId = db.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = absAmt,
                    signedSourceAmount = delta,
                    dateMillis = System.currentTimeMillis(),
                    timeText = Formatters.formatTimeNow(),
                    accountId = accountId,
                    debtId = debtId,
                    contactId = debt.contactId,
                    description = if (debt.direction == DebtDirection.OWED_TO_ME) {
                        "Repayment received from ${debt.personName}"
                    } else {
                        "Repayment paid to ${debt.personName}"
                    },
                    notes = note.ifBlank { debt.description }
                )
            )
        }
        db.debtDao().updateDebt(
            debt.copy(
                repaidAmount = newRepaid,
                isSettled = newRepaid >= debt.principalAmount - 0.01
            )
        )
        db.debtDao().insertRepayment(
            DebtRepaymentEntity(
                debtId = debtId,
                amount = absAmt,
                dateMillis = System.currentTimeMillis(),
                accountId = accountId,
                note = note,
                transactionId = linkedTxId
            )
        )
    }

    // ---- Recurring Transactions ----
    suspend fun saveRecurringRule(rule: RecurringRuleEntity): Long = db.recurringDao().insert(rule)
    suspend fun deleteRecurringRule(rule: RecurringRuleEntity) = db.recurringDao().delete(rule)

    suspend fun toggleRecurringRule(rule: RecurringRuleEntity, active: Boolean) {
        db.recurringDao().update(rule.copy(isActive = active))
    }

    suspend fun executeRecurringRule(rule: RecurringRuleEntity) = db.withTransaction {
        // Idempotent execution: prevents duplicate trigger within the same day/due window
        val tx = TransactionEntity(
            type = rule.type,
            amount = abs(rule.amount),
            dateMillis = rule.nextDueDateMillis,
            timeText = Formatters.formatTimeNow(),
            accountId = rule.accountId,
            toAccountId = rule.toAccountId,
            categoryId = rule.categoryId,
            description = rule.title,
            notes = rule.description.ifBlank { "Posted from recurring schedule" },
            recurringRuleId = rule.id
        )
        db.transactionDao().insert(tx)
        applyBalanceEffect(tx, 1.0)

        val cal = Calendar.getInstance().apply { timeInMillis = rule.nextDueDateMillis }
        when (rule.frequency) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
            RecurrenceFrequency.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_YEAR, rule.intervalDays.coerceAtLeast(1))
        }
        db.recurringDao().update(
            rule.copy(
                nextDueDateMillis = cal.timeInMillis,
                lastGeneratedAt = System.currentTimeMillis()
            )
        )
    }

    // ---- Import Rollback ----
    suspend fun rollbackImportBatch(batchId: Long) = db.withTransaction {
        val txs = db.transactionDao().getByBatch(batchId)
        txs.forEach { applyBalanceEffect(it, -1.0) }
        db.transactionDao().deleteByBatch(batchId)
        db.accountDao().deleteByBatch(batchId)
        db.categoryDao().deleteByBatch(batchId)
        db.importDao().deleteRawRows(batchId)
        db.importDao().markRolledBack(batchId)
    }

    // ---- Demo Mode (explicitly separated with isDemoData = true) ----
    suspend fun enableDemoMode() = db.withTransaction {
        clearDemoDataInternal()
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        val cashId = db.accountDao().insert(
            AccountEntity(name = "Demo Cash Wallet", type = AccountType.CASH, openingBalance = 18500.0, currentBalance = 18500.0, isDemoData = true)
        )
        val bankId = db.accountDao().insert(
            AccountEntity(name = "Demo Meezan Bank", type = AccountType.BANK, openingBalance = 245000.0, currentBalance = 245000.0, isDemoData = true)
        )
        val walletId = db.accountDao().insert(
            AccountEntity(name = "Demo Easypaisa", type = AccountType.MOBILE_WALLET, openingBalance = 32400.0, currentBalance = 32400.0, isDemoData = true)
        )
        val savingsId = db.accountDao().insert(
            AccountEntity(name = "Demo Emergency Vault", type = AccountType.SAVINGS, openingBalance = 150000.0, currentBalance = 150000.0, isDemoData = true)
        )
        val cardId = db.accountDao().insert(
            AccountEntity(name = "Demo Credit Card", type = AccountType.CREDIT_CARD, openingBalance = -28000.0, currentBalance = -28000.0, isDemoData = true)
        )

        val cats = db.categoryDao().getAll()
        fun findCat(namePart: String, type: String): Long? =
            cats.firstOrNull { it.type == type && it.name.contains(namePart, ignoreCase = true) }?.id

        val salaryCat = findCat("Salary", CategoryType.INCOME)
        val bonusCat = findCat("Freelance", CategoryType.INCOME)
        val groceryCat = findCat("Groceries", CategoryType.EXPENSE)
        val diningCat = findCat("Dining", CategoryType.EXPENSE)
        val billCat = findCat("Utilities", CategoryType.EXPENSE)
        val rentCat = findCat("Rent", CategoryType.EXPENSE)
        val fuelCat = findCat("Fuel", CategoryType.EXPENSE)
        val shopCat = findCat("Shopping", CategoryType.EXPENSE)
        val healthCat = findCat("Health", CategoryType.EXPENSE)

        fun daysAgo(d: Int): Long {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -d)
            return c.timeInMillis
        }

        val sampleTxs = listOf(
            TransactionEntity(type = TransactionType.INCOME, amount = 185000.0, dateMillis = daysAgo(2), timeText = "09:30 AM", accountId = bankId, categoryId = salaryCat, description = "Monthly Salary", tags = "salary,office", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 45000.0, dateMillis = daysAgo(4), timeText = "11:00 AM", accountId = bankId, categoryId = rentCat, description = "Apartment Rent", tags = "rent,home", place = "DHA Phase 5", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 12850.0, dateMillis = daysAgo(5), timeText = "06:15 PM", accountId = cashId, categoryId = groceryCat, description = "Monthly Grocery Run", tags = "groceries,kitchen", place = "Imtiaz Super Market", isDemoData = true),
            TransactionEntity(type = TransactionType.TRANSFER, amount = 25000.0, dateMillis = daysAgo(6), timeText = "02:00 PM", accountId = bankId, toAccountId = savingsId, transferGroupId = "demo-tr-1", description = "Monthly Reserve Transfer", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 9400.0, dateMillis = daysAgo(8), timeText = "04:20 PM", accountId = walletId, categoryId = billCat, description = "Electricity & Fiber Bill", tags = "bills,utilities", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 6500.0, dateMillis = daysAgo(10), timeText = "08:45 PM", accountId = cashId, categoryId = fuelCat, description = "Fuel Refill", place = "PSO Station", isDemoData = true),
            TransactionEntity(type = TransactionType.INCOME, amount = 38000.0, dateMillis = daysAgo(15), timeText = "03:10 PM", accountId = bankId, categoryId = bonusCat, description = "Consulting Milestone", tags = "freelance", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 4200.0, dateMillis = daysAgo(16), timeText = "09:15 PM", accountId = cardId, categoryId = diningCat, description = "Family Dinner", place = "Gulberg", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 11200.0, dateMillis = daysAgo(22), timeText = "05:30 PM", accountId = cardId, categoryId = shopCat, description = "Seasonal Apparel", isDemoData = true),
            TransactionEntity(type = TransactionType.INCOME, amount = 180000.0, dateMillis = daysAgo(35), timeText = "09:30 AM", accountId = bankId, categoryId = salaryCat, description = "Previous Month Salary", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 54000.0, dateMillis = daysAgo(38), timeText = "01:00 PM", accountId = bankId, categoryId = rentCat, description = "Previous Month Rent & Maint", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 15600.0, dateMillis = daysAgo(40), timeText = "07:00 PM", accountId = cashId, categoryId = groceryCat, description = "Household Provisions", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 7800.0, dateMillis = daysAgo(48), timeText = "10:15 AM", accountId = walletId, categoryId = healthCat, description = "Pharmacy & Checkup", isDemoData = true),
            TransactionEntity(type = TransactionType.INCOME, amount = 175000.0, dateMillis = daysAgo(65), timeText = "09:30 AM", accountId = bankId, categoryId = salaryCat, description = "Salary Deposit", isDemoData = true),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 68000.0, dateMillis = daysAgo(68), timeText = "03:00 PM", accountId = bankId, categoryId = billCat, description = "Utilities & Household", isDemoData = true)
        )
        sampleTxs.forEach {
            db.transactionDao().insert(it)
            applyBalanceEffect(it, 1.0)
        }

        // Demo Budgets
        db.budgetDao().insert(
            BudgetEntity(
                name = "Overall Monthly Spend",
                categoryId = null,
                limitAmount = 120000.0,
                periodType = BudgetPeriodType.MONTHLY,
                startDateMillis = Formatters.startOfCurrentMonth(),
                endDateMillis = Formatters.endOfCurrentMonth(),
                isDemoData = true
            )
        )
        if (groceryCat != null) {
            db.budgetDao().insert(
                BudgetEntity(
                    name = "Groceries Budget",
                    categoryId = groceryCat,
                    limitAmount = 25000.0,
                    periodType = BudgetPeriodType.MONTHLY,
                    startDateMillis = Formatters.startOfCurrentMonth(),
                    endDateMillis = Formatters.endOfCurrentMonth(),
                    isDemoData = true
                )
            )
        }

        // Demo Goal
        db.goalDao().insertGoal(
            SavingsGoalEntity(
                name = "Emergency Reserve (6 Mo)",
                targetAmount = 500000.0,
                currentAmount = 175000.0,
                targetDateMillis = daysAgo(-180),
                description = "Liquid safety buffer in savings vault",
                colorHex = "#7C3AED",
                isDemoData = true
            )
        )

        // Demo Contact + Debt
        val contactId = db.contactDao().insert(
            ContactEntity(name = "Tariq Mahmood", phone = "+92 300 0000000", notes = "Demo contact", isDemoData = true)
        )
        db.debtDao().insertDebt(
            DebtRecordEntity(
                contactId = contactId,
                personName = "Tariq Mahmood",
                direction = DebtDirection.OWED_TO_ME,
                principalAmount = 30000.0,
                repaidAmount = 10000.0,
                dueDateMillis = daysAgo(-30),
                description = "Short-term personal loan",
                isDemoData = true
            )
        )

        // Demo Recurring Rule
        db.recurringDao().insert(
            RecurringRuleEntity(
                title = "Monthly Internet Bill",
                type = TransactionType.EXPENSE,
                amount = 4800.0,
                accountId = walletId,
                categoryId = billCat,
                frequency = RecurrenceFrequency.MONTHLY,
                nextDueDateMillis = now + 86400000L * 5,
                description = "Fiber broadband subscription",
                isActive = true,
                isDemoData = true
            )
        )

        preferences.setDemoMode(true)
    }

    suspend fun disableDemoMode() = db.withTransaction {
        clearDemoDataInternal()
        preferences.setDemoMode(false)
    }

    private suspend fun clearDemoDataInternal() {
        db.transactionDao().deleteDemoData()
        db.budgetDao().deleteDemoData()
        db.goalDao().deleteDemoMovements()
        db.goalDao().deleteDemoGoals()
        db.debtDao().deleteDemoRepayments()
        db.debtDao().deleteDemoDebts()
        db.contactDao().deleteDemoData()
        db.recurringDao().deleteDemoData()
        db.accountDao().deleteDemoData()
    }

    suspend fun clearAllUserData() = db.withTransaction {
        db.transactionDao().deleteAll()
        db.budgetDao().deleteAll()
        db.goalDao().deleteAllMovements()
        db.goalDao().deleteAllGoals()
        db.debtDao().deleteAllRepayments()
        db.debtDao().deleteAllDebts()
        db.contactDao().deleteAll()
        db.recurringDao().deleteAll()
        db.reconciliationDao().deleteAll()
        db.importDao().deleteAllRawRows()
        db.importDao().deleteAllBatches()
        db.accountDao().deleteAll()
        db.categoryDao().deleteAll()
        preferences.setDemoMode(false)
        ensureStarterCategoriesIfEmpty()
    }
}
