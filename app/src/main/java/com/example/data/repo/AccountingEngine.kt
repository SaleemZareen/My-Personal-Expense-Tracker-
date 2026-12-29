package com.example.data.repo

import com.example.data.local.*
import com.example.util.Formatters
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Pure accounting calculations matching Hysab Kytab's QueryUtils, BudgetUtils,
 * and DashboardQueryUtils rules. Kept pure (no Android/Room runtime state) so
 * every rule is deterministically unit-testable.
 */
object AccountingEngine {

    fun roundMoney(value: Double, scale: Int = 2): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(scale.coerceIn(0, 3), RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Signed balance delta of a single transaction on a specific account
     * (or aggregate delta across all accounts when [accountId] is null).
     *
     * Transfers affect BOTH legs individually when scoped to one account,
     * and sum to 0.0 across the full portfolio when [accountId] is null.
     */
    fun signedBalanceEffect(tx: TransactionEntity, accountId: Long? = null): Double {
        val amt = roundMoney(abs(tx.amount))
        return when (tx.type) {
            TransactionType.INCOME, TransactionType.REFUND -> {
                if (accountId == null || tx.accountId == accountId) amt else 0.0
            }
            TransactionType.EXPENSE -> {
                if (accountId == null || tx.accountId == accountId) -amt else 0.0
            }
            TransactionType.TRANSFER -> {
                if (accountId == null) {
                    // Transfers cancel across the full portfolio (never change total assets)
                    0.0
                } else {
                    var delta = 0.0
                    if (tx.accountId == accountId) delta -= amt
                    if (tx.toAccountId == accountId) delta += amt
                    delta
                }
            }
            TransactionType.ADJUSTMENT -> {
                if (accountId == null || tx.accountId == accountId) {
                    roundMoney(tx.signedSourceAmount ?: tx.amount)
                } else 0.0
            }
            else -> 0.0
        }
    }

    /**
     * Matches Hysab Kytab QueryUtils.g:
     * Opening balance for a period = sum(account.openingBalance) + sum(all effects strictly before periodStartMillis).
     */
    fun periodOpeningBalance(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        periodStartMillis: Long,
        accountId: Long? = null
    ): Double {
        val scopedAccounts = accounts.filter {
            if (accountId != null) it.id == accountId else !it.isArchived
        }
        val base = scopedAccounts.fold(BigDecimal.ZERO) { acc, a ->
            acc.add(BigDecimal.valueOf(roundMoney(a.openingBalance)))
        }
        val validIds = scopedAccounts.map { it.id }.toSet()
        val delta = transactions
            .filter { it.dateMillis < periodStartMillis }
            .fold(BigDecimal.ZERO) { acc, tx ->
                if (accountId != null) {
                    acc.add(BigDecimal.valueOf(signedBalanceEffect(tx, accountId)))
                } else {
                    var d = BigDecimal.ZERO
                    if (tx.accountId in validIds) {
                        val eff = when (tx.type) {
                            TransactionType.INCOME, TransactionType.REFUND -> roundMoney(abs(tx.amount))
                            TransactionType.EXPENSE, TransactionType.TRANSFER -> -roundMoney(abs(tx.amount))
                            TransactionType.ADJUSTMENT -> roundMoney(tx.signedSourceAmount ?: tx.amount)
                            else -> 0.0
                        }
                        d = d.add(BigDecimal.valueOf(eff))
                    }
                    if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null && tx.toAccountId in validIds) {
                        d = d.add(BigDecimal.valueOf(roundMoney(abs(tx.amount))))
                    }
                    acc.add(d)
                }
            }
        return base.add(delta).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Matches Hysab Kytab QueryUtils.i:
     * Closing balance for a period = sum(account.openingBalance) + sum(all effects <= periodEndMillis).
     */
    fun periodClosingBalance(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        periodEndMillis: Long,
        accountId: Long? = null
    ): Double {
        val scopedAccounts = accounts.filter {
            if (accountId != null) it.id == accountId else !it.isArchived
        }
        val base = scopedAccounts.fold(BigDecimal.ZERO) { acc, a ->
            acc.add(BigDecimal.valueOf(roundMoney(a.openingBalance)))
        }
        val validIds = scopedAccounts.map { it.id }.toSet()
        val delta = transactions
            .filter { it.dateMillis <= periodEndMillis }
            .fold(BigDecimal.ZERO) { acc, tx ->
                if (accountId != null) {
                    acc.add(BigDecimal.valueOf(signedBalanceEffect(tx, accountId)))
                } else {
                    var d = BigDecimal.ZERO
                    if (tx.accountId in validIds) {
                        val eff = when (tx.type) {
                            TransactionType.INCOME, TransactionType.REFUND -> roundMoney(abs(tx.amount))
                            TransactionType.EXPENSE, TransactionType.TRANSFER -> -roundMoney(abs(tx.amount))
                            TransactionType.ADJUSTMENT -> roundMoney(tx.signedSourceAmount ?: tx.amount)
                            else -> 0.0
                        }
                        d = d.add(BigDecimal.valueOf(eff))
                    }
                    if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null && tx.toAccountId in validIds) {
                        d = d.add(BigDecimal.valueOf(roundMoney(abs(tx.amount))))
                    }
                    acc.add(d)
                }
            }
        return base.add(delta).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Net expense per category (EXPENSE - REFUND) matching Hysab Kytab accounting:
     * - Transfers and Adjustments are excluded.
     * - Refunds reduce spending in their assigned category.
     * - Categories with net <= 0 are omitted from pie/ranking slices.
     */
    fun netExpenseByCategory(transactions: List<TransactionEntity>): Map<Long?, Double> {
        val totals = linkedMapOf<Long?, BigDecimal>()
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    val prev = totals[tx.categoryId] ?: BigDecimal.ZERO
                    totals[tx.categoryId] = prev.add(BigDecimal.valueOf(roundMoney(abs(tx.amount))))
                }
                TransactionType.REFUND -> {
                    val prev = totals[tx.categoryId] ?: BigDecimal.ZERO
                    totals[tx.categoryId] = prev.subtract(BigDecimal.valueOf(roundMoney(abs(tx.amount))))
                }
            }
        }
        return totals.mapValues { (_, v) -> v.setScale(2, RoundingMode.HALF_UP).toDouble() }
            .filterValues { it > 0.004 }
    }

    /**
     * Income per category (INCOME only; transfers, refunds, and adjustments excluded).
     */
    fun incomeByCategory(transactions: List<TransactionEntity>): Map<Long?, Double> {
        val totals = linkedMapOf<Long?, BigDecimal>()
        for (tx in transactions) {
            if (tx.type == TransactionType.INCOME) {
                val prev = totals[tx.categoryId] ?: BigDecimal.ZERO
                totals[tx.categoryId] = prev.add(BigDecimal.valueOf(roundMoney(abs(tx.amount))))
            }
        }
        return totals.mapValues { (_, v) -> v.setScale(2, RoundingMode.HALF_UP).toDouble() }
            .filterValues { it > 0.004 }
    }

    /**
     * Computes percentage share safely matching DashboardQueryUtils.
     */
    fun percentageShare(part: Double, total: Double): Double {
        if (!part.isFinite() || !total.isFinite() || total <= 0.0) return 0.0
        return roundMoney((part / total) * 100.0)
    }

    /**
     * Matches fragment_active_goal_details.xml:
     * Minimum monthly saving required to reach the goal by targetDateMillis.
     */
    fun goalMonthlyMinimum(goal: SavingsGoalEntity, nowMillis: Long = System.currentTimeMillis()): Double {
        val remaining = (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0)
        if (remaining <= 0.0 || goal.isCompleted) return 0.0
        val diffMillis = (goal.targetDateMillis - nowMillis).coerceAtLeast(0L)
        val daysLeft = diffMillis.toDouble() / 86_400_000.0
        val monthsLeft = ceil(daysLeft / 30.0).toInt().coerceAtLeast(1)
        return roundMoney(remaining / monthsLeft.toDouble())
    }

    /**
     * Computes the next due date for a recurring reminder (`dialog_interval_reminder.xml`).
     * Returns null when recurrence is NEVER.
     */
    fun nextReminderDueMillis(currentMillis: Long, recurrence: String): Long? {
        val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
        return when (recurrence.uppercase()) {
            ReminderRecurrence.DAILY -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.timeInMillis
            }
            ReminderRecurrence.WEEKLY -> {
                cal.add(Calendar.DAY_OF_YEAR, 7)
                cal.timeInMillis
            }
            ReminderRecurrence.MONTHLY -> {
                cal.add(Calendar.MONTH, 1)
                cal.timeInMillis
            }
            else -> null
        }
    }

    /**
     * Returns default start/end range for a given BudgetPeriodType.
     */
    fun budgetRangeForPeriod(periodType: String): Pair<Long, Long> = when (periodType) {
        BudgetPeriodType.QUARTERLY -> Formatters.startOfCurrentQuarter() to Formatters.endOfCurrentQuarter()
        BudgetPeriodType.HALF_YEARLY -> Formatters.startOfCurrentHalfYear() to Formatters.endOfCurrentHalfYear()
        BudgetPeriodType.YEARLY -> Formatters.startOfCurrentYear() to Formatters.endOfCurrentYear()
        else -> Formatters.startOfCurrentMonth() to Formatters.endOfCurrentMonth()
    }
}
