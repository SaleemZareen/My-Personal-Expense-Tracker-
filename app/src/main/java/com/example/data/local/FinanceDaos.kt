package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, name ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET currentBalance = currentBalance + :delta WHERE id = :accountId")
    suspend fun adjustBalance(accountId: Long, delta: Double)

    @Query("UPDATE accounts SET currentBalance = :newBalance WHERE id = :accountId")
    suspend fun setBalance(accountId: Long, newBalance: Double)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE importBatchId = :batchId")
    suspend fun deleteByBatch(batchId: Long)

    @Query("DELETE FROM accounts WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type ASC, isArchived ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) AND type = :type LIMIT 1")
    suspend fun getByNameAndType(name: String, type: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE importBatchId = :batchId")
    suspend fun deleteByBatch(batchId: Long)

    @Query("DELETE FROM categories WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId ORDER BY dateMillis DESC, id DESC")
    suspend fun getByAccount(accountId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE importBatchId = :batchId")
    suspend fun getByBatch(batchId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE debtId = :debtId")
    suspend fun getByDebtId(debtId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE goalId = :goalId")
    suspend fun getByGoalId(goalId: Long): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun countByAccount(accountId: Long): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryRefs(categoryId: Long)

    @Query("UPDATE transactions SET contactId = NULL WHERE contactId = :contactId")
    suspend fun clearContactRefs(contactId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(tx: TransactionEntity)

    @Delete
    suspend fun delete(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM transactions WHERE importBatchId = :batchId")
    suspend fun deleteByBatch(batchId: Long)

    @Query("DELETE FROM transactions WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY isActive DESC, startDateMillis DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAll(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("UPDATE budgets SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryRefs(categoryId: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isCompleted ASC, targetDateMillis ASC")
    fun observeAllGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): SavingsGoalEntity?

    @Query("SELECT * FROM goal_movements ORDER BY dateMillis DESC, id DESC")
    fun observeAllMovements(): Flow<List<GoalMovementEntity>>

    @Query("SELECT * FROM goal_movements")
    suspend fun getAllMovements(): List<GoalMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: GoalMovementEntity): Long

    @Query("DELETE FROM goal_movements WHERE goalId = :goalId")
    suspend fun deleteMovementsForGoal(goalId: Long)

    @Query("DELETE FROM goal_movements WHERE isDemoData = 1")
    suspend fun deleteDemoMovements()

    @Query("DELETE FROM savings_goals WHERE isDemoData = 1")
    suspend fun deleteDemoGoals()

    @Query("DELETE FROM goal_movements")
    suspend fun deleteAllMovements()

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllGoals()
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY name ASC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts")
    suspend fun getAll(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: ContactEntity): Long

    @Update
    suspend fun update(contact: ContactEntity)

    @Delete
    suspend fun delete(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("DELETE FROM contacts")
    suspend fun deleteAll()
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debt_records ORDER BY isSettled ASC, dueDateMillis ASC, id DESC")
    fun observeAllDebts(): Flow<List<DebtRecordEntity>>

    @Query("SELECT * FROM debt_records")
    suspend fun getAllDebts(): List<DebtRecordEntity>

    @Query("SELECT * FROM debt_records WHERE id = :id LIMIT 1")
    suspend fun getDebtById(id: Long): DebtRecordEntity?

    @Query("SELECT * FROM debt_repayments ORDER BY dateMillis DESC, id DESC")
    fun observeAllRepayments(): Flow<List<DebtRepaymentEntity>>

    @Query("SELECT * FROM debt_repayments")
    suspend fun getAllRepayments(): List<DebtRepaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtRecordEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtRecordEntity)

    @Delete
    suspend fun deleteDebt(debt: DebtRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepayment(repayment: DebtRepaymentEntity): Long

    @Query("DELETE FROM debt_repayments WHERE debtId = :debtId")
    suspend fun deleteRepaymentsForDebt(debtId: Long)

    @Query("DELETE FROM debt_repayments WHERE isDemoData = 1")
    suspend fun deleteDemoRepayments()

    @Query("DELETE FROM debt_records WHERE isDemoData = 1")
    suspend fun deleteDemoDebts()

    @Query("DELETE FROM debt_repayments")
    suspend fun deleteAllRepayments()

    @Query("UPDATE debt_records SET contactId = NULL WHERE contactId = :contactId")
    suspend fun clearContactRefs(contactId: Long)

    @Query("DELETE FROM debt_records")
    suspend fun deleteAllDebts()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_rules ORDER BY isActive DESC, nextDueDateMillis ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAll(): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: RecurringRuleEntity): Long

    @Update
    suspend fun update(rule: RecurringRuleEntity)

    @Delete
    suspend fun delete(rule: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules WHERE isDemoData = 1")
    suspend fun deleteDemoData()

    @Query("SELECT * FROM recurring_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecurringRuleEntity?

    @Query("UPDATE recurring_rules SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryRefs(categoryId: Long)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()
}

@Dao
interface ImportDao {
    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC")
    fun observeBatches(): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches")
    suspend fun getAllBatches(): List<ImportBatchEntity>

    @Query("SELECT * FROM import_batches WHERE id = :batchId LIMIT 1")
    suspend fun getBatchById(batchId: Long): ImportBatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: ImportBatchEntity): Long

    @Update
    suspend fun updateBatch(batch: ImportBatchEntity)

    @Query("UPDATE import_batches SET isRolledBack = 1 WHERE id = :batchId")
    suspend fun markRolledBack(batchId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawRows(rows: List<RawImportRowEntity>)

    @Query("SELECT * FROM raw_import_rows WHERE batchId = :batchId ORDER BY sheetName, rowIndex")
    suspend fun getRawRows(batchId: Long): List<RawImportRowEntity>

    @Query("DELETE FROM raw_import_rows WHERE batchId = :batchId")
    suspend fun deleteRawRows(batchId: Long)

    @Query("DELETE FROM raw_import_rows")
    suspend fun deleteAllRawRows()

    @Query("DELETE FROM import_batches")
    suspend fun deleteAllBatches()
}

@Dao
interface ReconciliationDao {
    @Query("SELECT * FROM account_reconciliations ORDER BY reconciledAt DESC")
    fun observeAll(): Flow<List<AccountReconciliationEntity>>

    @Query("SELECT * FROM account_reconciliations")
    suspend fun getAll(): List<AccountReconciliationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: AccountReconciliationEntity): Long

    @Query("DELETE FROM account_reconciliations")
    suspend fun deleteAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dateMillis ASC, id DESC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY isArchived ASC, startDateMillis DESC, id DESC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events")
    suspend fun getAll(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: EventEntity): Long

    @Update
    suspend fun update(event: EventEntity)

    @Delete
    suspend fun delete(event: EventEntity)

    @Query("DELETE FROM events")
    suspend fun deleteAll()
}

@Dao
interface InvestmentDao {
    @Query("SELECT * FROM investments ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<InvestmentEntity>>

    @Query("SELECT * FROM investments")
    suspend fun getAll(): List<InvestmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(investment: InvestmentEntity): Long

    @Update
    suspend fun update(investment: InvestmentEntity)

    @Delete
    suspend fun delete(investment: InvestmentEntity)

    @Query("DELETE FROM investments")
    suspend fun deleteAll()
}

