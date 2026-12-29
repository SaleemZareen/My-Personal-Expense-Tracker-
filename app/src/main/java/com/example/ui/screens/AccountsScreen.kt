package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.data.catalog.FinancialProviderCatalog
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.Formatters

@Composable
fun AccountsScreen(
    vm: FinanceViewModel,
    onOpenTransactionDetail: (TransactionEntity) -> Unit,
    onOpenDrawer: () -> Unit = {},
    showMenuButton: Boolean = true,
    contentStartPadding: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val reconciliations by vm.reconciliations.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var showEditor by remember { mutableStateOf<AccountEntity?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    var reconcilingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var statementAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    val displayed = remember(accounts, showArchived) {
        if (showArchived) accounts else accounts.filter { !it.isArchived }
    }
    val totalPositive = accounts.filter { !it.isArchived && it.currentBalance > 0 }.sumOf { it.currentBalance }
    val totalNegative = accounts.filter { !it.isArchived && it.currentBalance < 0 }.sumOf { it.currentBalance }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = contentStartPadding, end = 12.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        Text("${accounts.count { !it.isArchived }} active account(s)", style = MaterialTheme.typography.bodySmall)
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
                        onClick = { isCreating = true },
                        height = 42.dp,
                        modifier = Modifier.testTag("add_account_button")
                    )
                }
            }
        }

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
                        Text("TOTAL ASSETS", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        AmountText(
                            Formatters.formatAmount(totalPositive, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances),
                            color = IncomeGreen,
                            fontSize = 18.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("CREDIT / LIABILITIES", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        AmountText(
                            Formatters.formatAmount(totalNegative, settings.currencySymbol, settings.numberFormat, false, hidden = settings.hideBalances),
                            color = if (totalNegative < 0) ExpenseRed else InkMuted,
                            fontSize = 18.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoChip("Active Only", !showArchived, { showArchived = false })
                    SkeuoChip("Show Archived", showArchived, { showArchived = true })
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.AccountBalance,
                    title = "No accounts added yet",
                    message = "Add your Cash, Bank, Easypaisa/JazzCash Wallet, Savings, or Credit Card accounts.",
                    actionLabel = "Add First Account",
                    onAction = { isCreating = true }
                )
            }
        } else {
            items(displayed, key = { it.id }) { acc ->
                val txCount = transactions.count { it.accountId == acc.id || it.toAccountId == acc.id }
                MilkyCard(
                    cornerRadius = 22.dp,
                    onClick = { statementAccount = acc }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccountProviderBadge(
                            accountType = acc.type,
                            name = acc.name,
                            providerCode = acc.providerCode,
                            logoUrl = acc.logoUrl,
                            size = 46.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(acc.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                if (acc.isArchived) SkeuoBadge("Archived", InkMuted, SoftWell)
                                if (acc.isDemoData) SkeuoBadge("DEMO", WarningAmber, WarningAmberSoft)
                            }
                            val subExtra = when {
                                acc.type == AccountType.PERSONAL_LENDING && acc.currentBalance >= 0 -> "Receivable"
                                acc.type == AccountType.PERSONAL_LENDING && acc.currentBalance < 0 -> "Payable"
                                acc.personPhone.isNotBlank() -> acc.personPhone
                                else -> "$txCount tx"
                            }
                            Text(
                                "${AccountType.label(acc.type)} • $subExtra • ${acc.currency}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        AmountText(
                            Formatters.formatAmount(acc.currentBalance, settings.currencySymbol, settings.numberFormat, hidden = settings.hideBalances),
                            color = if (acc.currentBalance < 0) ExpenseRed else InkPrimary,
                            fontSize = 15.sp
                        )
                    }
                    if (acc.sourceClosingBalance != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val diff = acc.currentBalance - acc.sourceClosingBalance
                        Text(
                            text = "Hysab Kytab Source Closing: ${Formatters.formatAmount(acc.sourceClosingBalance, settings.currencySymbol, settings.numberFormat)} (Diff: ${String.format("%.2f", diff)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (kotlin.math.abs(diff) < 0.5) IncomeGreen else WarningAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeuoButton(
                            text = "Statement",
                            icon = Icons.Rounded.ReceiptLong,
                            height = 40.dp,
                            onClick = { statementAccount = acc },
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
                            onClick = { showEditor = acc }
                        )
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
                val accName = accounts.firstOrNull { it.id == rec.accountId }?.name ?: "Account"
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

    if (isCreating || showEditor != null) {
        AccountEditorDialog(
            existing = showEditor,
            defaultCurrency = settings.currencyCode,
            onDismiss = { isCreating = false; showEditor = null },
            onSave = { acc, isPeopleNew, isReceivable ->
                if (isPeopleNew) {
                    vm.savePeopleAccount(acc, isReceivable = isReceivable)
                } else {
                    vm.saveAccount(acc)
                }
                isCreating = false
                showEditor = null
            },
            onArchiveToggle = { acc -> vm.archiveAccount(acc, !acc.isArchived); showEditor = null },
            onDelete = { acc -> vm.deleteOrArchiveAccount(acc); showEditor = null }
        )
    }

    reconcilingAccount?.let { acc ->
        ReconcileAccountDialog(
            account = acc,
            currencySymbol = settings.currencySymbol,
            onDismiss = { reconcilingAccount = null },
            onConfirm = { newBal, reason ->
                vm.reconcileAccount(acc.id, newBal, reason)
                reconcilingAccount = null
            }
        )
    }

    statementAccount?.let { acc ->
        val accMap = accounts.associateBy { it.id }
        val accTxs = transactions.filter { it.accountId == acc.id || it.toAccountId == acc.id }
        AlertDialog(
            onDismissRequest = { statementAccount = null },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("${acc.name} Statement") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Current Balance: ${Formatters.formatAmount(acc.currentBalance, settings.currencySymbol, settings.numberFormat)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = GlassPurpleCore
                    )
                    if (accTxs.isEmpty()) {
                        Text("No transactions recorded for this account yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(accTxs, key = { it.id }) { tx ->
                                TransactionRowCard(
                                    tx = tx,
                                    accountName = accMap[tx.accountId]?.name ?: "Account",
                                    toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                                    category = tx.categoryId?.let { catMap[it] },
                                    currencySymbol = settings.currencySymbol,
                                    numberFormat = settings.numberFormat,
                                    dateFormat = settings.dateFormat,
                                    hideBalances = settings.hideBalances,
                                    onClick = { statementAccount = null; onOpenTransactionDetail(tx) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { SkeuoButton("Close", { statementAccount = null }) }
        )
    }
}

@Composable
private fun AccountEditorDialog(
    existing: AccountEntity?,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (account: AccountEntity, isPeopleNew: Boolean, isReceivable: Boolean) -> Unit,
    onArchiveToggle: (AccountEntity) -> Unit,
    onDelete: (AccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: AccountType.BANK) }
    var providerCode by remember { mutableStateOf(existing?.providerCode.orEmpty()) }
    var customDomain by remember { mutableStateOf("") }
    var personPhone by remember { mutableStateOf(existing?.personPhone.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }

    val initialIsNegative = (existing?.openingBalance ?: 0.0) < 0.0
    var balanceSignMode by remember { mutableIntStateOf(if (initialIsNegative) 1 else 0) } // 0=Positive/Receivable, 1=Negative/Payable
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(26.dp),
        title = { Text(if (existing == null) "New Account" else "Edit Account", fontWeight = FontWeight.Bold, color = InkPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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

                // Pakistan Banks Picker (all major banks with emblems/logos)
                if (isPakistanBank) {
                    val banks = remember(searchQuery) { FinancialProviderCatalog.searchBanks(searchQuery) }
                    Text("Select Pakistani Bank (${banks.size})", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    SkeuoTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Search Bank",
                        placeholder = "HBL, Meezan, UBL, Alfalah..."
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF6F8FC))
                            .border(1.dp, PearlBorderSubtle, RoundedCornerShape(16.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        banks.forEach { bank ->
                            val selected = providerCode == bank.code
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.2.dp else 0.dp,
                                        color = if (selected) GlassPurpleCore.copy(alpha = 0.55f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        providerCode = bank.code
                                        name = bank.shortName
                                        error = ""
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProviderEmblemBadge(provider = bank, size = 34.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    bank.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) GlassPurpleDeep else InkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = GlassPurpleCore, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Pakistan Mobile Wallets Picker (all major wallets with emblems/logos)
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
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF6F8FC))
                            .border(1.dp, PearlBorderSubtle, RoundedCornerShape(16.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        wallets.forEach { wallet ->
                            val selected = providerCode == wallet.code
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.2.dp else 0.dp,
                                        color = if (selected) GlassPurpleCore.copy(alpha = 0.55f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        providerCode = wallet.code
                                        name = wallet.shortName
                                        error = ""
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProviderEmblemBadge(provider = wallet, size = 34.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    wallet.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) GlassPurpleDeep else InkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = GlassPurpleCore, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // International Bank / Vault (manual name entry + live auto-fetched HTTPS logo preview)
                if (isIntlBank) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF6F8FC))
                            .border(1.dp, PearlBorderSubtle, RoundedCornerShape(16.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccountProviderBadge(
                            accountType = AccountType.INTERNATIONAL_BANK,
                            name = name.ifBlank { "Bank" },
                            logoUrl = resolvedIntlLogoUrl,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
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
                    isPakistanBank -> "e.g., Meezan Salary Account"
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
        },
        confirmButton = {
            LiquidGlassButton(
                text = "Save",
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
                modifier = Modifier.testTag("save_account_button")
            )
        },
        dismissButton = { SkeuoButton("Cancel", onDismiss) }
    )
}

@Composable
private fun ReconcileAccountDialog(
    account: AccountEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    var target by remember { mutableStateOf(String.format("%.2f", account.currentBalance)) }
    var reason by remember { mutableStateOf("Physical count reconciliation") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Reconcile ${account.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current Recorded Balance: $currencySymbol ${String.format("%.2f", account.currentBalance)}", style = MaterialTheme.typography.bodySmall)
                SkeuoTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = "Actual Verified Balance ($currencySymbol)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                SkeuoTextField(reason, { reason = it }, "Audit Reason")
            }
        },
        confirmButton = {
            LiquidGlassButton("Adjust & Log", onClick = {
                val valNum = target.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                onConfirm(valNum, reason)
            })
        },
        dismissButton = { SkeuoButton("Cancel", onDismiss) }
    )
}
