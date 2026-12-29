package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object AccountType {
    const val CASH = "CASH"
    const val BANK = "BANK"
    const val MOBILE_WALLET = "MOBILE_WALLET"
    const val INTERNATIONAL_BANK = "INTERNATIONAL_BANK"
    const val SAVINGS = "SAVINGS"
    const val CREDIT_CARD = "CREDIT_CARD"
    const val PERSONAL_LENDING = "PERSONAL_LENDING"
    const val OTHER = "OTHER"

    val all = listOf(CASH, BANK, MOBILE_WALLET, INTERNATIONAL_BANK, PERSONAL_LENDING, SAVINGS, CREDIT_CARD, OTHER)

    fun label(type: String): String = when (type) {
        CASH -> "Cash"
        BANK -> "Pakistan Bank"
        MOBILE_WALLET -> "Mobile Wallet"
        INTERNATIONAL_BANK -> "Intl Bank / Vault"
        SAVINGS -> "Savings"
        CREDIT_CARD -> "Credit Card"
        PERSONAL_LENDING -> "People Account"
        else -> "Other"
    }

    fun isLiability(type: String): Boolean = type == CREDIT_CARD
}

object TransactionType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
    const val TRANSFER = "TRANSFER"
    const val ADJUSTMENT = "ADJUSTMENT"
    const val REFUND = "REFUND"

    val all = listOf(INCOME, EXPENSE, TRANSFER, ADJUSTMENT, REFUND)

    fun label(type: String): String = when (type) {
        INCOME -> "Income"
        EXPENSE -> "Expense"
        TRANSFER -> "Transfer"
        ADJUSTMENT -> "Adjustment"
        REFUND -> "Refund"
        else -> type
    }
}

object CategoryType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}

object BudgetPeriodType {
    const val MONTHLY = "MONTHLY"
    const val QUARTERLY = "QUARTERLY"
    const val HALF_YEARLY = "HALF_YEARLY"
    const val YEARLY = "YEARLY"
    const val CUSTOM = "CUSTOM"

    val all = listOf(MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY)

    fun label(type: String): String = when (type) {
        MONTHLY -> "Monthly"
        QUARTERLY -> "Quarterly"
        HALF_YEARLY -> "Half-Yearly"
        YEARLY -> "Yearly"
        else -> "Custom"
    }
}

object ReminderRecurrence {
    const val NEVER = "NEVER"
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"

    val all = listOf(NEVER, DAILY, WEEKLY, MONTHLY)

    fun label(value: String): String = when (value.uppercase()) {
        DAILY -> "Daily"
        WEEKLY -> "Weekly"
        MONTHLY -> "Monthly"
        else -> "Never"
    }
}

object DebtDirection {
    const val I_OWE = "I_OWE"
    const val OWED_TO_ME = "OWED_TO_ME"
}

object RecurrenceFrequency {
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val YEARLY = "YEARLY"
    const val CUSTOM_DAYS = "CUSTOM_DAYS"

    val all = listOf(DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM_DAYS)
}

@Entity(
    tableName = "accounts",
    indices = [Index("name"), Index("importBatchId")]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = AccountType.BANK,
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val currency: String = "PKR",
    val notes: String = "",
    val isArchived: Boolean = false,
    val sourceClosingBalance: Double? = null,
    val sourceTitle: String? = null,
    val importBatchId: Long? = null,
    val isDemoData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val providerCode: String = "",
    val logoUrl: String = "",
    val personPhone: String = ""
)

@Entity(
    tableName = "categories",
    indices = [Index("name"), Index("type"), Index("importBatchId")]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val type: String = CategoryType.EXPENSE,
    val iconKey: String = "category",
    val colorHex: String = "#7C3AED",
    val monthlyBudget: Double = 0.0,
    val isArchived: Boolean = false,
    val sourceTitle: String? = null,
    val importBatchId: Long? = null,
    val isDemoData: Boolean = false
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("dateMillis"),
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("type"),
        Index("importBatchId"),
        Index("transferGroupId")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Double,
    val signedSourceAmount: Double? = null,
    val dateMillis: Long,
    val timeText: String = "",
    val accountId: Long,
    val toAccountId: Long? = null,
    val transferGroupId: String? = null,
    val categoryId: Long? = null,
    val subcategoryName: String = "",
    val description: String = "",
    val notes: String = "",
    val tags: String = "",
    val event: String = "",
    val place: String = "",
    val attachmentUri: String = "",
    val travelCurrencyRate: Double? = null,
    val travelCurrencySymbol: String = "",
    val travelCurrencyAmount: Double? = null,
    val travelLocation: String = "",
    val travelDate: String = "",
    val recurringRuleId: Long? = null,
    val contactId: Long? = null,
    val debtId: Long? = null,
    val goalId: Long? = null,
    val isSplitChild: Boolean = false,
    val splitParentId: Long? = null,
    val sourceVoucherType: String = "",
    val importBatchId: Long? = null,
    val isDemoData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long? = null,
    val limitAmount: Double,
    val periodType: String = BudgetPeriodType.MONTHLY,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val notes: String = "",
    val isActive: Boolean = true,
    val isDemoData: Boolean = false
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val targetDateMillis: Long,
    val description: String = "",
    val colorHex: String = "#7C3AED",
    val iconKey: String = "savings",
    val isCompleted: Boolean = false,
    val isDemoData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goal_movements", indices = [Index("goalId")])
data class GoalMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amount: Double,
    val type: String, // CONTRIBUTION or WITHDRAWAL
    val dateMillis: Long,
    val note: String = "",
    val accountId: Long? = null,
    val transactionId: Long? = null,
    val isDemoData: Boolean = false
)

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
    val isDemoData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_records", indices = [Index("contactId")])
data class DebtRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: Long? = null,
    val personName: String,
    val direction: String, // I_OWE or OWED_TO_ME
    val principalAmount: Double,
    val repaidAmount: Double = 0.0,
    val dueDateMillis: Long? = null,
    val description: String = "",
    val isSettled: Boolean = false,
    val isDemoData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_repayments", indices = [Index("debtId")])
data class DebtRepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Double,
    val dateMillis: Long,
    val accountId: Long? = null,
    val note: String = "",
    val transactionId: Long? = null,
    val isDemoData: Boolean = false
)

@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val amount: Double,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val frequency: String = RecurrenceFrequency.MONTHLY,
    val intervalDays: Int = 30,
    val nextDueDateMillis: Long,
    val description: String = "",
    val isActive: Boolean = true,
    val lastGeneratedAt: Long? = null,
    val isDemoData: Boolean = false
)

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val importedAt: Long = System.currentTimeMillis(),
    val totalSourceRows: Int = 0,
    val importedCount: Int = 0,
    val skippedCount: Int = 0,
    val duplicateCandidates: Int = 0,
    val failedCount: Int = 0,
    val reconciliationNotes: String = "",
    val rawAuditJson: String = "",
    val isRolledBack: Boolean = false
)

@Entity(tableName = "raw_import_rows", indices = [Index("batchId"), Index("sheetName")])
data class RawImportRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: Long,
    val sheetName: String,
    val rowIndex: Int,
    val rawJson: String
)

@Entity(tableName = "account_reconciliations", indices = [Index("accountId")])
data class AccountReconciliationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val previousBalance: Double,
    val newBalance: Double,
    val difference: Double,
    val reason: String,
    val reconciledAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders", indices = [Index("dateMillis")])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val amount: Double? = null,
    val dateMillis: Long,
    val timeText: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val recurrence: String = ReminderRecurrence.NEVER,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val vchType: String = TransactionType.EXPENSE
)

@Entity(tableName = "events", indices = [Index("name")])
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val budgetAmount: Double = 0.0,
    val startDateMillis: Long = System.currentTimeMillis(),
    val endDateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val assetType: String = "Stocks", // Stocks, Gold, Mutual Fund, Crypto, Property, Fixed Deposit
    val investedAmount: Double = 0.0,
    val currentValue: Double = 0.0,
    val quantity: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

