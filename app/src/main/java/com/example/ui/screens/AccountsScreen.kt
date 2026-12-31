package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.FinancialProviderCatalog
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.Formatters

private val genericStarterAccountNames = setOf(
    "cash", "savings", "bank account", "mobile wallet", "credit card"
)

/**
 * Identifies an untouched starter placeholder row so it can automatically hide
 * once the user adds a real account of the same [AccountType] (e.g. adding ABL hides "Bank Account").
 */
fun isGenericPlaceholderAccount(account: AccountEntity, txCount: Int): Boolean {
    return txCount == 0 &&
        !account.isArchived &&
        account.providerCode.isBlank() &&
        account.logoUrl.isBlank() &&
        account.personPhone.isBlank() &&
        account.openingBalance == 0.0 &&
        account.currentBalance == 0.0 &&
        account.name.trim().lowercase() in genericStarterAccountNames
}

/**
 * Returns the user-facing account title, resolving the bank/wallet short name from
 * [FinancialProviderCatalog] if the stored name is blank or still a generic placeholder
 * (e.g. "Bank Account" with providerCode "ABL" displays as "ABL Bank" / "Allied Bank").
 */
fun accountDisplayName(account: AccountEntity): String {
    val cleanName = account.name.trim()
    val provider = if (account.providerCode.isNotBlank()) {
        FinancialProviderCatalog.findByCode(account.providerCode)
    } else null
    if (provider != null && (cleanName.isBlank() || cleanName.lowercase() in genericStarterAccountNames)) {
        return provider.shortName.ifBlank { provider.name }
    }
    return cleanName.ifBlank { AccountType.label(account.type) }
}

@Composable
fun AccountsScreen(
    vm: FinanceViewModel,
    onOpenTransactionDetail: (TransactionEntity) -> Unit,
    onOpenDrawer: () -> Unit = {},
    showMenuButton: Boolean = true,
    contentStartPadding: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val reconciliations by vm.reconciliations.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var createType by remember { mutableStateOf<String?>(null) }
    var reconcilingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    val txCountByAccount = remember(transactions) {
        val map = mutableMapOf<Long, Int>()
        transactions.forEach { tx ->
            map[tx.accountId] = (map[tx.accountId] ?: 0) + 1
            tx.toAccountId?.let { toId -> map[toId] = (map[toId] ?: 0) + 1 }
        }
        map
    }

    val inflowByAccount = remember(transactions) {
        val map = mutableMapOf<Long, Double>()
        transactions.forEach { tx ->
            when (tx.type) {
                TransactionType.INCOME, TransactionType.REFUND ->
                    map[tx.accountId] = (map[tx.accountId] ?: 0.0) + tx.amount
                TransactionType.TRANSFER ->
                    tx.toAccountId?.let { toId -> map[toId] = (map[toId] ?: 0.0) + tx.amount }
            }
        }
        map
    }

    val outflowByAccount = remember(transactions) {
        val map = mutableMapOf<Long, Double>()
        transactions.forEach { tx ->
            when (tx.type) {
                TransactionType.EXPENSE, TransactionType.TRANSFER ->
                    map[tx.accountId] = (map[tx.accountId] ?: 0.0) + tx.amount
            }
        }
        map
    }

    val totalInflow = remember(transactions) {
        transactions.filter { it.type == TransactionType.INCOME || it.type == TransactionType.REFUND }.sumOf { it.amount }
    }
    val totalOutflow = remember(transactions) {
        transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    // Active accounts minus any generic empty starter placeholder when a real account exists for that type
    val activeNonPlaceholder = remember(accounts, txCountByAccount, showArchived) {
        val pool = if (showArchived) accounts else accounts.filter { !it.isArchived }
        val realTypes = pool
            .filter { !isGenericPlaceholderAccount(it, txCountByAccount[it.id] ?: 0) }
            .map { it.type }
            .toSet()
        pool.filter { acc ->
            val isPlaceholder = isGenericPlaceholderAccount(acc, txCountByAccount[acc.id] ?: 0)
            !isPlaceholder || acc.type !in realTypes
        }
    }

    val totalPositive = activeNonPlaceholder.filter { !it.isArchived && it.currentBalance > 0 }.sumOf { it.currentBalance }
    val totalNegative = activeNonPlaceholder.filter { !it.isArchived && it.currentBalance < 0 }.sumOf { it.currentBalance }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    // Canonical display order of account sections
    val sectionTypes = remember {
        listOf(
            AccountType.CASH,
            AccountType.BANK,
            AccountType.MOBILE_WALLET,
            AccountType.INTERNATIONAL_BANK,
            AccountType.SAVINGS,
            AccountType.CREDIT_CARD,
            AccountType.PERSONAL_LENDING
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = contentStartPadding, end = 12.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showMenuButton) {
                        SkeuoIconButton(
                            icon = Icons.Rounded.Menu,
                            contentDescription = "Open menu",
                            onClick = onOpenDrawer,
                            visualSize = 42.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column {
                        Text("All Accounts", style = MaterialTheme.typography.headlineSmall)
                        val realCount = accounts.count { !it.isArchived && !isGenericPlaceholderAccount(it, txCountByAccount[it.id] ?: 0) }
                        Text(
                            if (realCount > 0) "$realCount account(s) added" else "Add accounts under any type below",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoButton(
                        text = "Transfer",
                        icon = Icons.Rounded.SwapHoriz,
                        tint = GlassPurpleCore,
                        onClick = { vm.openQuickAdd(TransactionType.TRANSFER) },
                        height = 42.dp
                    )
                    LiquidGlassButton(
                        text = "New",
                        icon = Icons.Rounded.Add,
                        onClick = { createType = AccountType.BANK },
                        height = 42.dp,
                        modifier = Modifier.testTag("add_account_button")
                    )
                }
            }
        }

        // Top Summary Hero Card matching decompiled fragment_all_accounts.xml (What You Have, Inflow, Outflow)
        item {
            MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true, contentPadding = PaddingValues(18.dp)) {
                Text("What You Have", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                AmountText(
                    Formatters.formatAmount(totalPositive + totalNegative, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances),
                    color = InkPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("INFLOW :", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            Formatters.formatAmount(totalInflow, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances),
                            color = IncomeGreen,
                            fontSize = 15.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("OUTFLOW :", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            Formatters.formatAmount(totalOutflow, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances),
                            color = ExpenseRed,
                            fontSize = 15.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Assets: ${Formatters.formatAmount(totalPositive, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IncomeGreen
                    )
                    Text(
                        "Liabilities: ${Formatters.formatAmount(totalNegative, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (totalNegative < 0) ExpenseRed else InkMuted
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoChip("Active Only", !showArchived, { showArchived = false })
                    SkeuoChip("Show Archived", showArchived, { showArchived = true })
                }
            }
        }

        // Grouped Sections: Each type shows its real added accounts (hiding generic placeholder once added) + Add button!
        sectionTypes.forEach { sectionType ->
            val typeAccounts = activeNonPlaceholder.filter { it.type == sectionType }
            val realAccountsInType = typeAccounts.filter { !isGenericPlaceholderAccount(it, txCountByAccount[it.id] ?: 0) }
            val sectionLabel = AccountType.label(sectionType)

            if (realAccountsInType.isEmpty()) {
                // No real account added yet for this type -> show sleek parent card with direct Add button
                item(key = "placeholder_$sectionType") {
                    MilkyCard(
                        cornerRadius = 22.dp,
                        onClick = { createType = sectionType },
                        modifier = Modifier.testTag("placeholder_card_${sectionType.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                AccountProviderBadge(
                                    accountType = sectionType,
                                    name = sectionLabel,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        sectionLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = InkPrimary
                                    )
                                    Text(
                                        "No ${sectionLabel.lowercase()} added yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted
                                    )
                                }
                            }
                            SkeuoButton(
                                text = "Add",
                                icon = Icons.Rounded.Add,
                                tint = GlassPurpleDeep,
                                height = 40.dp,
                                onClick = { createType = sectionType },
                                modifier = Modifier.testTag("add_account_${sectionType.lowercase()}")
                            )
                        }
                    }
                }
            } else {
                // Real account(s) exist -> HIDE parent placeholder card, show header with + Add and the real account cards!
                item(key = "header_$sectionType") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$sectionLabel (${realAccountsInType.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = InkSecondary
                        )
                        TextButton(
                            onClick = { createType = sectionType },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                .testTag("add_account_${sectionType.lowercase()}")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = GlassPurpleCore, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Account", color = GlassPurpleCore, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }
                }

                items(realAccountsInType, key = { "acc_${it.id}" }) { acc ->
                    val txCount = txCountByAccount[acc.id] ?: 0
                    val inflow = inflowByAccount[acc.id] ?: 0.0
                    val outflow = outflowByAccount[acc.id] ?: 0.0
                    MilkyCard(
                        cornerRadius = 22.dp,
                        onClick = { vm.openAccountLedger(acc.id) },
                        modifier = Modifier.testTag("account_card_${acc.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccountProviderBadge(
                                accountType = acc.type,
                                name = accountDisplayName(acc),
                                providerCode = acc.providerCode,
                                logoUrl = acc.logoUrl,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(accountDisplayName(acc), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    if (acc.isArchived) SkeuoBadge("Archived", InkMuted, SoftWell)
                                    if (acc.isDemoData) SkeuoBadge("DEMO", WarningAmber, WarningAmberSoft)
                                }
                                val subExtra = when {
                                    acc.type == AccountType.PERSONAL_LENDING && acc.currentBalance >= 0 -> "Receivable"
                                    acc.type == AccountType.PERSONAL_LENDING && acc.currentBalance < 0 -> "Payable"
                                    acc.personPhone.isNotBlank() -> acc.personPhone
                                    else -> "$txCount transaction(s)"
                                }
                                Text(
                                    "$subExtra • ${acc.currency}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(
                                    Formatters.formatAmount(acc.currentBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                    color = if (acc.currentBalance < 0) ExpenseRed else InkPrimary,
                                    fontSize = 15.sp
                                )
                                Text("Available", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = InkMuted)
                            }
                        }

                        // Inflow / Outflow / Opening Balance row matching decompiled list_item_account_category.xml
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF6F8FC))
                                .border(1.dp, PearlBorderSubtle, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Inflow", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = InkMuted)
                                Text(
                                    Formatters.formatAmount(inflow, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IncomeGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Outflow", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = InkMuted)
                                Text(
                                    Formatters.formatAmount(outflow, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ExpenseRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Opening", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = InkMuted)
                                Text(
                                    Formatters.formatAmount(acc.openingBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (acc.sourceClosingBalance != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val diff = acc.currentBalance - acc.sourceClosingBalance
                            Text(
                                text = "Source Closing: ${Formatters.formatAmount(acc.sourceClosingBalance, settings.currencySymbol, settings.numberFormat)} (Diff: ${String.format("%.2f", diff)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (kotlin.math.abs(diff) < 0.5) IncomeGreen else WarningAmber
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkeuoButton(
                                text = "Transactions",
                                icon = Icons.Rounded.ReceiptLong,
                                height = 40.dp,
                                onClick = { vm.openAccountLedger(acc.id) },
                                modifier = Modifier.weight(1f)
                            )
                            SkeuoButton(
                                text = "Reconcile",
                                icon = Icons.Rounded.Balance,
                                height = 40.dp,
                                onClick = { reconcilingAccount = acc },
                                modifier = Modifier.weight(1f)
                            )
                            SkeuoIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Edit account",
                                onClick = { editingAccount = acc }
                            )
                        }
                    }
                }
            }
        }

        // Fallback section if any other custom account types exist
        val extraAccounts = activeNonPlaceholder.filter { it.type !in sectionTypes }
        if (extraAccounts.isNotEmpty()) {
            item { Text("Other Accounts", style = MaterialTheme.typography.labelLarge, color = InkSecondary) }
            items(extraAccounts, key = { "extra_${it.id}" }) { acc ->
                val displayName = accountDisplayName(acc)
                MilkyCard(cornerRadius = 22.dp, onClick = { vm.openAccountLedger(acc.id) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AccountProviderBadge(acc.type, displayName, acc.providerCode, acc.logoUrl, size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        AmountText(Formatters.formatAmount(acc.currentBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances))
                    }
                }
            }
        }

        if (reconciliations.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Reconciliation Audit Trail", style = MaterialTheme.typography.titleMedium)
            }
            items(reconciliations.take(5), key = { it.id }) { rec ->
                val accName = accounts.firstOrNull { it.id == rec.accountId }?.let { accountDisplayName(it) } ?: "Account"
                MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(accName, style = MaterialTheme.typography.labelLarge)
                            Text("${rec.reason} • ${Formatters.formatDate(rec.reconciledAt)}", style = MaterialTheme.typography.bodySmall)
                        }
                        AmountText(
                            Formatters.formatAmount(rec.difference, settings.currencySymbol, settings.numberFormat, includeSign = true),
                            color = if (rec.difference >= 0) IncomeGreen else ExpenseRed,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    // Full-Screen Account Create / Edit Screen
    if (createType != null || editingAccount != null) {
        AccountEditorFullScreen(
            existing = editingAccount,
            initialType = createType ?: editingAccount?.type ?: AccountType.BANK,
            defaultCurrency = settings.currencyCode,
            onDismiss = { createType = null; editingAccount = null },
            onSave = { acc, isPeopleNew, isReceivable ->
                if (isPeopleNew) {
                    vm.savePeopleAccount(acc, isReceivable = isReceivable)
                } else {
                    vm.saveAccount(acc)
                }
                createType = null
                editingAccount = null
            },
            onArchiveToggle = { acc -> vm.archiveAccount(acc, !acc.isArchived); editingAccount = null },
            onDelete = { acc -> vm.deleteOrArchiveAccount(acc); editingAccount = null }
        )
    }

    // Full-Screen Account Reconciliation Screen
    reconcilingAccount?.let { acc ->
        ReconcileAccountFullScreen(
            account = acc,
            currencySymbol = settings.currencySymbol,
            onDismiss = { reconcilingAccount = null },
            onConfirm = { newBal, reason ->
                vm.reconcileAccount(acc.id, newBal, reason)
                reconcilingAccount = null
            }
        )
    }
}

/**
 * Full-screen account ledger / transactions statement reachable from both Dashboard
 * ("What You Have") and All Accounts. Pressing Back always returns to the caller screen.
 */
@Composable
fun AccountStatementFullScreen(
    accountId: Long,
    vm: FinanceViewModel,
    onDismiss: () -> Unit,
    onOpenTransactionDetail: (TransactionEntity) -> Unit
) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val acc = remember(accounts, accountId) { accounts.firstOrNull { it.id == accountId } }
    if (acc == null) {
        LaunchedEffect(accountId) { onDismiss() }
        return
    }

    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }
    val accTxs = remember(transactions, acc.id) {
        transactions
            .filter { it.accountId == acc.id || it.toAccountId == acc.id }
            .sortedWith(compareByDescending<TransactionEntity> { it.dateMillis }.thenByDescending { it.id })
    }
    val accInflow = remember(accTxs, acc.id) {
        accTxs.sumOf { tx ->
            when {
                (tx.type == TransactionType.INCOME || tx.type == TransactionType.REFUND) && tx.accountId == acc.id -> tx.amount
                tx.type == TransactionType.TRANSFER && tx.toAccountId == acc.id -> tx.amount
                else -> 0.0
            }
        }
    }
    val accOutflow = remember(accTxs, acc.id) {
        accTxs.sumOf { tx ->
            when {
                (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.TRANSFER) && tx.accountId == acc.id -> tx.amount
                else -> 0.0
            }
        }
    }
    val displayTitle = accountDisplayName(acc)
    var peopleAction by remember(acc.id) { mutableStateOf<String?>(null) }
    var editingAccount by remember(acc.id) { mutableStateOf(false) }
    var reconcilingAccount by remember(acc.id) { mutableStateOf(false) }

    FullScreenModalScreen(
        title = displayTitle,
        subtitle = "${AccountType.label(acc.type)} • ${accTxs.size} transaction(s)",
        onDismiss = onDismiss,
        scrollable = false,
        trailingAction = {
            SkeuoIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Edit account",
                onClick = { editingAccount = true },
                visualSize = 40.dp
            )
        },
        bottomBar = {
            SkeuoButton(
                text = "Reconcile",
                icon = Icons.Rounded.Balance,
                onClick = { reconcilingAccount = true },
                modifier = Modifier.weight(1f)
            )
            LiquidGlassButton(
                text = "Add Transaction",
                icon = Icons.Rounded.Add,
                onClick = { vm.openQuickAdd(TransactionType.EXPENSE) },
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true, contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountProviderBadge(
                            accountType = acc.type,
                            name = displayTitle,
                            providerCode = acc.providerCode,
                            logoUrl = acc.logoUrl,
                            size = 50.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Available Balance", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                            AmountText(
                                Formatters.formatAmount(acc.currentBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                color = if (acc.currentBalance < 0) ExpenseRed else InkPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total Inflow", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            AmountText(
                                Formatters.formatAmount(accInflow, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                color = IncomeGreen,
                                fontSize = 14.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Total Outflow", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            AmountText(
                                Formatters.formatAmount(accOutflow, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                color = ExpenseRed,
                                fontSize = 14.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Opening", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            AmountText(
                                Formatters.formatAmount(acc.openingBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                                color = InkSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            if (acc.type == AccountType.PERSONAL_LENDING) {
                item {
                    MilkyCard(cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                        Text("Quick People Actions", style = MaterialTheme.typography.labelMedium, color = InkSecondary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("LEND" to "Lend", "BORROW" to "Borrow", "PAY" to "Pay", "RECEIVE" to "Receive").forEach { (key, label) ->
                                SkeuoButton(
                                    text = label,
                                    height = 48.dp,
                                    tint = if (key == "RECEIVE" || key == "BORROW") IncomeGreen else ExpenseRed,
                                    onClick = { peopleAction = key },
                                    modifier = Modifier.weight(1f).testTag("people_action_${key.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "All Transactions (${accTxs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
            }

            if (accTxs.isEmpty()) {
                item {
                    SkeuoEmptyState(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No transactions yet",
                        message = "Any income, expense, refund, or transfer linked to $displayTitle will appear here."
                    )
                }
            } else {
                items(accTxs, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        accountName = accMap[tx.accountId]?.let { accountDisplayName(it) } ?: "Account",
                        toAccountName = tx.toAccountId?.let { accMap[it]?.let { a -> accountDisplayName(a) } },
                        category = tx.categoryId?.let { catMap[it] },
                        currencySymbol = settings.currencySymbol,
                        numberFormat = settings.numberFormat,
                        dateFormat = settings.dateFormat,
                        hideBalances = settings.hideBalances,
                        account = accMap[tx.accountId],
                        toAccount = tx.toAccountId?.let { accMap[it] },
                        onClick = { onOpenTransactionDetail(tx) }
                    )
                }
            }
        }
    }

    peopleAction?.let { action ->
        val nonPeopleAccounts = accounts.filter { !it.isArchived && it.type != AccountType.PERSONAL_LENDING }
        var actAmount by remember(action) { mutableStateOf("") }
        var actDesc by remember(action) { mutableStateOf("") }
        var actAccId by remember(action) { mutableStateOf(nonPeopleAccounts.firstOrNull()?.id ?: acc.id) }
        FullScreenModalScreen(
            title = "${action.lowercase().replaceFirstChar { it.uppercase() }} • $displayTitle",
            subtitle = "Updates debt/receivable & selected cash/bank account",
            onDismiss = { peopleAction = null },
            bottomBar = {
                SkeuoButton("Cancel", { peopleAction = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton(
                    text = "Confirm",
                    onClick = {
                        val amt = actAmount.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                        if (amt <= 0.0) return@LiquidGlassButton
                        vm.recordPeopleAction(
                            action = action,
                            amount = amt,
                            accountId = actAccId,
                            personName = acc.name,
                            contactId = null,
                            description = actDesc.trim(),
                            dateMillis = System.currentTimeMillis()
                        )
                        peopleAction = null
                    },
                    modifier = Modifier.weight(1f).testTag("confirm_people_action_button")
                )
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(
                        value = actAmount,
                        onValueChange = { actAmount = it },
                        label = "Amount (${settings.currencySymbol})",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    if (nonPeopleAccounts.isNotEmpty()) {
                        Text("Cash / Bank Account", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(nonPeopleAccounts, key = { it.id }) { a ->
                                SkeuoChip(accountDisplayName(a), actAccId == a.id, { actAccId = a.id })
                            }
                        }
                    }
                    SkeuoTextField(value = actDesc, onValueChange = { actDesc = it }, label = "Notes (optional)")
                }
            }
        }
    }

    if (editingAccount) {
        AccountEditorFullScreen(
            existing = acc,
            initialType = acc.type,
            defaultCurrency = settings.currencyCode,
            onDismiss = { editingAccount = false },
            onSave = { updated, isPeopleNew, isReceivable ->
                if (isPeopleNew) vm.savePeopleAccount(updated, isReceivable = isReceivable)
                else vm.saveAccount(updated)
                editingAccount = false
            },
            onArchiveToggle = { a -> vm.archiveAccount(a, !a.isArchived); editingAccount = false },
            onDelete = { a ->
                vm.deleteOrArchiveAccount(a)
                editingAccount = false
                onDismiss()
            }
        )
    }

    if (reconcilingAccount) {
        ReconcileAccountFullScreen(
            account = acc,
            currencySymbol = settings.currencySymbol,
            onDismiss = { reconcilingAccount = false },
            onConfirm = { newBal, reason ->
                vm.reconcileAccount(acc.id, newBal, reason)
                reconcilingAccount = false
            }
        )
    }
}

@Composable
private fun AccountEditorFullScreen(
    existing: AccountEntity?,
    initialType: String,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (account: AccountEntity, isPeopleNew: Boolean, isReceivable: Boolean) -> Unit,
    onArchiveToggle: (AccountEntity) -> Unit,
    onDelete: (AccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var providerCode by remember { mutableStateOf(existing?.providerCode.orEmpty()) }
    var customDomain by remember { mutableStateOf("") }
    var personPhone by remember { mutableStateOf(existing?.personPhone.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }

    val initialIsNegative = (existing?.openingBalance ?: 0.0) < 0.0
    var balanceSignMode by remember { mutableIntStateOf(if (initialIsNegative) 1 else 0) }
    var amountText by remember {
        mutableStateOf(
            existing?.openingBalance?.let {
                val absVal = kotlin.math.abs(it)
                if (absVal == 0.0) "" else absVal.toString()
            } ?: ""
        )
    }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf("") }

    val isPeople = type == AccountType.PERSONAL_LENDING
    val isPakistanBank = type == AccountType.BANK
    val isWallet = type == AccountType.MOBILE_WALLET
    val isIntlBank = type == AccountType.INTERNATIONAL_BANK

    val resolvedIntlLogoUrl = remember(type, name, customDomain) {
        if (isIntlBank && name.isNotBlank()) {
            FinancialProviderCatalog.resolveInternationalBankLogoUrl(name, customDomain)
        } else {
            existing?.logoUrl.orEmpty()
        }
    }

    FullScreenModalScreen(
        title = if (existing == null) "New ${AccountType.label(type)}" else "Edit Account",
        subtitle = "Select type, logo & opening balance",
        onDismiss = onDismiss,
        bottomBar = {
            SkeuoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            LiquidGlassButton(
                text = "Save Account",
                onClick = {
                    if (name.isBlank()) {
                        error = if (isPeople) "Person name is required." else "Account name is required."
                        return@LiquidGlassButton
                    }
                    val rawAbs = if (amountText.isBlank()) {
                        0.0
                    } else {
                        val n = amountText.replace(",", "").toDoubleOrNull()
                        if (n == null || !n.isFinite() || n < 0.0) {
                            error = "Enter a valid positive amount."
                            return@LiquidGlassButton
                        }
                        n
                    }
                    val signedOpening = if (balanceSignMode == 1) -kotlin.math.abs(rawAbs) else kotlin.math.abs(rawAbs)
                    val safeLogoUrl = if (isIntlBank && FinancialProviderCatalog.isSafeHttpsLogoUrl(resolvedIntlLogoUrl)) {
                        resolvedIntlLogoUrl
                    } else {
                        ""
                    }
                    onSave(
                        AccountEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            type = type,
                            openingBalance = signedOpening,
                            currentBalance = existing?.currentBalance ?: signedOpening,
                            currency = existing?.currency ?: defaultCurrency,
                            notes = notes.trim(),
                            isArchived = existing?.isArchived ?: false,
                            sourceClosingBalance = existing?.sourceClosingBalance,
                            sourceTitle = existing?.sourceTitle,
                            importBatchId = existing?.importBatchId,
                            isDemoData = existing?.isDemoData ?: false,
                            providerCode = if (isPakistanBank || isWallet) providerCode else "",
                            logoUrl = safeLogoUrl,
                            personPhone = if (isPeople) personPhone.trim() else ""
                        ),
                        existing == null && isPeople,
                        balanceSignMode == 0
                    )
                },
                modifier = Modifier.weight(1f).testTag("save_account_button")
            )
        }
    ) {
        Text("Account Type", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AccountType.all) { t ->
                SkeuoChip(
                    label = AccountType.label(t),
                    selected = type == t,
                    onClick = {
                        if (type != t) {
                            type = t
                            providerCode = ""
                            searchQuery = ""
                            error = ""
                        }
                    }
                )
            }
        }

        // Pakistan Banks Picker (all major banks with real local logos)
        if (isPakistanBank) {
            val banks = remember(searchQuery) { FinancialProviderCatalog.searchBanks(searchQuery) }
            Text("Select Pakistani Bank (${banks.size})", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            SkeuoTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search Bank",
                placeholder = "HBL, Meezan, ABL, UBL, Alfalah..."
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF6F8FC))
                    .border(1.dp, PearlBorderSubtle, RoundedCornerShape(18.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                banks.forEach { bank ->
                    val selected = providerCode == bank.code
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .border(
                                width = if (selected) 1.3.dp else 0.dp,
                                color = if (selected) GlassPurpleCore.copy(alpha = 0.6f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                providerCode = bank.code
                                name = bank.shortName
                                error = ""
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProviderEmblemBadge(provider = bank, size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            bank.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) GlassPurpleDeep else InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = GlassPurpleCore, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Pakistan Mobile Wallets Picker (with real local logos)
        if (isWallet) {
            val wallets = remember(searchQuery) { FinancialProviderCatalog.searchWallets(searchQuery) }
            Text("Select Pakistani Mobile Wallet (${wallets.size})", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            SkeuoTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search Wallet",
                placeholder = "JazzCash, Easypaisa, SadaPay, NayaPay..."
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF6F8FC))
                    .border(1.dp, PearlBorderSubtle, RoundedCornerShape(18.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                wallets.forEach { wallet ->
                    val selected = providerCode == wallet.code
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .border(
                                width = if (selected) 1.3.dp else 0.dp,
                                color = if (selected) GlassPurpleCore.copy(alpha = 0.6f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                providerCode = wallet.code
                                name = wallet.shortName
                                error = ""
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProviderEmblemBadge(provider = wallet, size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            wallet.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) GlassPurpleDeep else InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = GlassPurpleCore, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // International Bank / Vault auto HTTPS logo preview
        if (isIntlBank) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF6F8FC))
                    .border(1.dp, PearlBorderSubtle, RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccountProviderBadge(
                    accountType = AccountType.INTERNATIONAL_BANK,
                    name = name.ifBlank { "Bank" },
                    logoUrl = resolvedIntlLogoUrl,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto Logo Preview", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    Text(
                        "Type any international bank or vault name below — logo fetches over HTTPS automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        }

        val nameLabel = when {
            isPeople -> "Person Name"
            isIntlBank -> "International Bank / Vault Name"
            isWallet -> "Wallet Account Title"
            isPakistanBank -> "Bank Account Title"
            type == AccountType.CASH -> "Cash Account Name"
            else -> "Account Name"
        }
        val namePlaceholder = when {
            isPeople -> "e.g., Ali Hassan, Bilal Traders"
            isIntlBank -> "e.g., Wise, HSBC, Revolut, Payoneer"
            isWallet -> "e.g., JazzCash Personal"
            isPakistanBank -> "e.g., ABL Salary Account"
            type == AccountType.CASH -> "e.g., Wallet Cash, Home Vault"
            else -> "e.g., Savings Account"
        }
        SkeuoTextField(
            value = name,
            onValueChange = { name = it; error = "" },
            label = nameLabel,
            placeholder = namePlaceholder,
            modifier = Modifier.testTag("account_name_input")
        )

        if (isIntlBank) {
            SkeuoTextField(
                value = customDomain,
                onValueChange = { customDomain = it },
                label = "Website Domain (Optional)",
                placeholder = "e.g., wise.com, hsbc.com"
            )
        }

        if (isPeople) {
            SkeuoTextField(
                value = personPhone,
                onValueChange = { personPhone = it },
                label = "Phone / Contact Details",
                placeholder = "e.g., 0300-1234567"
            )
        }

        Text(
            text = if (isPeople) "Person Balance Type" else "Balance Type",
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary
        )
        GooeySegmentedMenu(
            options = if (isPeople) listOf("Receivable (+)", "Payable (-)") else listOf("Positive (+)", "Negative (-)"),
            selectedIndex = balanceSignMode,
            onSelect = { balanceSignMode = it },
            modifier = Modifier.testTag("account_balance_sign_selector")
        )

        SkeuoTextField(
            value = amountText,
            onValueChange = { amountText = it; error = "" },
            label = when {
                isPeople && balanceSignMode == 0 -> "Receivable Amount (They owe me)"
                isPeople && balanceSignMode == 1 -> "Payable Amount (I owe them)"
                balanceSignMode == 0 -> "Opening Positive Balance"
                else -> "Opening Negative Balance"
            },
            placeholder = "0.00",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.testTag("account_amount_input")
        )

        SkeuoTextField(
            value = notes,
            onValueChange = { notes = it },
            label = if (isPeople) "Person Details / Notes" else "Account Details / Notes",
            placeholder = when {
                isPeople -> "Relation, address, repayment terms..."
                isWallet -> "Registered mobile number, limit..."
                isPakistanBank -> "Branch, IBAN / last 4 digits..."
                isIntlBank -> "Currency, SWIFT/IBAN note..."
                else -> "Notes"
            }
        )

        if (error.isNotEmpty()) Text(error, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
        if (existing != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeuoButton(
                    if (existing.isArchived) "Restore" else "Archive",
                    { onArchiveToggle(existing) },
                    modifier = Modifier.weight(1f)
                )
                SkeuoButton("Delete", { onDelete(existing) }, tint = ExpenseRed, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReconcileAccountFullScreen(
    account: AccountEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var target by remember { mutableStateOf(String.format("%.2f", account.currentBalance)) }
    var reason by remember { mutableStateOf("Physical count reconciliation") }

    FullScreenModalScreen(
        title = "Reconcile ${account.name}",
        subtitle = "Verify & adjust actual balance",
        onDismiss = onDismiss,
        bottomBar = {
            SkeuoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            LiquidGlassButton(
                text = "Adjust & Log",
                onClick = {
                    val valNum = target.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    onConfirm(valNum, reason)
                },
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true) {
            Text(
                "Current Recorded Balance",
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            AmountText(
                "$currencySymbol ${String.format("%.2f", account.currentBalance)}",
                color = InkPrimary,
                fontSize = 22.sp
            )
        }
        SkeuoTextField(
            value = target,
            onValueChange = { target = it },
            label = "Actual Verified Balance ($currencySymbol)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        SkeuoTextField(reason, { reason = it }, "Audit Reason")
    }
}
