package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.RoundingMode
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
    companion object {
        fun roundMoney(value: Double): Double {
            if (!value.isFinite()) return 0.0
            return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
        }
    }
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
    val reminders: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val events: Flow<List<EventEntity>> = db.eventDao().observeAll()
    val investments: Flow<List<InvestmentEntity>> = db.investmentDao().observeAll()
    val settings: Flow<UserSettings> = preferences.settings

    suspend fun ensureStarterAccountsIfEmpty() = db.withTransaction {
        if (db.accountDao().getAll().isNotEmpty()) return@withTransaction
        val currency = preferences.settings.first().currencyCode.ifBlank { "PKR" }
        val defaults = listOf(
            AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 0.0, currentBalance = 0.0, currency = currency, notes = "Cash in hand"),
            AccountEntity(name = "Savings", type = AccountType.SAVINGS, openingBalance = 0.0, currentBalance = 0.0, currency = currency, notes = "Savings vault"),
            AccountEntity(name = "Bank Account", type = AccountType.BANK, openingBalance = 0.0, currentBalance = 0.0, currency = currency, notes = "Primary bank account"),
            AccountEntity(name = "Mobile Wallet", type = AccountType.MOBILE_WALLET, openingBalance = 0.0, currentBalance = 0.0, currency = currency, notes = "EasyPaisa / JazzCash / Nayapay"),
            AccountEntity(name = "Credit Card", type = AccountType.CREDIT_CARD, openingBalance = 0.0, currentBalance = 0.0, currency = currency, notes = "Card account")
        )
        defaults.forEach { db.accountDao().insert(it) }
    }

    suspend fun ensureStarterCategoriesIfEmpty() = ensureStarterCategoriesSynced()

    suspend fun ensureStarterCategoriesSynced() = db.withTransaction {
        val existingAll = db.categoryDao().getAll()
        val topLevelMap = existingAll
            .filter { it.parentId == null }
            .associateBy { "${it.type}::${it.name.trim().lowercase()}" }
            .toMutableMap()

        val parentDefaults = listOf(
            // Income categories (matching PDF p.15-16)
            CategoryEntity(name = "Salary", type = CategoryType.INCOME, iconKey = "payments", colorHex = "#1E7850"),
            CategoryEntity(name = "Other Income", type = CategoryType.INCOME, iconKey = "add_card", colorHex = "#1E7850"),
            CategoryEntity(name = "Gifts Received", type = CategoryType.INCOME, iconKey = "card_giftcard", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Investment", type = CategoryType.INCOME, iconKey = "trending_up", colorHex = "#2C7A7B"),
            CategoryEntity(name = "Allowance", type = CategoryType.INCOME, iconKey = "wallet", colorHex = "#1E7850"),
            CategoryEntity(name = "Business Income/Profit", type = CategoryType.INCOME, iconKey = "store", colorHex = "#2C7A7B"),
            CategoryEntity(name = "Transport Income", type = CategoryType.INCOME, iconKey = "directions_car", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Commission", type = CategoryType.INCOME, iconKey = "percent", colorHex = "#1E7850"),
            CategoryEntity(name = "Pension", type = CategoryType.INCOME, iconKey = "payments", colorHex = "#5E569E"),
            CategoryEntity(name = "Pocket Money", type = CategoryType.INCOME, iconKey = "wallet", colorHex = "#8A6A3A"),
            CategoryEntity(name = "Tutoring Income", type = CategoryType.INCOME, iconKey = "school", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Loan Received", type = CategoryType.INCOME, iconKey = "handshake", colorHex = "#5E569E"),
            CategoryEntity(name = "Bonus", type = CategoryType.INCOME, iconKey = "star", colorHex = "#1E7850"),
            CategoryEntity(name = "Freelance", type = CategoryType.INCOME, iconKey = "laptop", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Rent Received", type = CategoryType.INCOME, iconKey = "real_estate", colorHex = "#2C7A7B"),
            CategoryEntity(name = "Savings", type = CategoryType.INCOME, iconKey = "savings", colorHex = "#5E569E"),

            // Expense categories (matching PDF p.3-4)
            CategoryEntity(name = "Personal", type = CategoryType.EXPENSE, iconKey = "person", colorHex = "#5E569E"),
            CategoryEntity(name = "Food & Drink", type = CategoryType.EXPENSE, iconKey = "restaurant", colorHex = "#B43A44"),
            CategoryEntity(name = "Transport", type = CategoryType.EXPENSE, iconKey = "directions_car", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Grocery", type = CategoryType.EXPENSE, iconKey = "shopping_basket", colorHex = "#B43A44"),
            CategoryEntity(name = "Travel", type = CategoryType.EXPENSE, iconKey = "flight", colorHex = "#486581"),
            CategoryEntity(name = "Entertainment", type = CategoryType.EXPENSE, iconKey = "confirmation_number", colorHex = "#6B6380"),
            CategoryEntity(name = "Fuel & Maintenance", type = CategoryType.EXPENSE, iconKey = "local_gas_station", colorHex = "#8A6A3A"),
            CategoryEntity(name = "Bills & Utilities", type = CategoryType.EXPENSE, iconKey = "bolt", colorHex = "#8A6A3A"),
            CategoryEntity(name = "Medical", type = CategoryType.EXPENSE, iconKey = "local_hospital", colorHex = "#B43A44"),
            CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE, iconKey = "shopping_bag", colorHex = "#5E569E"),
            CategoryEntity(name = "Education", type = CategoryType.EXPENSE, iconKey = "school", colorHex = "#39446B"),
            CategoryEntity(name = "Office", type = CategoryType.EXPENSE, iconKey = "work", colorHex = "#525668"),
            CategoryEntity(name = "Home", type = CategoryType.EXPENSE, iconKey = "home", colorHex = "#5E569E"),
            CategoryEntity(name = "Rent Paid", type = CategoryType.EXPENSE, iconKey = "real_estate", colorHex = "#5E569E"),
            CategoryEntity(name = "Loan Paid", type = CategoryType.EXPENSE, iconKey = "handshake", colorHex = "#8F2A33"),
            CategoryEntity(name = "Donations/Charity", type = CategoryType.EXPENSE, iconKey = "volunteer_activism", colorHex = "#2C7A7B"),
            CategoryEntity(name = "Gifts", type = CategoryType.EXPENSE, iconKey = "card_giftcard", colorHex = "#6B6380"),
            CategoryEntity(name = "Family", type = CategoryType.EXPENSE, iconKey = "groups", colorHex = "#4F5D8C"),
            CategoryEntity(name = "Health & Fitness", type = CategoryType.EXPENSE, iconKey = "fitness_center", colorHex = "#1E7850"),
            CategoryEntity(name = "Wedding", type = CategoryType.EXPENSE, iconKey = "celebration", colorHex = "#5E569E"),
            CategoryEntity(name = "Mobile", type = CategoryType.EXPENSE, iconKey = "phone_android", colorHex = "#486581"),
            CategoryEntity(name = "Electronics", type = CategoryType.EXPENSE, iconKey = "devices", colorHex = "#525668"),
            CategoryEntity(name = "Insurance", type = CategoryType.EXPENSE, iconKey = "security", colorHex = "#2C7A7B"),
            CategoryEntity(name = "Committee", type = CategoryType.EXPENSE, iconKey = "groups", colorHex = "#5E569E"),
            CategoryEntity(name = "Installment", type = CategoryType.EXPENSE, iconKey = "calendar_month", colorHex = "#8A6A3A"),
            CategoryEntity(name = "Other Expenses", type = CategoryType.EXPENSE, iconKey = "receipt_long", colorHex = "#64748B")
        )

        for (cat in parentDefaults) {
            val key = "${cat.type}::${cat.name.trim().lowercase()}"
            if (!topLevelMap.containsKey(key)) {
                val id = db.categoryDao().insert(cat)
                topLevelMap[key] = cat.copy(id = id)
            }
        }

        // Default subcategories under parent Expense & Income categories
        val existingSubKeys = existingAll
            .filter { it.parentId != null }
            .map { "${it.type}::${it.parentId}::${it.name.trim().lowercase()}" }
            .toMutableSet()

        val subcategoryMap = mapOf(
            "${CategoryType.EXPENSE}::personal" to listOf("Grooming", "Haircut", "Laundry", "Self Care"),
            "${CategoryType.EXPENSE}::food & drink" to listOf("Restaurant", "Fast Food", "Tea & Coffee", "Snacks"),
            "${CategoryType.EXPENSE}::transport" to listOf("Ride Hailing", "Taxi / Rickshaw", "Bus / Train", "Parking"),
            "${CategoryType.EXPENSE}::grocery" to listOf("Vegetables & Fruits", "Dairy & Bakery", "Meat & Poultry", "Household Items"),
            "${CategoryType.EXPENSE}::travel" to listOf("Flight / Ticket", "Hotel", "Sightseeing", "Meals"),
            "${CategoryType.EXPENSE}::entertainment" to listOf("Movies", "Streaming", "Games", "Outings"),
            "${CategoryType.EXPENSE}::fuel & maintenance" to listOf("Petrol", "Diesel", "Oil Change", "Service & Repair"),
            "${CategoryType.EXPENSE}::bills & utilities" to listOf("Electricity", "Gas", "Water", "Internet", "TV / Cable"),
            "${CategoryType.EXPENSE}::medical" to listOf("Doctor Fee", "Medicines", "Lab Tests", "Hospital"),
            "${CategoryType.EXPENSE}::shopping" to listOf("Clothes", "Shoes", "Accessories", "Online Order"),
            "${CategoryType.EXPENSE}::education" to listOf("Tuition Fee", "Books", "Stationery", "Courses"),
            "${CategoryType.EXPENSE}::office" to listOf("Supplies", "Printing", "Commute", "Lunch"),
            "${CategoryType.EXPENSE}::home" to listOf("Repairs", "Furniture", "Cleaning", "Kitchen"),
            "${CategoryType.EXPENSE}::rent paid" to listOf("House Rent", "Shop Rent", "Office Rent"),
            "${CategoryType.EXPENSE}::donations/charity" to listOf("Zakat", "Sadqah", "Charity"),
            "${CategoryType.EXPENSE}::family" to listOf("Parents", "Kids", "Household Support"),
            "${CategoryType.EXPENSE}::health & fitness" to listOf("Gym", "Sports", "Supplements"),
            "${CategoryType.EXPENSE}::mobile" to listOf("Mobile Load", "Data Package", "Accessories"),
            "${CategoryType.EXPENSE}::electronics" to listOf("Phone", "Laptop", "Appliances", "Repair"),
            "${CategoryType.INCOME}::salary" to listOf("Monthly Salary", "Overtime", "Allowances"),
            "${CategoryType.INCOME}::business income/profit" to listOf("Sales", "Profit Share", "Consulting"),
            "${CategoryType.INCOME}::investment" to listOf("Dividend", "Capital Gain", "Mutual Fund"),
            "${CategoryType.INCOME}::freelance" to listOf("Project Payment", "Retainer", "Hourly Work"),
            "${CategoryType.INCOME}::rent received" to listOf("House Rent", "Shop Rent", "Office Rent")
        )

        val subsToInsert = mutableListOf<CategoryEntity>()
        subcategoryMap.forEach { (parentKey, children) ->
            val parent = topLevelMap[parentKey] ?: return@forEach
            children.forEach { childName ->
                val subKey = "${parent.type}::${parent.id}::${childName.lowercase()}"
                if (existingSubKeys.add(subKey)) {
                    subsToInsert.add(
                        CategoryEntity(
                            name = childName,
                            parentId = parent.id,
                            type = parent.type,
                            iconKey = parent.iconKey,
                            colorHex = parent.colorHex
                        )
                    )
                }
            }
        }
        if (subsToInsert.isNotEmpty()) {
            db.categoryDao().insertAll(subsToInsert)
        }
        preferences.markSeededDefaults()
    }

    // ---- Accounts ----
    suspend fun saveAccount(account: AccountEntity): Long = db.withTransaction {
        val cleanOpening = roundMoney(account.openingBalance)
        if (account.id == 0L) {
            db.accountDao().insert(
                account.copy(
                    openingBalance = cleanOpening,
                    currentBalance = cleanOpening
                )
            )
        } else {
            val existing = db.accountDao().getById(account.id)
            if (existing != null) {
                val deltaOpening = cleanOpening - existing.openingBalance
                db.accountDao().update(
                    account.copy(
                        openingBalance = cleanOpening,
                        currentBalance = roundMoney(existing.currentBalance + deltaOpening)
                    )
                )
            } else {
                db.accountDao().insert(
                    account.copy(
                        openingBalance = cleanOpening,
                        currentBalance = roundMoney(account.currentBalance)
                    )
                )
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
        require(targetBalance.isFinite()) { "Invalid reconciliation balance." }
        val account = db.accountDao().getById(accountId) ?: return@withTransaction
        val cleanTarget = roundMoney(targetBalance)
        val diff = roundMoney(cleanTarget - account.currentBalance)
        if (abs(diff) < 0.0001) return@withTransaction

        db.accountDao().setBalance(accountId, cleanTarget)
        db.reconciliationDao().insert(
            AccountReconciliationEntity(
                accountId = accountId,
                previousBalance = account.currentBalance,
                newBalance = cleanTarget,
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

    suspend fun deleteCategory(category: CategoryEntity) = db.withTransaction {
        db.transactionDao().clearCategoryRefs(category.id)
        db.budgetDao().clearCategoryRefs(category.id)
        db.recurringDao().clearCategoryRefs(category.id)
        db.categoryDao().delete(category)
    }

    // ---- Transactions (ACID double-entry balance engine) ----
    private suspend fun adjustAccountRounded(accountId: Long, delta: Double) {
        val acc = db.accountDao().getById(accountId) ?: return
        db.accountDao().setBalance(accountId, roundMoney(acc.currentBalance + delta))
    }

    private suspend fun applyBalanceEffect(tx: TransactionEntity, multiplier: Double) {
        val amt = roundMoney(abs(tx.amount)) * multiplier
        when (tx.type) {
            TransactionType.INCOME, TransactionType.REFUND -> {
                adjustAccountRounded(tx.accountId, amt)
            }
            TransactionType.EXPENSE -> {
                adjustAccountRounded(tx.accountId, -amt)
            }
            TransactionType.TRANSFER -> {
                adjustAccountRounded(tx.accountId, -amt)
                tx.toAccountId?.let { dest ->
                    adjustAccountRounded(dest, amt)
                }
            }
            TransactionType.ADJUSTMENT -> {
                val signed = roundMoney(tx.signedSourceAmount ?: tx.amount)
                adjustAccountRounded(tx.accountId, signed * multiplier)
            }
        }
    }

    private suspend fun validateTransaction(tx: TransactionEntity) {
        require(tx.amount.isFinite() && abs(tx.amount) > 0.0) { "Transaction amount must be positive." }
        require(tx.accountId > 0L && db.accountDao().getById(tx.accountId) != null) { "Valid source account required." }
        if (tx.type == TransactionType.TRANSFER) {
            val dest = tx.toAccountId
            require(dest != null && dest != tx.accountId && db.accountDao().getById(dest) != null) {
                "Transfer requires a distinct valid destination account."
            }
        }
    }

    suspend fun addTransaction(tx: TransactionEntity): Long = db.withTransaction {
        validateTransaction(tx)
        val groupId = if (tx.type == TransactionType.TRANSFER && tx.transferGroupId.isNullOrBlank()) {
            UUID.randomUUID().toString()
        } else tx.transferGroupId
        val clean = tx.copy(
            amount = roundMoney(abs(tx.amount)),
            signedSourceAmount = tx.signedSourceAmount?.let { roundMoney(it) },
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
        validateTransaction(updated)
        // Reverse old effect, apply new effect atomically
        applyBalanceEffect(previous, -1.0)
        val clean = updated.copy(
            amount = roundMoney(abs(updated.amount)),
            signedSourceAmount = updated.signedSourceAmount?.let { roundMoney(it) },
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
        // Reverse and remove any linked reserve adjustments so account balances stay exact
        val linkedTxs = db.transactionDao().getByGoalId(goal.id)
        linkedTxs.forEach { tx ->
            applyBalanceEffect(tx, -1.0)
            db.transactionDao().delete(tx)
        }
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
        val absAmt = roundMoney(abs(amount))
        if (absAmt <= 0.0) return@withTransaction
        val newAmount = roundMoney(
            if (isContribution) goal.currentAmount + absAmt else (goal.currentAmount - absAmt).coerceAtLeast(0.0)
        )
        var linkedTxId: Long? = null
        if (accountId != null) {
            // Adjust account balance cleanly via reserve adjustment without distorting income/expense
            val delta = if (isContribution) -absAmt else absAmt
            adjustAccountRounded(accountId, delta)
            linkedTxId = db.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = absAmt,
                    signedSourceAmount = delta,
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
    suspend fun deleteContact(contact: ContactEntity) = db.withTransaction {
        db.debtDao().clearContactRefs(contact.id)
        db.transactionDao().clearContactRefs(contact.id)
        db.contactDao().delete(contact)
    }

    // ---- Debts & Lending (no duplicate income/expense distortion) ----
    suspend fun saveDebt(debt: DebtRecordEntity, accountId: Long? = null): Long = db.withTransaction {
        val cleanPrincipal = roundMoney(abs(debt.principalAmount))
        require(cleanPrincipal > 0.0) { "Debt/loan principal must be positive." }
        val cleanDebt = debt.copy(
            principalAmount = cleanPrincipal,
            repaidAmount = roundMoney(debt.repaidAmount.coerceIn(0.0, cleanPrincipal))
        )
        val debtId = db.debtDao().insertDebt(cleanDebt)
        if (debt.id == 0L && accountId != null && db.accountDao().getById(accountId) != null) {
            // Borrowing (I_OWE): cash IN (+principal), liability UP.
            // Lending (OWED_TO_ME): cash OUT (-principal), receivable UP.
            // Recorded as ADJUSTMENT so income/expense reports are never distorted.
            val delta = if (cleanDebt.direction == DebtDirection.I_OWE) cleanPrincipal else -cleanPrincipal
            adjustAccountRounded(accountId, delta)
            db.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = cleanPrincipal,
                    signedSourceAmount = delta,
                    dateMillis = System.currentTimeMillis(),
                    timeText = Formatters.formatTimeNow(),
                    accountId = accountId,
                    debtId = debtId,
                    contactId = cleanDebt.contactId,
                    description = if (cleanDebt.direction == DebtDirection.I_OWE) {
                        "Borrowed from ${cleanDebt.personName}"
                    } else {
                        "Lent to ${cleanDebt.personName}"
                    },
                    notes = cleanDebt.description
                )
            )
        }
        debtId
    }

    suspend fun deleteDebt(debt: DebtRecordEntity) = db.withTransaction {
        // Reverse and remove all linked cash adjustments (both initial loan/borrowing and repayments)
        val linkedTxs = db.transactionDao().getByDebtId(debt.id)
        linkedTxs.forEach { tx ->
            applyBalanceEffect(tx, -1.0)
            db.transactionDao().delete(tx)
        }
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
        val remaining = roundMoney((debt.principalAmount - debt.repaidAmount).coerceAtLeast(0.0))
        if (remaining <= 0.0 || debt.isSettled) return@withTransaction
        val requested = roundMoney(abs(amount))
        if (requested <= 0.0) return@withTransaction
        // Cap repayment strictly at remaining principal so cash & liability/receivable never drift
        val appliedAmt = requested.coerceAtMost(remaining)
        val newRepaid = roundMoney(debt.repaidAmount + appliedAmt)
        var linkedTxId: Long? = null
        if (accountId != null && db.accountDao().getById(accountId) != null) {
            // Paying money I owe decreases my cash; receiving repayment increases my cash.
            // Uses ADJUSTMENT with signedSourceAmount so it never falsely inflates income/expenses.
            val delta = if (debt.direction == DebtDirection.OWED_TO_ME) appliedAmt else -appliedAmt
            adjustAccountRounded(accountId, delta)
            linkedTxId = db.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amount = appliedAmt,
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
                isSettled = newRepaid >= debt.principalAmount - 0.005
            )
        )
        db.debtDao().insertRepayment(
            DebtRepaymentEntity(
                debtId = debtId,
                amount = appliedAmt,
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

    suspend fun executeRecurringRule(rule: RecurringRuleEntity): Long? = db.withTransaction {
        // Real idempotent execution: re-read authoritative rule state inside the DB transaction
        val fresh = db.recurringDao().getById(rule.id) ?: return@withTransaction null
        if (!fresh.isActive || fresh.nextDueDateMillis != rule.nextDueDateMillis) {
            return@withTransaction null
        }
        if (fresh.type == TransactionType.TRANSFER &&
            (fresh.toAccountId == null || fresh.toAccountId == fresh.accountId)
        ) {
            return@withTransaction null
        }
        val cleanAmt = roundMoney(abs(fresh.amount))
        if (cleanAmt <= 0.0) return@withTransaction null

        val tx = TransactionEntity(
            type = fresh.type,
            amount = cleanAmt,
            dateMillis = fresh.nextDueDateMillis,
            timeText = Formatters.formatTimeNow(),
            accountId = fresh.accountId,
            toAccountId = fresh.toAccountId,
            transferGroupId = if (fresh.type == TransactionType.TRANSFER) UUID.randomUUID().toString() else null,
            categoryId = fresh.categoryId,
            description = fresh.title,
            notes = fresh.description.ifBlank { "Posted from recurring schedule" },
            recurringRuleId = fresh.id
        )
        val txId = db.transactionDao().insert(tx)
        applyBalanceEffect(tx, 1.0)

        val cal = Calendar.getInstance().apply { timeInMillis = fresh.nextDueDateMillis }
        when (fresh.frequency) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
            RecurrenceFrequency.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_YEAR, fresh.intervalDays.coerceAtLeast(1))
        }
        db.recurringDao().update(
            fresh.copy(
                nextDueDateMillis = cal.timeInMillis,
                lastGeneratedAt = System.currentTimeMillis()
            )
        )
        txId
    }

    // ---- Import Rollback (idempotent & preserves accounts/categories with manual transactions) ----
    suspend fun rollbackImportBatch(batchId: Long): Boolean = db.withTransaction {
        val batch = db.importDao().getBatchById(batchId) ?: return@withTransaction false
        if (batch.isRolledBack) return@withTransaction false

        val txs = db.transactionDao().getByBatch(batchId)
        txs.forEach { applyBalanceEffect(it, -1.0) }
        db.transactionDao().deleteByBatch(batchId)

        // Safely delete only batch-created accounts/categories that have zero remaining references
        db.accountDao().getAll().filter { it.importBatchId == batchId }.forEach { acc ->
            if (db.transactionDao().countByAccount(acc.id) == 0) {
                db.accountDao().delete(acc)
            }
        }
        val usedBudgetCatIds = db.budgetDao().getAll().mapNotNull { it.categoryId }.toSet()
        val usedRecurringCatIds = db.recurringDao().getAll().mapNotNull { it.categoryId }.toSet()
        db.categoryDao().getAll().filter { it.importBatchId == batchId }.forEach { cat ->
            if (db.transactionDao().countByCategory(cat.id) == 0 &&
                cat.id !in usedBudgetCatIds &&
                cat.id !in usedRecurringCatIds
            ) {
                db.categoryDao().delete(cat)
            }
        }

        db.importDao().deleteRawRows(batchId)
        db.importDao().markRolledBack(batchId)
        true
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

    // ---- Reminders ----
    suspend fun saveReminder(reminder: ReminderEntity): Long = db.reminderDao().insert(reminder)
    suspend fun toggleReminderDone(reminder: ReminderEntity) {
        db.reminderDao().update(reminder.copy(isCompleted = !reminder.isCompleted))
    }
    /**
     * Marks a reminder done; if it repeats (DAILY/WEEKLY/MONTHLY), also schedules the next occurrence.
     */
    suspend fun completeReminderAndAdvance(reminder: ReminderEntity): Long? = db.withTransaction {
        db.reminderDao().update(reminder.copy(isCompleted = true))
        val nextDue = AccountingEngine.nextReminderDueMillis(reminder.dateMillis, reminder.recurrence)
            ?: return@withTransaction null
        db.reminderDao().insert(
            reminder.copy(
                id = 0L,
                dateMillis = nextDue,
                isCompleted = false,
                createdAt = System.currentTimeMillis()
            )
        )
    }
    suspend fun deleteReminder(reminder: ReminderEntity) = db.reminderDao().delete(reminder)

    // ---- Events ----
    suspend fun saveEvent(event: EventEntity): Long = db.eventDao().insert(event)
    suspend fun deleteEvent(event: EventEntity) = db.eventDao().delete(event)

    // ---- Investments ----
    suspend fun saveInvestment(investment: InvestmentEntity): Long =
        db.investmentDao().insert(investment.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteInvestment(investment: InvestmentEntity) = db.investmentDao().delete(investment)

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
        db.reminderDao().deleteAll()
        db.eventDao().deleteAll()
        db.investmentDao().deleteAll()
        db.importDao().deleteAllRawRows()
        db.importDao().deleteAllBatches()
        db.accountDao().deleteAll()
        db.categoryDao().deleteAll()
        preferences.setDemoMode(false)
        ensureStarterCategoriesSynced()
        ensureStarterAccountsIfEmpty()
    }
}

