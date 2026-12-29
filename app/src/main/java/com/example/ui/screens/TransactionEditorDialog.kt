package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.*
import com.example.data.repo.SplitLineInput
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters
import java.util.Locale

@Composable
fun TransactionEditorDialog(
    initialType: String,
    existing: TransactionEntity? = null,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    contacts: List<ContactEntity> = emptyList(),
    events: List<EventEntity> = emptyList(),
    currencySymbol: String,
    isAtmPreset: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, List<SplitLineInput>) -> Unit,
    onCreateQuickAccount: ((String) -> Unit)? = null,
    onCreateQuickPerson: ((String) -> Unit)? = null,
    onSavePeopleAction: ((action: String, amount: Double, accountId: Long, personName: String, contactId: Long?, description: String, dateMillis: Long) -> Unit)? = null,
    onCreateRecurringRule: ((RecurringRuleEntity) -> Unit)? = null
) {
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val initialMode = when {
        existing != null -> existing.type
        isAtmPreset -> TransactionType.TRANSFER
        else -> initialType
    }
    // Modes: EXPENSE, INCOME, TRANSFER, PEOPLE, REFUND, ADJUSTMENT
    var mode by remember { mutableStateOf(initialMode) }
    var peopleAction by remember { mutableStateOf("PAY") } // PAY, RECEIVE, LEND, BORROW
    var selectedContactId by remember { mutableStateOf<Long?>(contacts.firstOrNull()?.id) }
    var newPersonName by remember { mutableStateOf("") }
    var showNewPerson by remember { mutableStateOf(false) }

    var amountText by remember {
        mutableStateOf(
            existing?.amount?.let {
                if (it == 0.0) "" else String.format(Locale.US, "%.2f", it).trimEnd('0').trimEnd('.')
            } ?: ""
        )
    }
    var dateText by remember { mutableStateOf(Formatters.formatDate(existing?.dateMillis ?: System.currentTimeMillis(), "yyyy-MM-dd")) }
    var timeText by remember { mutableStateOf(existing?.timeText?.ifBlank { Formatters.formatTimeNow() } ?: Formatters.formatTimeNow()) }
    var selectedAccountId by remember {
        mutableStateOf(
            existing?.accountId ?: if (isAtmPreset) {
                activeAccounts.firstOrNull { it.type == AccountType.BANK }?.id ?: activeAccounts.firstOrNull()?.id ?: 0L
            } else activeAccounts.firstOrNull()?.id ?: 0L
        )
    }
    var toAccountId by remember {
        mutableStateOf(
            existing?.toAccountId ?: if (isAtmPreset) {
                activeAccounts.firstOrNull { it.type == AccountType.CASH }?.id ?: activeAccounts.getOrNull(1)?.id
            } else activeAccounts.getOrNull(1)?.id ?: activeAccounts.firstOrNull()?.id
        )
    }
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId) }
    var description by remember { mutableStateOf(existing?.description ?: if (isAtmPreset) "ATM Cash Withdrawal" else "") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var tags by remember { mutableStateOf(existing?.tags.orEmpty()) }
    var tagInput by remember { mutableStateOf("") }
    var eventText by remember { mutableStateOf(existing?.event.orEmpty()) }
    var placeText by remember { mutableStateOf(existing?.place.orEmpty()) }
    var subcategoryText by remember { mutableStateOf(existing?.subcategoryName.orEmpty()) }
    var attachmentUri by remember { mutableStateOf(existing?.attachmentUri.orEmpty()) }
    var makeRecurring by remember { mutableStateOf(false) }
    var showDetailsPage by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    // Split transaction mode
    var splitMode by remember { mutableStateOf(false) }
    val splitLines = remember { mutableStateListOf<SplitLineInput>() }
    var newAccName by remember { mutableStateOf("") }
    var showNewAcc by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker for receipt attachment
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attachmentUri = uri.toString()
    }

    val matchingCategories = remember(categories, mode) {
        val catType = if (mode == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { !it.isArchived && it.type == catType && it.parentId == null }
    }
    val selectedSubcategories = remember(categories, selectedCategoryId) {
        if (selectedCategoryId == null) emptyList()
        else categories.filter { !it.isArchived && it.parentId == selectedCategoryId }
    }

    val doFinish: () -> Unit = {
        val amt = amountText.replace(",", "").toDoubleOrNull()
        val dateMs = Formatters.parseFlexibleDate(dateText)
        when {
            selectedAccountId == 0L || activeAccounts.isEmpty() -> errorMsg = "Create or select an account first."
            dateMs == null -> errorMsg = "Enter a valid date (YYYY-MM-DD)."
            amt == null || amt <= 0.0 -> errorMsg = "Enter a valid positive amount."
            mode == "PEOPLE" -> {
                val chosenPerson = contacts.firstOrNull { it.id == selectedContactId }?.name
                if (chosenPerson.isNullOrBlank()) {
                    errorMsg = "Select or add a person first."
                } else if (onSavePeopleAction != null) {
                    onSavePeopleAction(peopleAction, amt, selectedAccountId, chosenPerson, selectedContactId, description.trim(), dateMs)
                    onDismiss()
                }
            }
            mode == TransactionType.TRANSFER && (toAccountId == null || toAccountId == selectedAccountId) ->
                errorMsg = "Select a different destination account."
            else -> {
                val validSplits = if (splitMode) splitLines.filter { it.amount > 0 } else emptyList()
                if (splitMode) {
                    val splitSum = validSplits.sumOf { it.amount }
                    if (validSplits.isEmpty() || kotlin.math.abs(splitSum - amt) > 0.01) {
                        errorMsg = "Split line totals must equal ${String.format(Locale.US, "%.2f", amt)}."
                    } else {
                        val tx = TransactionEntity(
                            id = existing?.id ?: 0L,
                            type = mode,
                            amount = amt,
                            dateMillis = dateMs,
                            timeText = timeText,
                            accountId = selectedAccountId,
                            categoryId = selectedCategoryId,
                            subcategoryName = subcategoryText.trim(),
                            description = description.trim(),
                            notes = notes.trim(),
                            tags = tags.trim(),
                            event = eventText.trim(),
                            place = placeText.trim(),
                            attachmentUri = attachmentUri,
                            transferGroupId = existing?.transferGroupId,
                            sourceVoucherType = existing?.sourceVoucherType.orEmpty(),
                            importBatchId = existing?.importBatchId
                        )
                        onSave(tx, validSplits)
                        onDismiss()
                    }
                } else {
                    val tx = TransactionEntity(
                        id = existing?.id ?: 0L,
                        type = mode,
                        amount = amt,
                        signedSourceAmount = if (mode == TransactionType.ADJUSTMENT) amt else null,
                        dateMillis = dateMs,
                        timeText = timeText,
                        accountId = selectedAccountId,
                        toAccountId = if (mode == TransactionType.TRANSFER) toAccountId else null,
                        categoryId = if (mode == TransactionType.TRANSFER) null else selectedCategoryId,
                        subcategoryName = subcategoryText.trim(),
                        description = description.trim(),
                        notes = notes.trim(),
                        tags = tags.trim(),
                        event = eventText.trim(),
                        place = placeText.trim(),
                        attachmentUri = attachmentUri,
                        transferGroupId = existing?.transferGroupId,
                        sourceVoucherType = existing?.sourceVoucherType.orEmpty(),
                        importBatchId = existing?.importBatchId
                    )
                    if (makeRecurring && existing == null && onCreateRecurringRule != null) {
                        onCreateRecurringRule(
                            RecurringRuleEntity(
                                title = description.ifBlank { matchingCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: TransactionType.label(mode) },
                                type = mode,
                                amount = amt,
                                accountId = selectedAccountId,
                                toAccountId = if (mode == TransactionType.TRANSFER) toAccountId else null,
                                categoryId = if (mode == TransactionType.TRANSFER) null else selectedCategoryId,
                                nextDueDateMillis = dateMs + 86_400_000L * 30,
                                description = description.trim()
                            )
                        )
                    }
                    onSave(tx, emptyList())
                    onDismiss()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        MilkyCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .heightIn(max = 760.dp),
            cornerRadius = 26.dp,
            elevation = 18.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showDetailsPage) {
                        SkeuoIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = { showDetailsPage = false },
                            visualSize = 40.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = when {
                            showDetailsPage -> "Detail"
                            existing != null -> "Edit Transaction"
                            isAtmPreset -> "ATM Withdrawal"
                            else -> "Add Transaction"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                SkeuoIconButton(icon = Icons.Rounded.Close, contentDescription = "Close", onClick = onDismiss)
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!showDetailsPage) {
                // 4-Way Selector: Expense | Income | Transfer | People (PDF p.13, 15, 17, 18)
                val tabs = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER, "PEOPLE")
                val tabLabels = listOf("Expense", "Income", "Transfer", "People")
                val selectedIdx = tabs.indexOf(mode).coerceAtLeast(0)
                GooeySegmentedMenu(
                    options = tabLabels,
                    selectedIndex = selectedIdx,
                    onSelect = { idx ->
                        mode = tabs[idx]
                        selectedCategoryId = null
                        errorMsg = ""
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Centered Large Amount Card + Calculator icon helper (PDF p.13)
                MilkyCard(cornerRadius = 20.dp, elevation = 8.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            currencySymbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = when (mode) {
                                TransactionType.INCOME -> IncomeGreen
                                TransactionType.EXPENSE -> ExpenseRed
                                else -> GlassPurpleCore
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SkeuoTextField(
                            value = amountText,
                            onValueChange = { amountText = it; errorMsg = "" },
                            label = "",
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("tx_amount_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        SkeuoIconButton(
                            icon = Icons.Rounded.Calculate,
                            contentDescription = "Open calculator",
                            onClick = { showCalculator = true },
                            tint = GlassPurpleCore,
                            modifier = Modifier.testTag("tx_calculator_button")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).testTag("editor_scroll_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // PEOPLE TAB: Radio Pills Pay | Receive | Lend | Borrow (PDF p.18-19)
                    if (mode == "PEOPLE") {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("PAY" to "Pay", "RECEIVE" to "Receive", "LEND" to "Lend", "BORROW" to "Borrow").forEach { (k, lbl) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { peopleAction = k }
                                            .padding(horizontal = 2.dp, vertical = 4.dp)
                                    ) {
                                        RadioButton(selected = peopleAction == k, onClick = { peopleAction = k })
                                        Text(lbl, style = MaterialTheme.typography.labelMedium, fontWeight = if (peopleAction == k) FontWeight.Bold else FontWeight.Normal, color = InkPrimary)
                                    }
                                }
                            }
                        }
                    }

                    // 4-Column Circular Category Grid for Expense / Income (PDF p.13, 15, 16)
                    if (mode == TransactionType.EXPENSE || mode == TransactionType.INCOME || mode == TransactionType.REFUND) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Select Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                                if (existing == null) {
                                    TextButton(onClick = {
                                        splitMode = !splitMode
                                        if (splitMode && splitLines.isEmpty()) {
                                            val total = amountText.toDoubleOrNull() ?: 0.0
                                            splitLines.add(SplitLineInput(matchingCategories.firstOrNull()?.id, total / 2.0, ""))
                                            splitLines.add(SplitLineInput(matchingCategories.getOrNull(1)?.id, total / 2.0, ""))
                                        }
                                    }) {
                                        Text(if (splitMode) "Single" else "Split", color = GlassPurpleCore, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (!splitMode) {
                                LazyHorizontalGrid(
                                    rows = GridCells.Fixed(3),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(252.dp)
                                        .testTag("category_horizontal_grid"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                                ) {
                                    gridItems(matchingCategories, key = { it.id }) { cat ->
                                        val isSel = selectedCategoryId == cat.id
                                        val glyphColor = CategoryIcons.colorFromHex(cat.colorHex)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .width(78.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isSel) Color.White else Color.Transparent)
                                                .border(
                                                    width = if (isSel) 1.5.dp else 0.dp,
                                                    color = if (isSel) GlassPurpleCore.copy(alpha = 0.55f) else Color.Transparent,
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .clickable { selectedCategoryId = cat.id }
                                                .padding(vertical = 5.dp, horizontal = 3.dp)
                                        ) {
                                            LiquidOrbIcon(
                                                icon = CategoryIcons.iconFor(cat.iconKey),
                                                lightColor = glyphColor,
                                                coreColor = glyphColor,
                                                deepColor = glyphColor,
                                                size = 42.dp,
                                                iconSize = 20.dp
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                cat.name,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    shadow = raisedTextShadow(if (isSel) 2.8f else 1.9f)
                                                ),
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) GlassPurpleCore else InkPrimary,
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 10.sp,
                                                lineHeight = 12.sp
                                            )
                                        }
                                    }
                                }
                                if (selectedSubcategories.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Subcategory (optional)", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(selectedSubcategories, key = { it.id }) { sub ->
                                            SkeuoChip(
                                                label = sub.name,
                                                selected = subcategoryText.equals(sub.name, ignoreCase = true),
                                                onClick = {
                                                    subcategoryText = if (subcategoryText.equals(sub.name, ignoreCase = true)) "" else sub.name
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    splitLines.forEachIndexed { idx, line ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(SoftWell)
                                                .border(1.dp, PearlBorderSubtle, RoundedCornerShape(14.dp))
                                                .padding(8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    matchingCategories.firstOrNull { it.id == line.categoryId }?.name ?: "Select category",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.clickable {
                                                        val curIdx = matchingCategories.indexOfFirst { it.id == line.categoryId }
                                                        val next = matchingCategories.getOrNull((curIdx + 1) % matchingCategories.size.coerceAtLeast(1))
                                                        splitLines[idx] = line.copy(categoryId = next?.id)
                                                    }
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                SkeuoTextField(
                                                    value = if (line.amount == 0.0) "" else line.amount.toString(),
                                                    onValueChange = { txt -> splitLines[idx] = line.copy(amount = txt.toDoubleOrNull() ?: 0.0) },
                                                    label = "",
                                                    placeholder = "Amount",
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                                )
                                            }
                                            if (splitLines.size > 2) {
                                                SkeuoIconButton(Icons.Rounded.DeleteOutline, "Remove", { splitLines.removeAt(idx) }, tint = ExpenseRed)
                                            }
                                        }
                                    }
                                    TextButton(onClick = { splitLines.add(SplitLineInput(matchingCategories.firstOrNull()?.id, 0.0, "")) }) {
                                        Text("+ Add Split Line", color = GlassPurpleCore)
                                    }
                                }
                            }
                        }
                    }

                    // Select Account / Pay From (PDF p.13, 17, 18)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (mode == TransactionType.TRANSFER || mode == "PEOPLE") "Pay From" else "Select Account",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary
                            )
                            if (onCreateQuickAccount != null) {
                                TextButton(onClick = { showNewAcc = !showNewAcc }) {
                                    Text("+ Add Account", color = GlassPurpleCore, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (showNewAcc && onCreateQuickAccount != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                SkeuoTextField(newAccName, { newAccName = it }, "", placeholder = "Account name", modifier = Modifier.weight(1f))
                                LiquidGlassButton("Add", onClick = {
                                    if (newAccName.isNotBlank()) {
                                        onCreateQuickAccount(newAccName.trim())
                                        newAccName = ""
                                        showNewAcc = false
                                    }
                                })
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(158.dp)
                                .testTag("account_horizontal_grid"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            gridItems(activeAccounts, key = { it.id }) { acc ->
                                val isSel = selectedAccountId == acc.id
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .width(82.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSel) Color.White else Color.Transparent)
                                        .border(if (isSel) 1.5.dp else 0.dp, if (isSel) GlassPurpleCore else Color.Transparent, RoundedCornerShape(14.dp))
                                        .clickable { selectedAccountId = acc.id }
                                        .padding(vertical = 5.dp, horizontal = 3.dp)
                                ) {
                                    LiquidOrbIcon(
                                        icon = when (acc.type) {
                                            AccountType.BANK -> Icons.Rounded.AccountBalance
                                            AccountType.MOBILE_WALLET -> Icons.Rounded.PhoneAndroid
                                            AccountType.SAVINGS -> Icons.Rounded.Diamond
                                            else -> Icons.Rounded.AccountBalanceWallet
                                        },
                                        lightColor = OrbBlueCore,
                                        coreColor = if (isSel) GlassPurpleCore else OrbBlueCore,
                                        deepColor = OrbBlueDeep,
                                        size = 42.dp,
                                        iconSize = 20.dp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        acc.name,
                                        style = MaterialTheme.typography.labelSmall.copy(shadow = raisedTextShadow(if (isSel) 2.8f else 1.8f)),
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) GlassPurpleDeep else InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Transfer Pay To (Accounts) — 2-row horizontal scroll
                    if (mode == TransactionType.TRANSFER && activeAccounts.size > 1) {
                        item {
                            Text("Pay To", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyHorizontalGrid(
                                rows = GridCells.Fixed(2),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(158.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                gridItems(activeAccounts.filter { it.id != selectedAccountId }, key = { it.id }) { acc ->
                                    val isSel = toAccountId == acc.id
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .width(82.dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) Color.White else Color.Transparent)
                                            .border(if (isSel) 1.5.dp else 0.dp, if (isSel) IncomeGreen else Color.Transparent, RoundedCornerShape(14.dp))
                                            .clickable { toAccountId = acc.id }
                                            .padding(vertical = 5.dp, horizontal = 3.dp)
                                    ) {
                                        LiquidOrbIcon(
                                            icon = if (acc.type == AccountType.CASH) Icons.Rounded.Payments else Icons.Rounded.AccountBalance,
                                            lightColor = IncomeGreen,
                                            coreColor = if (isSel) IncomeGreen else OrbBlueCore,
                                            deepColor = IncomeGreen,
                                            size = 42.dp,
                                            iconSize = 20.dp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            acc.name,
                                            style = MaterialTheme.typography.labelSmall.copy(shadow = raisedTextShadow(if (isSel) 2.8f else 1.8f)),
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) IncomeGreen else InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // People Pay To (Contacts)
                    if (mode == "PEOPLE") {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Pay To (Person)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                                if (onCreateQuickPerson != null) {
                                    TextButton(onClick = { showNewPerson = !showNewPerson }) {
                                        Text("+ Add Person", color = GlassPurpleCore, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            if (showNewPerson && onCreateQuickPerson != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SkeuoTextField(newPersonName, { newPersonName = it }, "", placeholder = "Person name", modifier = Modifier.weight(1f))
                                    LiquidGlassButton("Add", onClick = {
                                        if (newPersonName.isNotBlank()) {
                                            onCreateQuickPerson(newPersonName.trim())
                                            newPersonName = ""
                                            showNewPerson = false
                                        }
                                    })
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (contacts.isEmpty()) {
                                Text("No people yet. Tap '+ Add Person' above to add one.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(contacts, key = { it.id }) { person ->
                                        val isSel = selectedContactId == person.id
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(72.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(if (isSel) 1.5.dp else 0.dp, if (isSel) GlassPurpleCore else Color.Transparent, RoundedCornerShape(14.dp))
                                                .clickable { selectedContactId = person.id }
                                                .padding(vertical = 6.dp, horizontal = 2.dp)
                                        ) {
                                            LiquidOrbIcon(Icons.Rounded.Person, OrbPurpleCore, if (isSel) GlassPurpleCore else OrbBlueCore, OrbPurpleDeep, size = 42.dp, iconSize = 20.dp)
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(person.name, style = MaterialTheme.typography.labelSmall, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Description inline quick field (also reachable via ADD DETAILS)
                    item {
                        SkeuoTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Description (optional)",
                            placeholder = "Note or merchant",
                            leadingIcon = Icons.Rounded.Description,
                            modifier = Modifier.testTag("tx_description_input")
                        )
                    }

                    if (errorMsg.isNotEmpty()) {
                        item { Text(errorMsg, color = ExpenseRed, style = MaterialTheme.typography.bodySmall) }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Action Row: ADD DETAILS + FINISH (PDF p.13)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeuoButton(
                        text = "ADD DETAILS",
                        onClick = { showDetailsPage = true },
                        modifier = Modifier.weight(1f).testTag("tx_add_details_button")
                    )
                    LiquidGlassButton(
                        text = "FINISH",
                        icon = Icons.Rounded.Check,
                        onClick = doFinish,
                        modifier = Modifier.weight(1f).testTag("tx_save_button")
                    )
                }
            } else {
                // DETAIL PAGE (PDF p.14)
                val catName = matchingCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: TransactionType.label(mode)
                val accName = activeAccounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Account"
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        MilkyCard(cornerRadius = 18.dp, elevation = 6.dp, contentPadding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(catName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    Text(accName, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Text(
                                    "$currencySymbol ${if (mode == TransactionType.EXPENSE) "-" else ""}${amountText.ifBlank { "0" }}",
                                    fontFamily = NumericFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (mode == TransactionType.EXPENSE) ExpenseRed else IncomeGreen
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SkeuoTextField(dateText, { dateText = it }, "Date (YYYY-MM-DD)", leadingIcon = Icons.Rounded.CalendarMonth, modifier = Modifier.weight(1.2f))
                            SkeuoTextField(timeText, { timeText = it }, "Time", modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        SkeuoTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Add Description",
                            leadingIcon = Icons.Rounded.Edit,
                            modifier = Modifier.testTag("tx_description_input")
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SkeuoTextField(tagInput, { tagInput = it }, "Add Tag", leadingIcon = Icons.Rounded.Label, modifier = Modifier.weight(1f))
                            SkeuoIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Add tag",
                                tint = GlassPurpleCore,
                                onClick = {
                                    val t = tagInput.trim()
                                    if (t.isNotEmpty()) {
                                        tags = if (tags.isBlank()) t else "$tags, $t"
                                        tagInput = ""
                                    }
                                }
                            )
                        }
                        if (tags.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tags: $tags", style = MaterialTheme.typography.labelSmall, color = GlassPurpleCore)
                        }
                    }
                    item {
                        SkeuoTextField(placeText, { placeText = it }, "Enter Location", leadingIcon = Icons.Rounded.LocationOn)
                    }
                    item {
                        MilkyCard(
                            cornerRadius = 16.dp,
                            elevation = 4.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Receipt, contentDescription = null, tint = GlassPurpleCore)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    if (attachmentUri.isBlank()) "Attach Receipt (Photo Picker)" else "Receipt Attached",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (attachmentUri.isBlank()) InkPrimary else IncomeGreen,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (attachmentUri.isNotBlank()) {
                                    IconButton(onClick = { attachmentUri = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove receipt", tint = ExpenseRed)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text("Link to an Event", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        if (events.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(events, key = { it.id }) { ev ->
                                    SkeuoChip(ev.name, eventText == ev.name, { eventText = if (eventText == ev.name) "" else ev.name })
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        SkeuoTextField(eventText, { eventText = it }, "Event Name (optional)", leadingIcon = Icons.Rounded.Star)
                    }
                    if (existing == null && mode != "PEOPLE") {
                        item {
                            MilkyCard(cornerRadius = 16.dp, elevation = 4.dp, contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = GlassPurpleCore)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Set Recurring Transaction (Monthly)", style = MaterialTheme.typography.bodyMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                                    Switch(checked = makeRecurring, onCheckedChange = { makeRecurring = it })
                                }
                            }
                        }
                    }
                    item {
                        SkeuoTextField(notes, { notes = it }, "Additional Notes", singleLine = false)
                    }
                    if (errorMsg.isNotEmpty()) {
                        item { Text(errorMsg, color = ExpenseRed, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassButton(
                    text = "FINISH",
                    icon = Icons.Rounded.Check,
                    onClick = doFinish,
                    modifier = Modifier.fillMaxWidth().testTag("tx_save_button")
                )
            }
        }
    }

    if (showCalculator) {
        InlineAmountCalculatorDialog(
            initialValue = amountText,
            onDismiss = { showCalculator = false },
            onApply = { result ->
                amountText = result
                showCalculator = false
            }
        )
    }
}

@Composable
private fun InlineAmountCalculatorDialog(
    initialValue: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var expr by remember { mutableStateOf(initialValue.ifBlank { "0" }) }
    val keys = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "-"),
        listOf("C", "0", ".", "+")
    )

    fun evaluate(input: String): String {
        return try {
            val tokens = input.replace("×", "*").replace("÷", "/")
                .replace(Regex("([+\\-*/])"), " $1 ").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return "0"
            var acc = tokens[0].toDoubleOrNull() ?: return "0"
            var i = 1
            while (i + 1 < tokens.size) {
                val op = tokens[i]
                val rhs = tokens[i + 1].toDoubleOrNull() ?: break
                acc = when (op) {
                    "+" -> acc + rhs
                    "-" -> acc - rhs
                    "*" -> acc * rhs
                    "/" -> if (rhs != 0.0) acc / rhs else acc
                    else -> acc
                }
                i += 2
            }
            if (acc % 1.0 == 0.0) acc.toLong().toString() else String.format(Locale.US, "%.2f", acc).trimEnd('0').trimEnd('.')
        } catch (_: Exception) {
            "0"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        title = { Text("Amount Calculator", fontWeight = FontWeight.Bold, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF6F8FC))
                        .border(1.dp, Color(0xFFDCE2EE), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        expr,
                        fontFamily = NumericFontFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                keys.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            val isOp = k in listOf("÷", "×", "-", "+", "C")
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .shadow(4.dp, RoundedCornerShape(14.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF2F5FA))))
                                    .border(1.dp, Color.White, RoundedCornerShape(14.dp))
                                    .clickable {
                                        expr = when (k) {
                                            "C" -> "0"
                                            else -> if (expr == "0" && k !in listOf(".", "+", "-", "×", "÷")) k else expr + k
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    k,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = if (isOp) GlassPurpleCore else InkPrimary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            LiquidGlassButton("= Use", onClick = { onApply(evaluate(expr)) })
        },
        dismissButton = {
            SkeuoButton("Cancel", onDismiss)
        }
    )
}
