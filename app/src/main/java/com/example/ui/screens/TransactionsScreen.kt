package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.data.repo.AccountingEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MoreRoute
import com.example.ui.viewmodel.TransactionFilterState
import com.example.ui.viewmodel.TransactionSortMode
import com.example.util.Formatters
import com.example.util.PeriodFilter
import java.util.Calendar
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

@Composable
fun TransactionsScreen(
    vm: FinanceViewModel,
    onOpenTransactionDetail: (TransactionEntity) -> Unit,
    contentStartPadding: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val txs by vm.filteredTransactions.collectAsStateWithLifecycle()
    val allTransactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val filter by vm.txFilter.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val selectedPeriod by vm.selectedPeriod.collectAsStateWithLifecycle()
    val customStart by vm.customStartMillis.collectAsStateWithLifecycle()
    val customEnd by vm.customEndMillis.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var bulkMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val activeRange = remember(selectedPeriod, customStart, customEnd, filter.query) {
        if (filter.query.isNotBlank()) Formatters.periodDateRange(PeriodFilter.ALL_TIME)
        else Formatters.periodDateRange(selectedPeriod, customStart, customEnd)
    }
    val openingBalance = remember(accounts, allTransactions, activeRange, filter.accountFilterId) {
        AccountingEngine.periodOpeningBalance(
            accounts = accounts,
            transactions = allTransactions,
            periodStartMillis = activeRange.startMillis,
            accountId = filter.accountFilterId
        )
    }
    val activeFilterCount = listOfNotNull(
        filter.typeFilter,
        filter.accountFilterId,
        filter.categoryFilterId,
        filter.query.takeIf { it.isNotBlank() }
    ).size

    val totalIn = txs.filter { it.type == TransactionType.INCOME || it.type == TransactionType.REFUND }.sumOf { it.amount }
    val totalOut = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom)))
            .padding(start = contentStartPadding, end = 12.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Transactions Ledger", style = MaterialTheme.typography.headlineSmall)
                Text("${txs.size} record(s) shown", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeuoIconButton(
                    icon = Icons.Rounded.SwapVert,
                    contentDescription = "Sort transactions",
                    selected = filter.sortMode != TransactionSortMode.NEWEST || filter.sortByAmountDesc,
                    onClick = { showSortDialog = true },
                    modifier = Modifier.testTag("tx_sort_button")
                )
                SkeuoIconButton(
                    icon = Icons.Rounded.FilterList,
                    contentDescription = "Filters",
                    selected = showFilters || filter.accountFilterId != null || filter.categoryFilterId != null,
                    onClick = { showFilters = !showFilters }
                )
                SkeuoIconButton(
                    icon = Icons.Rounded.Checklist,
                    contentDescription = "Bulk Select",
                    selected = bulkMode,
                    onClick = {
                        bulkMode = !bulkMode
                        if (!bulkMode) selectedIds.clear()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Scrollable Month Strip (PDF p.9)
        val monthChoices = remember {
            val base = Calendar.getInstance()
            (-4..2).map { off ->
                val c = (base.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, off)
                }
                Triple(
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH),
                    java.text.SimpleDateFormat("MMM yyyy", Locale.US).format(c.time).uppercase(Locale.US)
                )
            }
        }
        var selectedMonthIdx by remember { mutableIntStateOf(4) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(monthChoices.size) { i ->
                    val (yr, mo, label) = monthChoices[i]
                    val active = i == selectedMonthIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color.White else Color.Transparent)
                            .border(
                                width = if (active) 1.2.dp else 0.dp,
                                color = if (active) GlassPurpleCore.copy(alpha = 0.35f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                selectedMonthIdx = i
                                vm.selectMonth(yr, mo)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (active) GlassPurpleCore else InkSecondary
                        )
                    }
                }
            }
            SkeuoIconButton(
                icon = Icons.Rounded.CalendarMonth,
                contentDescription = "All months",
                onClick = {
                    selectedMonthIdx = -1
                    vm.setPeriod(com.example.util.PeriodFilter.ALL_TIME)
                },

                visualSize = 40.dp
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Timespan quick filters (decompiled dialog_filter_timespan parity)
        val timespans = listOf(
            PeriodFilter.THIS_MONTH,
            PeriodFilter.QUARTERLY,
            PeriodFilter.HALF_YEARLY,
            PeriodFilter.THIS_YEAR,
            PeriodFilter.ALL_TIME
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(timespans) { p ->
                SkeuoChip(
                    label = p.label,
                    selected = selectedPeriod == p,
                    onClick = {
                        selectedMonthIdx = -1
                        vm.setPeriod(p)
                    },
                    modifier = Modifier.testTag("tx_timespan_${p.name.lowercase()}")
                )
            }
        }

        if (showSortDialog) {
            FullScreenModalScreen(
                title = "Sort Transactions",
                subtitle = "Choose ordering for ledger entries",
                onDismiss = { showSortDialog = false }
            ) {
                MilkyCard(cornerRadius = 22.dp, contentPadding = PaddingValues(10.dp)) {
                    TransactionSortMode.entries.forEach { mode ->
                        val selected = filter.sortMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) GlassPurpleSoft else Color.Transparent)
                                .clickable {
                                    vm.updateFilter {
                                        it.copy(
                                            sortMode = mode,
                                            sortByAmountDesc = mode == TransactionSortMode.AMOUNT_DESC
                                        )
                                    }
                                    showSortDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("tx_sort_option_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) GlassPurpleDeep else InkPrimary
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = GlassPurpleDeep)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4 Circular Quick Action Shortcuts: History, Budget, ATM, Events (PDF p.9)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Triple("History", Icons.Rounded.History, OrbBlueCore) to { vm.selectTab(MainTab.REPORTS) },
                Triple("Budget", Icons.Rounded.TrackChanges, OrbPurpleCore) to { vm.navigateMore(MoreRoute.BUDGETS) },
                Triple("ATM", Icons.Rounded.LocalAtm, IncomeGreen) to { vm.openQuickAdd(TransactionType.TRANSFER, isAtmPreset = true) },
                Triple("Events", Icons.Rounded.Event, OrbOrangeCore) to { vm.navigateMore(MoreRoute.EVENTS) }
            ).forEach { (meta, action) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("ledger_shortcut_${meta.first.lowercase()}")
                ) {
                    LiquidOrbIcon(
                        icon = meta.second,
                        lightColor = meta.third,
                        coreColor = meta.third,
                        deepColor = meta.third,
                        size = 46.dp,
                        iconSize = 22.dp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(meta.first, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Global Smart Search Bar
        SkeuoTextField(
            value = filter.query,
            onValueChange = { q -> vm.updateFilter { it.copy(query = q) } },
            label = "",
            placeholder = "Search description, amount, tags, place, account...",
            leadingIcon = Icons.Rounded.Search,
            trailing = if (filter.query.isNotEmpty()) {
                {
                    SkeuoIconButton(
                        icon = Icons.Rounded.Clear,
                        contentDescription = "Clear search",
                        visualSize = 30.dp,
                        onClick = { vm.updateFilter { it.copy(query = "") } }
                    )
                }
            } else null,
            modifier = Modifier.testTag("tx_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Type filter with Metaball Merging / Gooey Liquid Merge droplets
        val txOpts = listOf("All", "Income", "Expense", "Transfer")
        val txIdx = when (filter.typeFilter) {
            TransactionType.INCOME -> 1
            TransactionType.EXPENSE -> 2
            TransactionType.TRANSFER -> 3
            else -> 0
        }
        GooeySegmentedMenu(
            options = txOpts,
            selectedIndex = txIdx,
            onSelect = { idx ->
                val newType = when (idx) {
                    1 -> TransactionType.INCOME
                    2 -> TransactionType.EXPENSE
                    3 -> TransactionType.TRANSFER
                    else -> null
                }
                vm.updateFilter { it.copy(typeFilter = newType) }
            }
        )

        if (showFilters) {
            Spacer(modifier = Modifier.height(8.dp))
            MilkyCard(cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                Text("Account Filter", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        SkeuoChip("All Accounts", filter.accountFilterId == null, {
                            vm.updateFilter { it.copy(accountFilterId = null) }
                        })
                    }
                    items(accounts, key = { it.id }) { a ->
                        SkeuoChip(a.name, filter.accountFilterId == a.id, {
                            vm.updateFilter { it.copy(accountFilterId = if (it.accountFilterId == a.id) null else a.id) }
                        })
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Category Filter", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        SkeuoChip("All Categories", filter.categoryFilterId == null, {
                            vm.updateFilter { it.copy(categoryFilterId = null) }
                        })
                    }
                    items(categories, key = { it.id }) { c ->
                        SkeuoChip(c.name, filter.categoryFilterId == c.id, {
                            vm.updateFilter { it.copy(categoryFilterId = if (it.categoryFilterId == c.id) null else c.id) }
                        })
                    }
                }
            }
        }

        // Bulk Action Bar
        if (bulkMode) {
            Spacer(modifier = Modifier.height(8.dp))
            MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedIds.size} selected", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            if (selectedIds.size == txs.size) selectedIds.clear()
                            else {
                                selectedIds.clear()
                                selectedIds.addAll(txs.map { it.id })
                            }
                        }) {
                            Text(if (selectedIds.size == txs.size) "None" else "All", color = GlassPurpleCore)
                        }
                        SkeuoButton(
                            text = "Delete",
                            tint = ExpenseRed,
                            enabled = selectedIds.isNotEmpty(),
                            height = 40.dp,
                            onClick = { confirmBulkDelete = true }
                        )
                    }
                }
            }
        }

        // Applied filter indicator strip with quick Clear button (decompiled dialog_filter_activities parity)
        if (activeFilterCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SkeuoBadge("$activeFilterCount filter(s) applied", GlassPurpleDeep, GlassPurpleSoft)
                    filter.accountFilterId?.let { id ->
                        accMap[id]?.name?.let { name ->
                            SkeuoBadge(name, InkPrimary, Color.White)
                        }
                    }
                    filter.categoryFilterId?.let { id ->
                        catMap[id]?.name?.let { name ->
                            SkeuoBadge(name, InkPrimary, Color.White)
                        }
                    }
                }
                TextButton(
                    onClick = {
                        vm.updateFilter {
                            TransactionFilterState(sortMode = it.sortMode, sortByAmountDesc = it.sortByAmountDesc)
                        }
                    },
                    modifier = Modifier.testTag("tx_clear_filters_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear filters", tint = ExpenseRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = ExpenseRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Running summary strip + Opening Balance banner (QueryUtils.g parity)
        Spacer(modifier = Modifier.height(10.dp))
        MilkyCard(
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.fillMaxWidth().testTag("tx_opening_balance_banner")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedPeriod == PeriodFilter.ALL_TIME) "Initial opening balance"
                    else "Opening balance (${selectedPeriod.label})",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
                AmountText(
                    Formatters.formatAmount(openingBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                    color = if (openingBalance < 0) ExpenseRed else GlassPurpleDeep,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp), modifier = Modifier.weight(1f)) {
                Text("Inflow", style = MaterialTheme.typography.labelSmall)
                AmountText(
                    Formatters.formatCompactAmount(totalIn, settings.currencySymbol),
                    color = IncomeGreen,
                    fontSize = 14.sp
                )
            }
            MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp), modifier = Modifier.weight(1f)) {
                Text("Outflow", style = MaterialTheme.typography.labelSmall)
                AmountText(
                    Formatters.formatCompactAmount(totalOut, settings.currencySymbol),
                    color = ExpenseRed,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (txs.isEmpty()) {
            SkeuoEmptyState(
                icon = Icons.Rounded.ReceiptLong,
                title = "No matching transactions",
                message = "Tap the + button below to record income, expenses, or transfers, or adjust your filters.",
                actionLabel = "Add Transaction",
                onAction = { vm.openQuickAdd(TransactionType.EXPENSE) }
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(txs, key = { it.id }) { tx ->
                    val isSelected = selectedIds.contains(tx.id)
                    TransactionRowCard(
                        tx = tx,
                        accountName = accMap[tx.accountId]?.let { accountDisplayName(it) } ?: "Account",
                        toAccountName = tx.toAccountId?.let { accMap[it]?.let { a -> accountDisplayName(a) } },
                        category = tx.categoryId?.let { catMap[it] },
                        currencySymbol = settings.currencySymbol,
                        numberFormat = settings.numberFormat,
                        dateFormat = settings.dateFormat,
                        hideBalances = settings.hideBalances,
                        selected = isSelected,
                        account = accMap[tx.accountId],
                        toAccount = tx.toAccountId?.let { accMap[it] },
                        onClick = {
                            if (bulkMode) {
                                if (isSelected) selectedIds.remove(tx.id) else selectedIds.add(tx.id)
                            } else {
                                onOpenTransactionDetail(tx)
                            }
                        }
                    )
                }
            }
        }
    }

    if (confirmBulkDelete) {
        FullScreenInfoDialog(
            title = "Delete ${selectedIds.size} Transactions?",
            icon = Icons.Rounded.DeleteForever,
            accentColor = ExpenseRed,
            primaryAccent = ExpenseRed,
            primaryLabel = "Delete All",
            onDismiss = { confirmBulkDelete = false },
            onPrimary = {
                vm.deleteTransactionsBulk(selectedIds.toList())
                selectedIds.clear()
                bulkMode = false
                confirmBulkDelete = false
            }
        ) {
            Text(
                "Each account balance will be automatically reversed. This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }
    }
}

@Composable
fun TransactionDetailDialog(
    tx: TransactionEntity,
    accountName: String,
    toAccountName: String?,
    categoryName: String,
    currencySymbol: String,
    numberFormat: String,
    dateFormat: String,
    account: AccountEntity? = null,
    toAccount: AccountEntity? = null,
    category: CategoryEntity? = null,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    val accent = when (tx.type) {
        TransactionType.INCOME, TransactionType.REFUND -> IncomeGreen
        TransactionType.EXPENSE -> ExpenseRed
        else -> GlassPurpleCore
    }
    val softBg = when (tx.type) {
        TransactionType.INCOME, TransactionType.REFUND -> IncomeGreenSoft
        TransactionType.EXPENSE -> ExpenseRedSoft
        else -> GlassPurpleSoft
    }

    FullScreenModalScreen(
        title = TransactionType.label(tx.type),
        subtitle = "${Formatters.formatDate(tx.dateMillis, dateFormat)} ${tx.timeText}".trim(),
        onDismiss = onDismiss,
        trailingAction = {
            SkeuoBadge(text = tx.type, color = accent, backgroundColor = softBg)
        },
        bottomBar = {
            SkeuoButton(
                text = "Delete",
                icon = Icons.Rounded.DeleteOutline,
                tint = ExpenseRed,
                onClick = { confirmDelete = true },
                modifier = Modifier.weight(1f)
            )
            LiquidGlassButton(
                text = "Edit",
                icon = Icons.Rounded.Edit,
                onClick = onEdit,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true, contentPadding = PaddingValues(18.dp)) {
            Text("Amount", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            AmountText(
                text = Formatters.formatAmount(tx.amount, currencySymbol, numberFormat),
                fontSize = 28.sp,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
        }
        MilkyCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow("Description", tx.description.ifBlank { "—" })
                DetailRow("Date", "${Formatters.formatDate(tx.dateMillis, dateFormat)} ${tx.timeText}".trim())
                val accountValue = buildAnnotatedString {
                    if (tx.type == TransactionType.TRANSFER && !toAccountName.isNullOrBlank()) {
                        val (fromColor, toColor) = LedgerTextColors.transferAccountColors(
                            fromAccount = account,
                            fromName = accountName,
                            toAccount = toAccount,
                            toName = toAccountName
                        )
                        withStyle(SpanStyle(color = fromColor, fontWeight = FontWeight.Bold)) { append(accountName) }
                        withStyle(SpanStyle(color = InkMuted)) { append(" → ") }
                        withStyle(SpanStyle(color = toColor, fontWeight = FontWeight.Bold)) { append(toAccountName) }
                    } else {
                        val accColor = LedgerTextColors.accountColor(account, accountName)
                        withStyle(SpanStyle(color = accColor, fontWeight = FontWeight.Bold)) { append(accountName) }
                    }
                }
                DetailRowStyled("Account", accountValue)
                if (tx.type != TransactionType.TRANSFER) {
                    val catColor = LedgerTextColors.categoryColor(category, InkPrimary)
                    DetailRowStyled(
                        "Category",
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = catColor, fontWeight = FontWeight.Bold)) { append(categoryName) }
                        }
                    )
                }
                if (tx.subcategoryName.isNotBlank()) DetailRow("Subcategory", tx.subcategoryName)
                if (tx.tags.isNotBlank()) DetailRow("Tags", tx.tags)
                if (tx.event.isNotBlank()) DetailRow("Event", tx.event)
                if (tx.place.isNotBlank()) DetailRow("Place", tx.place)
                if (tx.travelCurrencySymbol.isNotBlank() && tx.travelCurrencyAmount != null) {
                    DetailRow("Travel FX", "${tx.travelCurrencySymbol} ${tx.travelCurrencyAmount} @ ${tx.travelCurrencyRate ?: "-"}")
                }
                if (tx.notes.isNotBlank()) DetailRow("Notes", tx.notes)
                if (tx.sourceVoucherType.isNotBlank()) DetailRow("Source Voucher", tx.sourceVoucherType)
            }
        }
        SkeuoButton(
            text = "Duplicate Entry",
            icon = Icons.Rounded.ContentCopy,
            tint = GlassPurpleDeep,
            onClick = onDuplicate,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmDelete) {
        FullScreenInfoDialog(
            title = "Delete Transaction?",
            icon = Icons.Rounded.DeleteOutline,
            accentColor = ExpenseRed,
            primaryAccent = ExpenseRed,
            primaryLabel = "Confirm Delete",
            onDismiss = { confirmDelete = false },
            onPrimary = {
                confirmDelete = false
                onDelete()
                onDismiss()
            }
        ) {
            Text(
                "This will remove the record and reverse its impact on account balances.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = InkPrimary)
    }
}

@Composable
private fun DetailRowStyled(label: String, value: AnnotatedString) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
