package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

// ---- DEBTS & LENDING SCREEN ----
@Composable
fun DebtsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val debts by vm.debts.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var filterDir by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var repaying by remember { mutableStateOf<DebtRecordEntity?>(null) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat

    val owedToMe = debts.filter { !it.isSettled && it.direction == DebtDirection.OWED_TO_ME }
        .sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }
    val iOwe = debts.filter { !it.isSettled && it.direction == DebtDirection.I_OWE }
        .sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }

    val displayed = remember(debts, filterDir) {
        if (filterDir == null) debts else debts.filter { it.direction == filterDir }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Debts & Lending",
                subtitle = "Repayments update cash without inflating I/E",
                onBack = { vm.navigateBackFromMore() },
                trailing = { LiquidGlassButton("Add", icon = Icons.Rounded.Add, height = 40.dp, onClick = { creating = true }) }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MilkyCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                    Text("Owed to Me", style = MaterialTheme.typography.labelSmall)
                    AmountText(Formatters.formatAmount(owedToMe, sym, fmt, false), color = IncomeGreen, fontSize = 16.sp)
                }
                MilkyCard(cornerRadius = 18.dp, modifier = Modifier.weight(1f)) {
                    Text("Money I Owe", style = MaterialTheme.typography.labelSmall)
                    AmountText(Formatters.formatAmount(iOwe, sym, fmt, false), color = ExpenseRed, fontSize = 16.sp)
                }
            }
        }
        item {
            val debtOpts = listOf("All", "Owed to Me", "I Owe")
            val selIdx = when (filterDir) {
                DebtDirection.OWED_TO_ME -> 1
                DebtDirection.I_OWE -> 2
                else -> 0
            }
            GooeySegmentedMenu(
                options = debtOpts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    filterDir = when (idx) {
                        1 -> DebtDirection.OWED_TO_ME
                        2 -> DebtDirection.I_OWE
                        else -> null
                    }
                }
            )
        }
        if (displayed.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.Handshake,
                    title = "No debt or lending records",
                    message = "Track borrowed money, personal loans, partial repayments, and settlements.",
                    actionLabel = "Record Entry",
                    onAction = { creating = true }
                )
            }
        } else {
            items(displayed, key = { it.id }) { debt ->
                val rem = (debt.principalAmount - debt.repaidAmount).coerceAtLeast(0.0)
                val pct = if (debt.principalAmount > 0) (debt.repaidAmount / debt.principalAmount).toFloat() else 0f
                val isOwe = debt.direction == DebtDirection.I_OWE
                MilkyCard(cornerRadius = 20.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                            Text(debt.description.ifBlank { if (isOwe) "Borrowed" else "Lent" }, style = MaterialTheme.typography.bodySmall)
                        }
                        if (debt.isSettled) SkeuoBadge("Settled", IncomeGreen, IncomeGreenSoft)
                        else SkeuoBadge(if (isOwe) "I Owe" else "Receivable", if (isOwe) ExpenseRed else IncomeGreen, if (isOwe) ExpenseRedSoft else IncomeGreenSoft)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeuoProgressBar(
                        pct,
                        colorStart = if (isOwe) Color(0xFFF6E9EA) else Color(0xFFEAF4EF),
                        colorEnd = if (isOwe) ExpenseRed else IncomeGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Repaid: ${Formatters.formatAmount(debt.repaidAmount, sym, fmt, false)}", style = MaterialTheme.typography.bodySmall)
                        Text("Balance: ${Formatters.formatAmount(rem, sym, fmt, false)}", style = MaterialTheme.typography.labelMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!debt.isSettled) {
                            LiquidGlassButton("Record Repayment", height = 40.dp, onClick = { repaying = debt }, modifier = Modifier.weight(1f))
                        }
                        SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete debt", { vm.deleteDebt(debt) }, tint = ExpenseRed, visualSize = 36.dp)
                    }
                }
            }
        }
    }

    if (creating) {
        var person by remember { mutableStateOf("") }
        var direction by remember { mutableStateOf(DebtDirection.OWED_TO_ME) }
        var principal by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var accId by remember { mutableStateOf<Long?>(accounts.firstOrNull { !it.isArchived }?.id) }
        var err by remember { mutableStateOf("") }
        FullScreenModalScreen(
            title = "New Debt / Lending Record",
            subtitle = "Tracks borrowed & lent money accurately",
            onDismiss = { creating = false },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val amt = principal.replace(",", "").toDoubleOrNull()
                    if (person.isBlank()) { err = "Person name is required."; return@LiquidGlassButton }
                    if (amt == null || amt <= 0.0) { err = "Enter a valid positive amount."; return@LiquidGlassButton }
                    vm.saveDebt(
                        DebtRecordEntity(
                            personName = person.trim(),
                            direction = direction,
                            principalAmount = amt,
                            description = desc.trim()
                        ),
                        accountId = accId
                    )
                    creating = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeuoChip("Owed to Me", direction == DebtDirection.OWED_TO_ME, { direction = DebtDirection.OWED_TO_ME })
                        SkeuoChip("I Owe", direction == DebtDirection.I_OWE, { direction = DebtDirection.I_OWE })
                    }
                    if (contacts.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(contacts, key = { it.id }) { c ->
                                SkeuoChip(c.name, person == c.name, { person = c.name })
                            }
                        }
                    }
                    SkeuoTextField(person, { person = it; err = "" }, "Person / Contact Name")
                    SkeuoTextField(principal, { principal = it; err = "" }, "Principal Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Adjust linked account (optional)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { SkeuoChip("Track Only", accId == null, { accId = null }) }
                        items(accounts.filter { !it.isArchived }, key = { it.id }) { a ->
                            SkeuoChip(a.name, accId == a.id, { accId = a.id })
                        }
                    }
                    SkeuoTextField(desc, { desc = it }, "Description / Terms")
                    if (err.isNotEmpty()) Text(err, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    repaying?.let { debt ->
        val rem = (debt.principalAmount - debt.repaidAmount).coerceAtLeast(0.0)
        var amtText by remember { mutableStateOf(String.format("%.2f", rem)) }
        var accId by remember { mutableStateOf<Long?>(accounts.firstOrNull { !it.isArchived }?.id) }
        var note by remember { mutableStateOf("") }
        FullScreenModalScreen(
            title = "Record Repayment",
            subtitle = debt.personName,
            onDismiss = { repaying = null },
            bottomBar = {
                SkeuoButton("Cancel", { repaying = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Post Repayment", onClick = {
                    val amt = amtText.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    if (amt <= 0.0) return@LiquidGlassButton
                    vm.recordDebtRepayment(debt.id, amt, accId, note)
                    repaying = null
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Outstanding: ${Formatters.formatAmount(rem, sym, fmt)}", style = MaterialTheme.typography.bodyMedium, color = InkPrimary, fontWeight = FontWeight.SemiBold)
                    SkeuoTextField(amtText, { amtText = it }, "Repayment Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Linked account (optional)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { SkeuoChip("No Account", accId == null, { accId = null }) }
                        items(accounts.filter { !it.isArchived }, key = { it.id }) { a ->
                            SkeuoChip(a.name, accId == a.id, { accId = a.id })
                        }
                    }
                    SkeuoTextField(note, { note = it }, "Note")
                }
            }
        }
    }
}

// ---- RECURRING TRANSACTIONS SCREEN ----
@Composable
fun RecurringScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val rules by vm.recurringRules.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat
    val accMap = accounts.associateBy { it.id }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Recurring Rules",
                subtitle = "No silent duplicates • Post when ready",
                onBack = { vm.navigateBackFromMore() },
                trailing = { LiquidGlassButton("Add", icon = Icons.Rounded.Add, height = 40.dp, onClick = { creating = true }) }
            )
        }
        if (rules.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.Repeat,
                    title = "No recurring schedules",
                    message = "Schedule salary, rent, utility bills, subscriptions, or regular transfers.",
                    actionLabel = "Add Schedule",
                    onAction = { creating = true }
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                MilkyCard(cornerRadius = 20.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.title, style = MaterialTheme.typography.titleMedium)
                            Text("${rule.frequency} • Next: ${Formatters.formatDate(rule.nextDueDateMillis)} • ${accMap[rule.accountId]?.name.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        }
                        AmountText(
                            Formatters.formatAmount(rule.amount, sym, fmt, false),
                            color = if (rule.type == TransactionType.INCOME) IncomeGreen else ExpenseRed,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassButton("Post Now", height = 40.dp, enabled = rule.isActive, onClick = { vm.executeRecurringNow(rule) }, modifier = Modifier.weight(1f))
                        SkeuoButton(if (rule.isActive) "Pause" else "Resume", { vm.toggleRecurringRule(rule) }, height = 40.dp, modifier = Modifier.weight(1f))
                        SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete schedule", { vm.deleteRecurringRule(rule) }, tint = ExpenseRed, visualSize = 36.dp)
                    }
                }
            }
        }
    }

    if (creating) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(TransactionType.EXPENSE) }
        var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
        var accId by remember { mutableStateOf(accounts.firstOrNull { !it.isArchived }?.id ?: 0L) }
        var catId by remember { mutableStateOf<Long?>(null) }

        FullScreenModalScreen(
            title = "New Recurring Rule",
            subtitle = "Schedule bills, salary, or regular transfers",
            onDismiss = { creating = false },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val amt = amount.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    if (accId == 0L || title.isBlank()) return@LiquidGlassButton
                    vm.saveRecurringRule(
                        RecurringRuleEntity(
                            title = title.trim(),
                            type = type,
                            amount = amt,
                            accountId = accId,
                            categoryId = catId,
                            frequency = freq,
                            nextDueDateMillis = System.currentTimeMillis()
                        )
                    )
                    creating = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(title, { title = it }, "Title", placeholder = "Apartment Rent / Salary")
                    SkeuoTextField(amount, { amount = it }, "Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Type", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.TRANSFER)) { t ->
                            SkeuoChip(TransactionType.label(t), type == t, { type = t })
                        }
                    }
                    Text("Frequency", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RecurrenceFrequency.all) { f ->
                            SkeuoChip(f.lowercase().replaceFirstChar { it.uppercase() }, freq == f, { freq = f })
                        }
                    }
                    Text("Account", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts.filter { !it.isArchived }, key = { it.id }) { a ->
                            SkeuoChip(a.name, accId == a.id, { accId = a.id })
                        }
                    }
                    if (categories.isNotEmpty() && type != TransactionType.TRANSFER) {
                        Text("Category", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories.filter { !it.isArchived }, key = { it.id }) { c ->
                                SkeuoChip(c.name, catId == c.id, { catId = c.id })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- CONTACTS SCREEN ----
@Composable
fun ContactsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Contacts",
                subtitle = "${contacts.size} saved contact(s)",
                onBack = { vm.navigateBackFromMore() },
                trailing = { LiquidGlassButton("Add", icon = Icons.Rounded.PersonAdd, height = 40.dp, onClick = { creating = true }) }
            )
        }
        if (contacts.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.People,
                    title = "No contacts yet",
                    message = "Save people you lend to or borrow from for quick tracking.",
                    actionLabel = "Add Contact",
                    onAction = { creating = true }
                )
            }
        } else {
            items(contacts, key = { it.id }) { c ->
                MilkyCard(cornerRadius = 18.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            Text(listOf(c.phone, c.email).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No phone/email" }, style = MaterialTheme.typography.bodySmall)
                        }
                        SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete contact", { vm.deleteContact(c) }, tint = ExpenseRed, visualSize = 36.dp)
                    }
                }
            }
        }
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        FullScreenModalScreen(
            title = "Add Contact",
            subtitle = "Link contacts to lending & debt records",
            onDismiss = { creating = false },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    if (name.isNotBlank()) {
                        vm.saveContact(ContactEntity(name = name.trim(), phone = phone.trim(), email = email.trim(), notes = notes.trim()))
                        creating = false
                    }
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, "Full Name")
                    SkeuoTextField(phone, { phone = it }, "Phone")
                    SkeuoTextField(email, { email = it }, "Email")
                    SkeuoTextField(notes, { notes = it }, "Notes")
                }
            }
        }
    }
}
