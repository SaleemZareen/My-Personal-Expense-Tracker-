package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.AutoBackupWorker
import com.example.data.backup.BackupEncryptionMode
import com.example.data.backup.BackupEnvelopeCodec
import com.example.data.backup.DriveBackupCoordinator
import com.example.data.backup.DriveBackupItem
import com.example.data.backup.GoogleAuthManager
import com.example.data.backup.LocalKeystoreSecretVault
import com.example.data.backup.SignedInGoogleProfile
import com.example.data.io.ExportBackupManager
import com.example.data.io.HysabKytabParser
import com.example.data.io.ImportCommitReport
import com.example.data.io.ImportPreviewResult
import com.example.data.io.RestoreSummary
import com.example.data.local.*
import com.example.data.repo.AccountingEngine
import com.example.data.repo.FinanceRepository
import com.example.data.repo.SplitLineInput
import com.example.ui.components.CategoryIcons
import com.example.ui.components.CategorySliceDatum
import com.example.ui.components.MonthlyBarDatum
import com.example.ui.components.NetWorthPoint
import com.example.util.Formatters
import com.example.util.PeriodFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.abs

enum class MainTab(val id: String, val label: String) {
    HOME("home", "Home"),
    TRANSACTIONS("transactions", "Ledger"),
    ACCOUNTS("accounts", "Accounts"),
    REPORTS("reports", "Reports"),
    MORE("more", "More")
}

enum class MoreRoute(val title: String) {
    HUB("More"),
    CATEGORIES("Categories"),
    BUDGETS("Budgets"),
    GOALS("Savings Goals"),
    DEBTS("Debts & Lending"),
    RECURRING("Recurring Rules"),
    CONTACTS("Contacts"),
    REMINDERS("Reminders"),
    EVENTS("Events"),
    INVESTMENTS("Investments"),
    TRAVEL_MODE("Travel Mode"),
    NOTIFICATIONS("Notifications"),
    MIGRATION("Migration Center"),
    BACKUP("Backup & Restore"),
    SETTINGS("Settings"),
    ABOUT("About & Help")
}

data class DashboardSummary(
    val totalAvailableBalance: Double = 0.0,
    val cashBalance: Double = 0.0,
    val bankBalance: Double = 0.0,
    val walletBalance: Double = 0.0,
    val savingsBalance: Double = 0.0,
    val periodIncome: Double = 0.0,
    val periodExpenses: Double = 0.0,
    val netSavings: Double = 0.0,
    val totalAssets: Double = 0.0,
    val totalLiabilities: Double = 0.0,
    val netWorth: Double = 0.0,
    val savingsGoalSaved: Double = 0.0,
    val savingsGoalTarget: Double = 0.0,
    val monthlyBars: List<MonthlyBarDatum> = emptyList(),
    val categorySlices: List<CategorySliceDatum> = emptyList(),
    val netWorthPoints: List<NetWorthPoint> = emptyList()
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val categoryName: String,
    val spent: Double,
    val remaining: Double,
    val progress: Float,
    val isOverspent: Boolean
)

enum class TransactionSortMode(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    AMOUNT_DESC("Highest Amount"),
    AMOUNT_ASC("Lowest Amount"),
    CATEGORY_AZ("Category A–Z")
}

data class TransactionFilterState(
    val query: String = "",
    val typeFilter: String? = null,
    val accountFilterId: Long? = null,
    val categoryFilterId: Long? = null,
    val sortByAmountDesc: Boolean = false,
    val sortMode: TransactionSortMode = TransactionSortMode.NEWEST
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = UserPreferences(application)
    private val db = AppDatabase.getInstance(application)
    val repo = FinanceRepository(db, preferences)

    val settings: StateFlow<UserSettings> = repo.settings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings()
    )
    val accounts: StateFlow<List<AccountEntity>> = repo.accounts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val categories: StateFlow<List<CategoryEntity>> = repo.categories.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val transactions: StateFlow<List<TransactionEntity>> = repo.transactions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val budgets: StateFlow<List<BudgetEntity>> = repo.budgets.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val goals: StateFlow<List<SavingsGoalEntity>> = repo.goals.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val goalMovements: StateFlow<List<GoalMovementEntity>> = repo.goalMovements.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val contacts: StateFlow<List<ContactEntity>> = repo.contacts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val debts: StateFlow<List<DebtRecordEntity>> = repo.debts.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val debtRepayments: StateFlow<List<DebtRepaymentEntity>> = repo.debtRepayments.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val recurringRules: StateFlow<List<RecurringRuleEntity>> = repo.recurringRules.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val importBatches: StateFlow<List<ImportBatchEntity>> = repo.importBatches.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val reconciliations: StateFlow<List<AccountReconciliationEntity>> = repo.reconciliations.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val reminders: StateFlow<List<ReminderEntity>> = repo.reminders.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val events: StateFlow<List<EventEntity>> = repo.events.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val investments: StateFlow<List<InvestmentEntity>> = repo.investments.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    // Navigation & UI state
    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _moreRoute = MutableStateFlow(MoreRoute.HUB)
    val moreRoute: StateFlow<MoreRoute> = _moreRoute.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(PeriodFilter.THIS_MONTH)
    val selectedPeriod: StateFlow<PeriodFilter> = _selectedPeriod.asStateFlow()

    private val _customStartMillis = MutableStateFlow<Long?>(null)
    private val _customEndMillis = MutableStateFlow<Long?>(null)
    val customStartMillis: StateFlow<Long?> = _customStartMillis.asStateFlow()
    val customEndMillis: StateFlow<Long?> = _customEndMillis.asStateFlow()

    private val _txFilter = MutableStateFlow(TransactionFilterState())
    val txFilter: StateFlow<TransactionFilterState> = _txFilter.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    // PIN Lock & startup state
    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    // Migration state
    private val _importPreview = MutableStateFlow<ImportPreviewResult?>(null)
    val importPreview: StateFlow<ImportPreviewResult?> = _importPreview.asStateFlow()

    private val _lastImportReport = MutableStateFlow<ImportCommitReport?>(null)
    val lastImportReport: StateFlow<ImportCommitReport?> = _lastImportReport.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Quick Add modal trigger (also supports "PEOPLE" and "ATM" shortcut presets)
    private val _quickAddType = MutableStateFlow<String?>(null)
    val quickAddType: StateFlow<String?> = _quickAddType.asStateFlow()

    private val _quickAddIsAtm = MutableStateFlow(false)
    val quickAddIsAtm: StateFlow<Boolean> = _quickAddIsAtm.asStateFlow()

    // Direct full-screen account ledger / statement overlay (reachable from Dashboard & All Accounts)
    private val _selectedAccountLedgerId = MutableStateFlow<Long?>(null)
    val selectedAccountLedgerId: StateFlow<Long?> = _selectedAccountLedgerId.asStateFlow()

    // Google Drive Backup state (NO OAuth tokens held in StateFlow or stored in Room)
    private val driveCoordinator by lazy { DriveBackupCoordinator.forContext(getApplication(), db) }
    private val _driveBackups = MutableStateFlow<List<DriveBackupItem>>(emptyList())
    val driveBackups: StateFlow<List<DriveBackupItem>> = _driveBackups.asStateFlow()
    private val _driveBusy = MutableStateFlow(false)
    val driveBusy: StateFlow<Boolean> = _driveBusy.asStateFlow()
    private val _driveStatus = MutableStateFlow("")
    val driveStatus: StateFlow<String> = _driveStatus.asStateFlow()
    val isGoogleAuthConfigured: Boolean get() = GoogleAuthManager.isConfigured()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val s = preferences.settings.first()
            if (s.pinHash.isNotBlank()) _isUnlocked.value = false
            _settingsLoaded.value = true
            // Defer SQLite open and starter seeding past the initial WindowManager SurfaceSyncGroup frame
            kotlinx.coroutines.delay(150L)
            if (!s.hasSeededDefaults) {
                repo.ensureStarterCategoriesSynced()
            }
            repo.ensureStarterAccountsIfEmpty()
        }
    }

    // ---- Reactive Dashboard Metrics (strictly real DB records, transfers excluded from I/E) ----
    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        accounts,
        categories,
        transactions,
        combine(goals, debts) { g, d -> g to d },
        combine(selectedPeriod, _customStartMillis, _customEndMillis) { p, s, e -> Triple(p, s, e) }
    ) { accs, cats, txs, goalsDebts, periodTriple ->
        val (goalList, debtList) = goalsDebts
        val (period, cStart, cEnd) = periodTriple
        val range = Formatters.periodDateRange(period, cStart, cEnd)
        val activeAccounts = accs.filter { !it.isArchived }

        val cashBal = activeAccounts.filter { it.type == AccountType.CASH }.sumOf { it.currentBalance }
        val bankBal = activeAccounts.filter { it.type == AccountType.BANK || it.type == AccountType.INTERNATIONAL_BANK }.sumOf { it.currentBalance }
        val walletBal = activeAccounts.filter { it.type == AccountType.MOBILE_WALLET }.sumOf { it.currentBalance }
        val savingsBal = activeAccounts.filter { it.type == AccountType.SAVINGS }.sumOf { it.currentBalance }
        val availableLiquid = cashBal + bankBal + walletBal + savingsBal

        val owedToMe = debtList.filter { !it.isSettled && it.direction == DebtDirection.OWED_TO_ME }
            .sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }
        val iOwe = debtList.filter { !it.isSettled && it.direction == DebtDirection.I_OWE }
            .sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }

        val accountAssets = activeAccounts.filter { it.currentBalance > 0 }.sumOf { it.currentBalance }
        val accountLiabilities = activeAccounts.filter { it.currentBalance < 0 }.sumOf { abs(it.currentBalance) }

        val totalAssets = accountAssets + owedToMe
        val totalLiabilities = accountLiabilities + iOwe
        val netWorth = totalAssets - totalLiabilities

        val periodTxs = txs.filter { it.dateMillis in range.startMillis..range.endMillis }
        // CRITICAL ACCOUNTING RULE: Transfers & Adjustments NEVER count as income or expenses!
        val income = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val refunds = periodTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
        val grossExpense = periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val netExpenses = (grossExpense - refunds).coerceAtLeast(0.0)
        val netSavings = income - netExpenses

        // Category slices for current period expenses (net of refunds per category)
        val catMap = cats.associateBy { it.id }
        val sliceColors = CategoryIcons.colorPalette.map { CategoryIcons.colorFromHex(it) }
        val groupedExp = AccountingEngine.netExpenseByCategory(periodTxs)
            .map { (catId, amt) ->
                val cat = catId?.let { catMap[it] }
                Triple(cat?.name ?: "Uncategorized", amt, cat?.colorHex)
            }
            .sortedByDescending { it.second }
            .mapIndexed { idx, (name, amt, hex) ->
                CategorySliceDatum(
                    categoryName = name,
                    amount = amt,
                    color = hex?.let { CategoryIcons.colorFromHex(it) } ?: sliceColors[idx % sliceColors.size]
                )
            }

        // Last 6 months bar series (transfers excluded; refunds net against expenses)
        val cal = Calendar.getInstance()
        val monthBars = (5 downTo 0).map { offset ->
            val mCal = cal.clone() as Calendar
            mCal.set(Calendar.DAY_OF_MONTH, 1)
            mCal.add(Calendar.MONTH, -offset)
            val mKey = Formatters.monthKey(mCal.timeInMillis)
            val monthTxs = txs.filter { Formatters.monthKey(it.dateMillis) == mKey }
            val mInc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val mRef = monthTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
            val mExp = (monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } - mRef).coerceAtLeast(0.0)
            MonthlyBarDatum(
                label = Formatters.formatShortMonth(mCal.timeInMillis),
                income = mInc,
                expense = mExp
            )
        }

        // Net worth progression curve over 6 months (working backwards from current net worth)
        var runningNw = netWorth
        val nwRev = mutableListOf<NetWorthPoint>()
        for (i in monthBars.indices.reversed()) {
            val bar = monthBars[i]
            nwRev.add(NetWorthPoint(bar.label, runningNw))
            runningNw -= (bar.income - bar.expense)
        }

        DashboardSummary(
            totalAvailableBalance = availableLiquid,
            cashBalance = cashBal,
            bankBalance = bankBal,
            walletBalance = walletBal,
            savingsBalance = savingsBal,
            periodIncome = income,
            periodExpenses = netExpenses,
            netSavings = netSavings,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            savingsGoalSaved = goalList.sumOf { it.currentAmount },
            savingsGoalTarget = goalList.sumOf { it.targetAmount },
            monthlyBars = monthBars,
            categorySlices = groupedExp,
            netWorthPoints = nwRev.reversed()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        transactions,
        accounts,
        categories,
        _txFilter,
        combine(selectedPeriod, _customStartMillis, _customEndMillis) { p, s, e -> Triple(p, s, e) }
    ) { txs, accs, cats, filter, periodTriple ->
        val (period, cStart, cEnd) = periodTriple
        val range = if (filter.query.isNotBlank()) Formatters.periodDateRange(PeriodFilter.ALL_TIME)
        else Formatters.periodDateRange(period, cStart, cEnd)

        val accMap = accs.associateBy { it.id }
        val catMap = cats.associateBy { it.id }
        val q = filter.query.trim().lowercase()

        txs.filter { tx ->
            if (tx.dateMillis !in range.startMillis..range.endMillis) return@filter false
            if (filter.typeFilter != null && tx.type != filter.typeFilter) return@filter false
            if (filter.accountFilterId != null && tx.accountId != filter.accountFilterId && tx.toAccountId != filter.accountFilterId) return@filter false
            if (filter.categoryFilterId != null && tx.categoryId != filter.categoryFilterId) return@filter false
            if (q.isNotEmpty()) {
                val accName = accMap[tx.accountId]?.name.orEmpty()
                val catName = tx.categoryId?.let { catMap[it]?.name }.orEmpty()
                val dateStr = Formatters.formatDate(tx.dateMillis)
                val match = tx.description.lowercase().contains(q) ||
                    tx.notes.lowercase().contains(q) ||
                    tx.tags.lowercase().contains(q) ||
                    tx.event.lowercase().contains(q) ||
                    tx.place.lowercase().contains(q) ||
                    tx.amount.toString().contains(q) ||
                    accName.lowercase().contains(q) ||
                    catName.lowercase().contains(q) ||
                    dateStr.lowercase().contains(q)
                if (!match) return@filter false
            }
            true
        }.let { list ->
            val effectiveMode = if (filter.sortByAmountDesc && filter.sortMode == TransactionSortMode.NEWEST) {
                TransactionSortMode.AMOUNT_DESC
            } else {
                filter.sortMode
            }
            when (effectiveMode) {
                TransactionSortMode.NEWEST ->
                    list.sortedWith(compareByDescending<TransactionEntity> { it.dateMillis }.thenByDescending { it.id })
                TransactionSortMode.OLDEST ->
                    list.sortedWith(compareBy<TransactionEntity> { it.dateMillis }.thenBy { it.id })
                TransactionSortMode.AMOUNT_DESC ->
                    list.sortedWith(compareByDescending<TransactionEntity> { it.amount }.thenByDescending { it.dateMillis })
                TransactionSortMode.AMOUNT_ASC ->
                    list.sortedWith(compareBy<TransactionEntity> { it.amount }.thenByDescending { it.dateMillis })
                TransactionSortMode.CATEGORY_AZ ->
                    list.sortedWith(
                        compareBy<TransactionEntity> { it.categoryId?.let { id -> catMap[id]?.name?.lowercase() } ?: "zzz" }
                            .thenByDescending { it.dateMillis }
                    )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetStatuses: StateFlow<List<BudgetStatus>> = combine(budgets, transactions, categories) { bList, txs, cats ->
        val catMap = cats.associateBy { it.id }
        bList.map { b ->
            val inPeriod = txs.filter { tx ->
                tx.dateMillis in b.startDateMillis..b.endDateMillis &&
                    (b.categoryId == null || tx.categoryId == b.categoryId)
            }
            val gross = inPeriod.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val refunds = inPeriod.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
            val spent = (gross - refunds).coerceAtLeast(0.0)
            val rem = b.limitAmount - spent
            val prog = if (b.limitAmount > 0) (spent / b.limitAmount).toFloat() else 0f
            BudgetStatus(
                budget = b,
                categoryName = b.categoryId?.let { catMap[it]?.name } ?: "All Expenses",
                spent = spent,
                remaining = rem,
                progress = prog,
                isOverspent = spent > b.limitAmount
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var moreReturnTab: MainTab? = null
    private var moreReturnToHub: Boolean = false

    // ---- Navigation ----
    fun selectTab(tab: MainTab) {
        moreReturnTab = null
        moreReturnToHub = false
        _selectedTab.value = tab
        if (tab == MainTab.MORE) _moreRoute.value = MoreRoute.HUB
    }

    fun navigateMore(route: MoreRoute, fromHub: Boolean = false) {
        if (route == MoreRoute.HUB) {
            moreReturnTab = null
            moreReturnToHub = false
        } else if (fromHub) {
            moreReturnToHub = true
            moreReturnTab = null
        } else if (_selectedTab.value != MainTab.MORE) {
            moreReturnTab = _selectedTab.value
            moreReturnToHub = false
        }
        _selectedTab.value = MainTab.MORE
        _moreRoute.value = route
    }

    fun navigateBackFromMore() {
        val returnTab = moreReturnTab
        if (returnTab != null && !moreReturnToHub) {
            moreReturnTab = null
            _moreRoute.value = MoreRoute.HUB
            _selectedTab.value = returnTab
        } else {
            moreReturnToHub = false
            _moreRoute.value = MoreRoute.HUB
        }
    }

    fun setPeriod(period: PeriodFilter, customStart: Long? = null, customEnd: Long? = null) {
        _selectedPeriod.value = period
        if (period == PeriodFilter.CUSTOM) {
            _customStartMillis.value = customStart
            _customEndMillis.value = customEnd
        }
    }

    fun updateFilter(transform: (TransactionFilterState) -> TransactionFilterState) {
        _txFilter.value = transform(_txFilter.value)
    }

    fun openQuickAdd(type: String, isAtmPreset: Boolean = false) {
        _quickAddIsAtm.value = isAtmPreset
        _quickAddType.value = type
    }

    fun dismissQuickAdd() {
        _quickAddType.value = null
        _quickAddIsAtm.value = false
    }

    fun openAccountLedger(accountId: Long) {
        _selectedAccountLedgerId.value = accountId
    }

    fun dismissAccountLedger() {
        _selectedAccountLedgerId.value = null
    }

    fun selectMonth(year: Int, monthZeroBased: Int) {
        val range = Formatters.monthDateRange(year, monthZeroBased)
        _customStartMillis.value = range.startMillis
        _customEndMillis.value = range.endMillis
        _selectedPeriod.value = PeriodFilter.CUSTOM
    }

    fun notify(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    // ---- CRUD Actions ----
    fun saveTransaction(tx: TransactionEntity, splits: List<SplitLineInput> = emptyList()) {
        viewModelScope.launch {
            try {
                if (tx.id == 0L) {
                    if (splits.isNotEmpty()) {
                        repo.addSplitTransaction(tx, splits)
                        notify("Split transaction saved")
                    } else {
                        repo.addTransaction(tx)
                        notify("${TransactionType.label(tx.type)} saved")
                    }
                } else {
                    repo.updateTransaction(tx)
                    notify("Transaction updated")
                }
            } catch (e: Exception) {
                notify("Could not save: ${e.message}")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.deleteTransaction(tx)
            notify("Transaction deleted & balance updated")
        }
    }

    fun deleteTransactionsBulk(ids: List<Long>) {
        viewModelScope.launch {
            repo.deleteTransactionsBulk(ids)
            notify("Deleted ${ids.size} transactions")
        }
    }

    fun duplicateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.duplicateTransaction(tx)
            notify("Transaction duplicated")
        }
    }

    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch {
            repo.saveAccount(account)
            notify(if (account.id == 0L) "Account created" else "Account updated")
        }
    }

    fun savePeopleAccount(account: AccountEntity, isReceivable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveAccount(account)
            val contactId = db.contactDao().insert(
                ContactEntity(
                    name = account.name,
                    phone = account.personPhone,
                    notes = account.notes
                )
            )
            val amount = kotlin.math.abs(account.openingBalance)
            if (amount > 0.0) {
                db.debtDao().insertDebt(
                    DebtRecordEntity(
                        contactId = contactId,
                        personName = account.name,
                        direction = if (isReceivable) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE,
                        principalAmount = amount,
                        repaidAmount = 0.0,
                        description = account.notes.ifBlank { "Created from People Account" }
                    )
                )
            }
            notify(if (isReceivable) "People account created (Receivable)" else "People account created (Payable)")
        }
    }

    fun deleteOrArchiveAccount(account: AccountEntity) {
        viewModelScope.launch {
            val deleted = repo.deleteAccount(account)
            notify(if (deleted) "Account deleted" else "Account archived to preserve ledger history")
        }
    }

    fun archiveAccount(account: AccountEntity, archived: Boolean) {
        viewModelScope.launch {
            repo.archiveAccount(account, archived)
            notify(if (archived) "Account archived" else "Account restored")
        }
    }

    fun reconcileAccount(accountId: Long, targetBalance: Double, reason: String) {
        viewModelScope.launch {
            repo.reconcileAccount(accountId, targetBalance, reason)
            notify("Balance reconciled with audit trail")
        }
    }

    fun saveCategory(cat: CategoryEntity) {
        viewModelScope.launch {
            repo.saveCategory(cat)
            notify("Category saved")
        }
    }

    fun toggleArchiveCategory(cat: CategoryEntity) {
        viewModelScope.launch {
            repo.setCategoryArchived(cat, !cat.isArchived)
            notify(if (!cat.isArchived) "Category archived" else "Category restored")
        }
    }

    fun deleteCategory(cat: CategoryEntity) {
        viewModelScope.launch {
            repo.deleteCategory(cat)
            notify("Category deleted")
        }
    }

    fun saveBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repo.saveBudget(budget)
            notify("Budget saved")
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repo.deleteBudget(budget)
            notify("Budget removed")
        }
    }

    fun saveGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repo.saveGoal(goal)
            notify("Savings goal saved")
        }
    }

    fun deleteGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repo.deleteGoal(goal)
            notify("Goal removed")
        }
    }

    fun recordGoalMovement(goalId: Long, amount: Double, isContribution: Boolean, accountId: Long?, note: String) {
        viewModelScope.launch {
            repo.recordGoalMovement(goalId, amount, isContribution, accountId, note)
            notify(if (isContribution) "Contribution added" else "Withdrawal recorded")
        }
    }

    fun saveContact(contact: ContactEntity) {
        viewModelScope.launch {
            repo.saveContact(contact)
            notify("Contact saved")
        }
    }

    fun deleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repo.deleteContact(contact)
            notify("Contact deleted")
        }
    }

    fun saveDebt(debt: DebtRecordEntity, accountId: Long? = null) {
        viewModelScope.launch {
            try {
                repo.saveDebt(debt, accountId)
                notify("Debt/lending record saved")
            } catch (e: Exception) {
                notify("Could not save debt: ${e.message}")
            }
        }
    }

    fun deleteDebt(debt: DebtRecordEntity) {
        viewModelScope.launch {
            repo.deleteDebt(debt)
            notify("Record removed & linked cash reversed")
        }
    }

    fun recordDebtRepayment(debtId: Long, amount: Double, accountId: Long?, note: String) {
        viewModelScope.launch {
            repo.recordDebtRepayment(debtId, amount, accountId, note)
            notify("Repayment recorded cleanly")
        }
    }

    fun saveRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            repo.saveRecurringRule(rule)
            notify("Recurring schedule saved")
        }
    }

    fun toggleRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            repo.toggleRecurringRule(rule, !rule.isActive)
            notify(if (!rule.isActive) "Schedule resumed" else "Schedule paused")
        }
    }

    fun executeRecurringNow(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            val postedId = repo.executeRecurringRule(rule)
            if (postedId != null) notify("Posted ${rule.title}")
            else notify("Already posted or inactive")
        }
    }

    fun deleteRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            repo.deleteRecurringRule(rule)
            notify("Schedule deleted")
        }
    }

    // ---- Reminders, Events & Investments ----
    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repo.saveReminder(reminder)
            notify("Reminder saved")
        }
    }

    fun toggleReminderDone(reminder: ReminderEntity) {
        viewModelScope.launch { repo.toggleReminderDone(reminder) }
    }

    fun completeReminderAndAdvance(reminder: ReminderEntity) {
        viewModelScope.launch {
            val nextId = repo.completeReminderAndAdvance(reminder)
            if (nextId != null) {
                notify("Marked done & scheduled next ${ReminderRecurrence.label(reminder.recurrence).lowercase()} reminder")
            } else {
                notify("Reminder marked done")
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repo.deleteReminder(reminder)
            notify("Reminder deleted")
        }
    }

    fun saveEvent(event: EventEntity) {
        viewModelScope.launch {
            repo.saveEvent(event)
            notify("Event saved")
        }
    }

    fun deleteEvent(event: EventEntity) {
        viewModelScope.launch {
            repo.deleteEvent(event)
            notify("Event removed")
        }
    }

    fun saveInvestment(investment: InvestmentEntity) {
        viewModelScope.launch {
            repo.saveInvestment(investment)
            notify("Investment saved")
        }
    }

    fun deleteInvestment(investment: InvestmentEntity) {
        viewModelScope.launch {
            repo.deleteInvestment(investment)
            notify("Investment removed")
        }
    }

    fun recordPeopleAction(
        action: String, // PAY, RECEIVE, LEND, BORROW
        amount: Double,
        accountId: Long,
        personName: String,
        contactId: Long?,
        description: String,
        dateMillis: Long
    ) {
        viewModelScope.launch {
            try {
                val resolvedContactId = contactId ?: contacts.value.firstOrNull {
                    it.name.equals(personName.trim(), ignoreCase = true)
                }?.id ?: repo.saveContact(ContactEntity(name = personName.trim()))

                when (action) {
                    "LEND" -> {
                        repo.saveDebt(
                            DebtRecordEntity(
                                contactId = resolvedContactId,
                                personName = personName.trim(),
                                direction = DebtDirection.OWED_TO_ME,
                                principalAmount = amount,
                                description = description.ifBlank { "Lent to ${personName.trim()}" },
                                createdAt = dateMillis
                            ),
                            accountId = accountId
                        )
                        notify("Lent to ${personName.trim()}")
                    }
                    "BORROW" -> {
                        repo.saveDebt(
                            DebtRecordEntity(
                                contactId = resolvedContactId,
                                personName = personName.trim(),
                                direction = DebtDirection.I_OWE,
                                principalAmount = amount,
                                description = description.ifBlank { "Borrowed from ${personName.trim()}" },
                                createdAt = dateMillis
                            ),
                            accountId = accountId
                        )
                        notify("Borrowed from ${personName.trim()}")
                    }
                    "PAY" -> {
                        val openDebt = debts.value.firstOrNull {
                            !it.isSettled && it.direction == DebtDirection.I_OWE &&
                                it.personName.equals(personName.trim(), ignoreCase = true)
                        }
                        if (openDebt != null) {
                            repo.recordDebtRepayment(openDebt.id, amount, accountId, description)
                            notify("Repayment paid to ${personName.trim()}")
                        } else {
                            repo.saveDebt(
                                DebtRecordEntity(
                                    contactId = resolvedContactId,
                                    personName = personName.trim(),
                                    direction = DebtDirection.OWED_TO_ME,
                                    principalAmount = amount,
                                    description = description.ifBlank { "Paid to ${personName.trim()}" },
                                    createdAt = dateMillis
                                ),
                                accountId = accountId
                            )
                            notify("Payment recorded for ${personName.trim()}")
                        }
                    }
                    "RECEIVE" -> {
                        val openDebt = debts.value.firstOrNull {
                            !it.isSettled && it.direction == DebtDirection.OWED_TO_ME &&
                                it.personName.equals(personName.trim(), ignoreCase = true)
                        }
                        if (openDebt != null) {
                            repo.recordDebtRepayment(openDebt.id, amount, accountId, description)
                            notify("Received from ${personName.trim()}")
                        } else {
                            repo.saveDebt(
                                DebtRecordEntity(
                                    contactId = resolvedContactId,
                                    personName = personName.trim(),
                                    direction = DebtDirection.I_OWE,
                                    principalAmount = amount,
                                    description = description.ifBlank { "Received from ${personName.trim()}" },
                                    createdAt = dateMillis
                                ),
                                accountId = accountId
                            )
                            notify("Receipt recorded from ${personName.trim()}")
                        }
                    }
                }
            } catch (e: Exception) {
                notify("Could not record: ${e.message}")
            }
        }
    }

    // ---- Hysab Kytab Migration ----
    fun parseImportFile(uri: Uri, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _lastImportReport.value = null
            val result = withContext(Dispatchers.IO) {
                HysabKytabParser.parseFromUri(getApplication(), uri, fileName)
            }
            _importPreview.value = result
            _isBusy.value = false
        }
    }

    fun clearImportPreview() {
        _importPreview.value = null
    }

    fun confirmImport(skipDuplicates: Boolean) {
        val preview = _importPreview.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val report = withContext(Dispatchers.IO) {
                HysabKytabParser.commitImport(
                    db = db,
                    preview = preview,
                    skipDuplicates = skipDuplicates,
                    defaultCurrency = settings.value.currencyCode
                )
            }
            _lastImportReport.value = report
            _importPreview.value = null
            _isBusy.value = false
            notify("Imported ${report.importedActivities} activities, ${report.importedAccounts} accounts")
        }
    }

    fun rollbackBatch(batchId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = withContext(Dispatchers.IO) { repo.rollbackImportBatch(batchId) }
            _isBusy.value = false
            notify(if (ok) "Import batch rolled back cleanly" else "Batch already rolled back")
        }
    }

    // ---- Backup & Export ----
    fun exportJsonBackup(uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = ExportBackupManager.buildJsonBackup(db, passphrase)
                    ExportBackupManager.writeToUri(getApplication(), uri) { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                } catch (_: Exception) {
                    false
                }
            }
            if (ok) {
                preferences.setLastBackupAt(Formatters.formatDate(System.currentTimeMillis(), "dd MMM yyyy, hh:mm a"))
                notify(if (passphrase.isNullOrBlank()) "JSON backup exported" else "Encrypted backup exported")
            } else notify("Backup export failed")
            _isBusy.value = false
        }
    }

    fun restoreJsonBackup(uri: Uri, passphrase: String?, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val msg = withContext(Dispatchers.IO) {
                try {
                    val raw = ExportBackupManager.readTextFromUri(getApplication(), uri)
                        ?: return@withContext "Could not read backup file."
                    val summary: RestoreSummary = ExportBackupManager.restoreFromJson(db, raw, passphrase)
                    val integrity = if (summary.checksumValid) "Integrity verified." else "Warning: checksum mismatch."
                    "Restored ${summary.transactions} transactions, ${summary.accounts} accounts, ${summary.categories} categories. $integrity"
                } catch (e: Exception) {
                    "Restore failed: ${e.message}"
                }
            }
            _isBusy.value = false
            notify(msg)
            onComplete(msg)
        }
    }

    fun exportCsv(uri: Uri, list: List<TransactionEntity> = transactions.value) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ExportBackupManager.writeToUri(getApplication(), uri) { out ->
                    ExportBackupManager.writeCsvExport(
                        out,
                        list,
                        accounts.value.associateBy { it.id },
                        categories.value.associateBy { it.id }
                    )
                }
            }
            notify(if (ok) "CSV exported (${list.size} rows)" else "CSV export failed")
        }
    }

    fun exportXlsx(uri: Uri, list: List<TransactionEntity> = transactions.value) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ExportBackupManager.writeToUri(getApplication(), uri) { out ->
                    ExportBackupManager.writeXlsxExport(
                        out,
                        list,
                        accounts.value,
                        categories.value
                    )
                }
            }
            notify(if (ok) "Excel XLSX workbook exported" else "XLSX export failed")
        }
    }

    fun exportPdfReport(
        uri: Uri,
        title: String,
        subtitle: String,
        summaryLines: List<Pair<String, String>>,
        rows: List<Triple<String, String, String>>
    ) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ExportBackupManager.writeToUri(getApplication(), uri) { out ->
                    ExportBackupManager.writePdfReport(out, title, subtitle, summaryLines, rows)
                }
            }
            notify(if (ok) "PDF report exported" else "PDF export failed")
        }
    }

    // ---- Settings & Security ----
    fun setCurrency(code: String, symbol: String) {
        viewModelScope.launch { preferences.setCurrency(code, symbol); notify("Currency set to $code ($symbol)") }
    }
    fun setDateFormat(pattern: String) {
        viewModelScope.launch { preferences.setDateFormat(pattern) }
    }
    fun setNumberFormat(fmt: String) {
        viewModelScope.launch { preferences.setNumberFormat(fmt) }
    }

    fun setAppTheme(themeId: String) {
        viewModelScope.launch { preferences.setAppTheme(themeId) }
    }
    fun setLanguage(lang: String) {
        viewModelScope.launch { preferences.setLanguage(lang) }
    }
    fun toggleHideBalances() {
        viewModelScope.launch { preferences.setHideBalances(!settings.value.hideBalances) }
    }
    fun toggleDemoMode(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                repo.enableDemoMode()
                notify("Demo Mode enabled (sample records labeled)")
            } else {
                repo.disableDemoMode()
                notify("Demo records removed cleanly")
            }
        }
    }
    fun setPin(pin: String) {
        viewModelScope.launch {
            preferences.setPin(pin)
            _isUnlocked.value = true
            notify(if (pin.isBlank()) "App PIN lock disabled" else "App PIN lock enabled")
        }
    }
    fun unlockWithPin(pin: String): Boolean {
        val ok = preferences.verifyPin(pin, settings.value.pinHash)
        if (ok) _isUnlocked.value = true
        return ok
    }
    fun setProfile(name: String, email: String) {
        viewModelScope.launch { preferences.setProfile(name, email); notify("Profile updated") }
    }
    fun setProfileDetails(name: String, email: String, phone: String, dob: String, gender: String, userType: String) {
        viewModelScope.launch {
            preferences.setProfileDetails(name, email, phone, dob, gender, userType)
            notify("Profile saved")
        }
    }
    fun setLocationTaggingEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setLocationTaggingEnabled(enabled) }
    }
    fun setAddress(city: String, area: String, street: String) {
        viewModelScope.launch {
            preferences.setAddress(city, area, street)
            notify("Saved address updated")
        }
    }
    fun setNotificationPreferences(notificationsEnabled: Boolean, budgetAlertsEnabled: Boolean, reminderAutoPostEnabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationPreferences(notificationsEnabled, budgetAlertsEnabled, reminderAutoPostEnabled)
        }
    }
    fun setDashboardSections(
        overview: Boolean,
        accounts: Boolean,
        expenseBreakdown: Boolean,
        incomeBreakdown: Boolean,
        budgets: Boolean,
        recentTransactions: Boolean
    ) {
        viewModelScope.launch {
            preferences.setDashboardSections(overview, accounts, expenseBreakdown, incomeBreakdown, budgets, recentTransactions)
        }
    }
    fun setFinancialYearStartMonth(month: Int) {
        viewModelScope.launch { preferences.setFinancialYearStartMonth(month); notify("Financial year updated") }
    }
    fun setCountryCode(code: String) {
        viewModelScope.launch { preferences.setCountryCode(code); notify("Country set to $code") }
    }
    fun setDecimalPlaces(places: Int) {
        viewModelScope.launch { preferences.setDecimalPlaces(places); notify("Decimal places set to $places") }
    }
    fun setTravelMode(
        enabled: Boolean,
        currencyCode: String,
        currencySymbol: String,
        exchangeRate: Double,
        location: String,
        startDateMillis: Long = 0L,
        endDateMillis: Long = 0L
    ) {
        viewModelScope.launch {
            preferences.setTravelMode(enabled, currencyCode, currencySymbol, exchangeRate, location, startDateMillis, endDateMillis)
            notify(if (enabled) "Travel Mode ON ($currencyCode)" else "Travel Mode OFF")
        }
    }
    fun setDrawerPinned(pinned: Boolean) {
        viewModelScope.launch { preferences.setDrawerPinned(pinned) }
    }
    fun toggleDrawerPinned() {
        viewModelScope.launch { preferences.setDrawerPinned(!settings.value.drawerPinned) }
    }
    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch { preferences.setOnboardingCompleted(completed) }
    }

    // ---- Google Account & Encrypted Drive Backup ----
    fun reportDriveMessage(msg: String) {
        _driveStatus.value = msg
        notify(msg)
    }

    fun onGoogleSignedIn(profile: SignedInGoogleProfile) {
        viewModelScope.launch {
            // Clear cached Drive listings so account switching never mixes backups
            _driveBackups.value = emptyList()
            preferences.setGoogleAccount(
                accountId = profile.accountId,
                displayName = profile.displayName,
                email = profile.email,
                photoUrl = profile.photoUrl
            )
            val s = settings.value
            if (s.autoBackupEnabled) {
                val next = AutoBackupWorker.schedule(getApplication(), true, s.autoBackupFrequency, s.autoBackupWifiOnly)
                preferences.setAutoBackupSettings(true, s.autoBackupFrequency, s.autoBackupWifiOnly, next)
            }
            _driveStatus.value = "Connected as ${profile.email}"
            notify("Signed in as ${profile.email}")
        }
    }

    fun signOutGoogleAccount() {
        viewModelScope.launch {
            // Signing out NEVER deletes local financial data.
            _driveBackups.value = emptyList()
            preferences.clearGoogleAccount()
            AutoBackupWorker.schedule(getApplication(), false, settings.value.autoBackupFrequency, settings.value.autoBackupWifiOnly)
            preferences.setAutoBackupSettings(false, settings.value.autoBackupFrequency, settings.value.autoBackupWifiOnly, 0L)
            _driveStatus.value = "Signed out safely. All local financial data remains on this device."
            notify("Signed out safely (local data untouched)")
        }
    }

    private val secretVault by lazy { LocalKeystoreSecretVault.forContext(getApplication()) }

    fun hasLocalBackupSecret(): Boolean =
        settings.value.backupPasswordVerifier.isNotBlank() && secretVault.hasSecret()

    suspend fun setBackupEncryptionPassword(password: String, confirm: String): Result<String> {
        if (password != confirm) return Result.failure(IllegalArgumentException("Passwords do not match."))
        val pwdChars = password.toCharArray()
        return try {
            val err = BackupEnvelopeCodec.validateRecoveryPassword(pwdChars)
            if (err != null) return Result.failure(IllegalArgumentException(err))
            val verifier = withContext(Dispatchers.Default) {
                BackupEnvelopeCodec.createPasswordVerifier(pwdChars)
            }
            withContext(Dispatchers.IO) {
                secretVault.saveSecret(pwdChars)
            }
            preferences.setBackupPasswordMetadata(
                verifier = verifier,
                mode = BackupEncryptionMode.PORTABLE_V2.id,
                updatedAtMillis = System.currentTimeMillis()
            )
            val msg = "Cross-device backup encryption password saved securely."
            _driveStatus.value = msg
            notify(msg)
            Result.success(msg)
        } finally {
            pwdChars.fill('\u0000')
        }
    }

    suspend fun changeBackupEncryptionPassword(
        currentPassword: String,
        newPassword: String,
        confirmNew: String,
        accessTokenForReencrypt: String? = null
    ): Result<String> {
        if (newPassword != confirmNew) return Result.failure(IllegalArgumentException("New passwords do not match."))
        val oldChars = currentPassword.toCharArray()
        val newChars = newPassword.toCharArray()
        return try {
            val err = BackupEnvelopeCodec.validateRecoveryPassword(newChars)
            if (err != null) return Result.failure(IllegalArgumentException(err))

            val storedVerifier = settings.value.backupPasswordVerifier
            if (storedVerifier.isNotBlank()) {
                val matches = withContext(Dispatchers.Default) {
                    BackupEnvelopeCodec.verifyPasswordAgainstVerifier(oldChars, storedVerifier)
                }
                if (!matches) {
                    return Result.failure(SecurityException("Current recovery password is incorrect."))
                }
            }

            _driveBusy.value = true
            var reencryptNote = ""
            val accountId = settings.value.googleAccountId
            if (!accessTokenForReencrypt.isNullOrBlank() && accountId.isNotBlank()) {
                _driveStatus.value = "Re-encrypting existing Drive backups with new password..."
                val outcome = withContext(Dispatchers.IO) {
                    driveCoordinator.reencryptPortableBackupsOnDrive(
                        accessToken = accessTokenForReencrypt,
                        ownerAccountId = accountId,
                        oldPassword = oldChars,
                        newPassword = newChars
                    )
                }
                reencryptNote = " ${outcome.message}"
            }

            val verifier = withContext(Dispatchers.Default) {
                BackupEnvelopeCodec.createPasswordVerifier(newChars)
            }
            withContext(Dispatchers.IO) {
                secretVault.saveSecret(newChars)
            }
            preferences.setBackupPasswordMetadata(
                verifier = verifier,
                mode = BackupEncryptionMode.PORTABLE_V2.id,
                updatedAtMillis = System.currentTimeMillis()
            )
            val msg = "Backup recovery password updated.$reencryptNote"
            _driveStatus.value = msg
            notify(msg)
            Result.success(msg)
        } finally {
            oldChars.fill('\u0000')
            newChars.fill('\u0000')
            _driveBusy.value = false
        }
    }

    fun backupNowToDrive(accessToken: String, recoveryPassword: String) {
        val currentSettings = settings.value
        if (currentSettings.googleAccountId.isBlank()) {
            reportDriveMessage("Sign in with Google first.")
            return
        }
        val pwdChars = recoveryPassword.toCharArray()
        val validationError = BackupEnvelopeCodec.validateRecoveryPassword(pwdChars)
        if (validationError != null) {
            pwdChars.fill('\u0000')
            reportDriveMessage(validationError)
            return
        }
        viewModelScope.launch {
            _driveBusy.value = true
            _driveStatus.value = "Encrypting (cross-device AES-256-GCM) & uploading backup..."
            try {
                // If user has a stored local verifier, confirm the entered password matches before uploading
                if (currentSettings.backupPasswordVerifier.isNotBlank()) {
                    val ok = withContext(Dispatchers.Default) {
                        BackupEnvelopeCodec.verifyPasswordAgainstVerifier(pwdChars, currentSettings.backupPasswordVerifier)
                    }
                    if (!ok) {
                        val msg = "Backup recovery password does not match your configured password."
                        _driveStatus.value = msg
                        notify(msg)
                        return@launch
                    }
                } else {
                    // First-time portable backup: save verifier + local Keystore-wrapped secret for auto-backup
                    val verifier = withContext(Dispatchers.Default) {
                        BackupEnvelopeCodec.createPasswordVerifier(pwdChars)
                    }
                    withContext(Dispatchers.IO) { secretVault.saveSecret(pwdChars) }
                    preferences.setBackupPasswordMetadata(
                        verifier = verifier,
                        mode = BackupEncryptionMode.PORTABLE_V2.id,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                }

                val outcome = withContext(Dispatchers.IO) {
                    driveCoordinator.performPortableBackupToDrive(
                        accessToken = accessToken,
                        ownerAccountId = currentSettings.googleAccountId,
                        ownerEmail = currentSettings.googleEmail,
                        recoveryPassword = pwdChars,
                        preferences = preferences,
                        settingsSnapshot = currentSettings
                    )
                }
                _driveStatus.value = outcome.message
                notify(outcome.message)
            } finally {
                pwdChars.fill('\u0000')
                _driveBusy.value = false
            }
        }
    }

    fun refreshDriveBackups(accessToken: String) {
        val accountId = settings.value.googleAccountId
        if (accountId.isBlank()) return
        viewModelScope.launch {
            _driveBusy.value = true
            val result = withContext(Dispatchers.IO) {
                driveCoordinator.listAvailableBackups(accessToken, accountId)
            }
            _driveBusy.value = false
            result.onSuccess { list ->
                _driveBackups.value = list
                _driveStatus.value = "Found ${list.size} backup(s) for this account."
            }.onFailure { err ->
                _driveStatus.value = err.message ?: "Unable to list Google Drive backups."
                notify(_driveStatus.value)
            }
        }
    }

    fun restoreFromDriveBackup(accessToken: String, fileId: String, recoveryPassword: String? = null) {
        val accountId = settings.value.googleAccountId
        if (accountId.isBlank()) return
        val pwdChars = recoveryPassword?.toCharArray()
        viewModelScope.launch {
            _driveBusy.value = true
            _driveStatus.value = "Downloading, verifying & decrypting backup..."
            try {
                val outcome = withContext(Dispatchers.IO) {
                    driveCoordinator.restoreFromDrive(
                        accessToken = accessToken,
                        fileId = fileId,
                        expectedOwnerAccountId = accountId,
                        recoveryPassword = pwdChars,
                        preferences = preferences
                    )
                }
                _driveStatus.value = outcome.message
                notify(outcome.message)
            } finally {
                pwdChars?.fill('\u0000')
                _driveBusy.value = false
            }
        }
    }

    fun updateAutoBackupSettings(enabled: Boolean, frequency: String, wifiOnly: Boolean) {
        viewModelScope.launch {
            val active = enabled && settings.value.googleAccountId.isNotBlank()
            val nextMillis = AutoBackupWorker.schedule(getApplication(), active, frequency, wifiOnly)
            preferences.setAutoBackupSettings(enabled, frequency, wifiOnly, nextMillis)
            val msg = when {
                !enabled -> "Automatic backup turned OFF"
                settings.value.googleAccountId.isBlank() -> "Auto-backup saved — sign in with Google to activate"
                else -> "Automatic backup set (${frequency.lowercase().replaceFirstChar { it.uppercase() }})"
            }
            _driveStatus.value = msg
            notify(msg)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repo.clearAllUserData()
            notify("All local data cleared safely")
        }
    }
}

