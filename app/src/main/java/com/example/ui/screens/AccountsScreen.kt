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
                    SkeuoIconButton(
                        icon = Icons.Rounded.Menu,
                        contentDescription = "Open menu",
                        onClick = onOpenDrawer,
                        visualSize = 42.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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
                        val (orbLight, orbCore, orbDeep) = when (acc.type) {
                            AccountType.CASH -> Triple(OrbPurpleLight, OrbPurpleCore, OrbPurpleDeep)
                            AccountType.BANK -> Triple(OrbBlueLight, OrbBlueCore, OrbBlueDeep)
                            AccountType.CREDIT_CARD -> Triple(OrbOrangeLight, OrbOrangeCore, OrbOrangeDeep)
                            else -> Triple(OrbPearlLight, OrbBlueCore, OrbBlueDeep)
                        }
                        LiquidOrbIcon(
                            icon = CategoryIcons.accountIcon(acc.type),
                            lightColor = orbLight,
                            coreColor = orbCore,
                            deepColor = orbDeep,
                            size = 46.dp,
                            iconSize = 22.dp,
                            isCircle = false,
                            contentDescription = acc.type
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(acc.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                if (acc.isArchived) SkeuoBadge("Archived", InkMuted, SoftWell)
                                if (acc.isDemoData) SkeuoBadge("DEMO", WarningAmber, WarningAmberSoft)
                            }
                            Text(
                                "${AccountType.label(acc.type)} • $txCount tx • ${acc.currency}",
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
            onSave = { vm.saveAccount(it); isCreating = false; showEditor = null },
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
    onSave: (AccountEntity) -> Unit,
    onArchiveToggle: (AccountEntity) -> Unit,
    onDelete: (AccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: AccountType.BANK) }
    var opening by remember { mutableStateOf(existing?.openingBalance?.let { if (it == 0.0) "" else it.toString() } ?: "") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(26.dp),
        title = { Text(if (existing == null) "New Account" else "Edit Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeuoTextField(name, { name = it; error = "" }, "Account Name", placeholder = "e.g., Meezan Bank, Cash, JazzCash", modifier = Modifier.testTag("account_name_input"))
                Text("Account Type", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AccountType.all) { t ->
                        SkeuoChip(AccountType.label(t), type == t, { type = t })
                    }
                }
                SkeuoTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = "Opening Balance",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                SkeuoTextField(notes, { notes = it }, "Notes", placeholder = "Branch, card limit, etc.")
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
                        error = "Account name is required."
                        return@LiquidGlassButton
                    }
                    val parsedOpening = if (opening.isBlank()) {
                        existing?.openingBalance ?: 0.0
                    } else {
                        val n = opening.replace(",", "").toDoubleOrNull()
                        if (n == null || !n.isFinite()) {
                            error = "Enter a valid opening balance."
                            return@LiquidGlassButton
                        }
                        n
                    }
                    onSave(
                        AccountEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            type = type,
                            openingBalance = parsedOpening,
                            currentBalance = existing?.currentBalance ?: parsedOpening,
                            currency = existing?.currency ?: defaultCurrency,
                            notes = notes.trim(),
                            isArchived = existing?.isArchived ?: false,
                            sourceClosingBalance = existing?.sourceClosingBalance,
                            sourceTitle = existing?.sourceTitle,
                            importBatchId = existing?.importBatchId,
                            isDemoData = existing?.isDemoData ?: false
                        )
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
