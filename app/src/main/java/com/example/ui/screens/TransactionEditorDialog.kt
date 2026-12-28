package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.*
import com.example.data.repo.SplitLineInput
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun TransactionEditorDialog(
    initialType: String,
    existing: TransactionEntity? = null,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity, List<SplitLineInput>) -> Unit,
    onCreateQuickAccount: ((String) -> Unit)? = null
) {
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var amountText by remember { mutableStateOf(existing?.amount?.let { if (it == 0.0) "" else String.format("%.2f", it).trimEnd('0').trimEnd('.') } ?: "") }
    var dateText by remember { mutableStateOf(Formatters.formatDate(existing?.dateMillis ?: System.currentTimeMillis(), "yyyy-MM-dd")) }
    var timeText by remember { mutableStateOf(existing?.timeText?.ifBlank { Formatters.formatTimeNow() } ?: Formatters.formatTimeNow()) }
    var selectedAccountId by remember { mutableStateOf(existing?.accountId ?: activeAccounts.firstOrNull()?.id ?: 0L) }
    var toAccountId by remember { mutableStateOf(existing?.toAccountId ?: activeAccounts.getOrNull(1)?.id ?: activeAccounts.firstOrNull()?.id) }
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var tags by remember { mutableStateOf(existing?.tags.orEmpty()) }
    var eventText by remember { mutableStateOf(existing?.event.orEmpty()) }
    var placeText by remember { mutableStateOf(existing?.place.orEmpty()) }
    var subcategoryText by remember { mutableStateOf(existing?.subcategoryName.orEmpty()) }

    // Split transaction mode
    var splitMode by remember { mutableStateOf(false) }
    val splitLines = remember { mutableStateListOf<SplitLineInput>() }
    var newAccName by remember { mutableStateOf("") }
    var showNewAcc by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    val matchingCategories = remember(categories, type) {
        val catType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { !it.isArchived && it.type == catType }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        MilkyCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 720.dp),
            cornerRadius = 26.dp,
            elevation = 18.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Record Transaction" else "Edit Transaction",
                    style = MaterialTheme.typography.headlineSmall
                )
                SkeuoIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Transaction type selector
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TransactionType.all) { t ->
                            SkeuoChip(
                                label = TransactionType.label(t),
                                selected = type == t,
                                onClick = {
                                    type = t
                                    selectedCategoryId = null
                                }
                            )
                        }
                    }
                }

                // Amount input
                item {
                    SkeuoTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = "" },
                        label = "Amount ($currencySymbol)",
                        placeholder = "0.00",
                        leadingIcon = Icons.Rounded.AttachMoney,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.testTag("tx_amount_input")
                    )
                }

                // Account Selector
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (type == TransactionType.TRANSFER) "From Account" else "Account",
                            style = MaterialTheme.typography.labelMedium
                        )
                        if (onCreateQuickAccount != null) {
                            TextButton(onClick = { showNewAcc = !showNewAcc }) {
                                Text("+ New Account", color = GlassPurpleCore, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (showNewAcc && onCreateQuickAccount != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SkeuoTextField(newAccName, { newAccName = it }, "", placeholder = "Account name", modifier = Modifier.weight(1f))
                            LiquidGlassButton("Add", onClick = {
                                if (newAccName.isNotBlank()) {
                                    onCreateQuickAccount(newAccName.trim())
                                    newAccName = ""
                                    showNewAcc = false
                                }
                            })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (activeAccounts.isEmpty()) {
                        Text("No account yet. Tap '+ New Account' above to create one.", color = WarningAmber, style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activeAccounts, key = { it.id }) { acc ->
                                SkeuoChip(
                                    label = acc.name,
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id }
                                )
                            }
                        }
                    }
                }

                // Destination account for Transfer
                if (type == TransactionType.TRANSFER && activeAccounts.size > 1) {
                    item {
                        Text("To Account", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activeAccounts.filter { it.id != selectedAccountId }, key = { it.id }) { acc ->
                                SkeuoChip(
                                    label = acc.name,
                                    selected = toAccountId == acc.id,
                                    onClick = { toAccountId = acc.id }
                                )
                            }
                        }
                    }
                }

                // Category selector (hidden for transfer)
                if (type != TransactionType.TRANSFER && type != TransactionType.ADJUSTMENT) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Category", style = MaterialTheme.typography.labelMedium)
                            if (existing == null) {
                                TextButton(onClick = {
                                    splitMode = !splitMode
                                    if (splitMode && splitLines.isEmpty()) {
                                        val total = amountText.toDoubleOrNull() ?: 0.0
                                        splitLines.add(SplitLineInput(matchingCategories.firstOrNull()?.id, total / 2.0, ""))
                                        splitLines.add(SplitLineInput(matchingCategories.getOrNull(1)?.id, total / 2.0, ""))
                                    }
                                }) {
                                    Text(
                                        if (splitMode) "Single Category" else "Split Categories",
                                        color = GlassPurpleCore,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        if (!splitMode) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(matchingCategories, key = { it.id }) { cat ->
                                    SkeuoChip(
                                        label = cat.name,
                                        selected = selectedCategoryId == cat.id,
                                        onClick = { selectedCategoryId = cat.id }
                                    )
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
                                                onValueChange = { txt ->
                                                    splitLines[idx] = line.copy(amount = txt.toDoubleOrNull() ?: 0.0)
                                                },
                                                label = "",
                                                placeholder = "Amount",
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                            )
                                        }
                                        if (splitLines.size > 2) {
                                            SkeuoIconButton(
                                                icon = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove split line",
                                                onClick = { splitLines.removeAt(idx) },
                                                tint = ExpenseRed
                                            )
                                        }
                                    }
                                }
                                TextButton(onClick = {
                                    splitLines.add(SplitLineInput(matchingCategories.firstOrNull()?.id, 0.0, ""))
                                }) {
                                    Text("+ Add Split Line", color = GlassPurpleCore)
                                }
                            }
                        }
                    }
                }

                // Date & Time
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SkeuoTextField(dateText, { dateText = it }, "Date (YYYY-MM-DD)", modifier = Modifier.weight(1.2f))
                        SkeuoTextField(timeText, { timeText = it }, "Time", modifier = Modifier.weight(1f))
                    }
                }

                // Description & Notes
                item {
                    SkeuoTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        placeholder = "e.g., Monthly groceries, Salary deposit",
                        leadingIcon = Icons.Rounded.Description,
                        modifier = Modifier.testTag("tx_description_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SkeuoTextField(tags, { tags = it }, "Tags", placeholder = "food, family", modifier = Modifier.weight(1f))
                        SkeuoTextField(placeText, { placeText = it }, "Place / Location", placeholder = "Lahore", modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SkeuoTextField(eventText, { eventText = it }, "Event", placeholder = "Eid, Travel", modifier = Modifier.weight(1f))
                        SkeuoTextField(subcategoryText, { subcategoryText = it }, "Subcategory", placeholder = "Optional", modifier = Modifier.weight(1f))
                    }
                }
                item {
                    SkeuoTextField(notes, { notes = it }, "Notes", placeholder = "Additional notes...", singleLine = false)
                }

                if (errorMsg.isNotEmpty()) {
                    item { Text(errorMsg, color = ExpenseRed, style = MaterialTheme.typography.bodySmall) }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SkeuoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
                LiquidGlassButton(
                    text = if (existing == null) "Save" else "Update",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        val amt = amountText.replace(",", "").toDoubleOrNull()
                        val dateMs = Formatters.parseFlexibleDate(dateText)
                        if (selectedAccountId == 0L || activeAccounts.isEmpty()) {
                            errorMsg = "Create or select an account first."
                            return@LiquidGlassButton
                        }
                        if (dateMs == null) {
                            errorMsg = "Enter a valid date (YYYY-MM-DD)."
                            return@LiquidGlassButton
                        }
                        if (amt == null || amt <= 0.0) {
                            errorMsg = "Enter a valid positive amount."
                            return@LiquidGlassButton
                        }
                        if (type == TransactionType.TRANSFER && (toAccountId == null || toAccountId == selectedAccountId)) {
                            errorMsg = "Select a different destination account."
                            return@LiquidGlassButton
                        }
                        val validSplits = if (splitMode) splitLines.filter { it.amount > 0 } else emptyList()
                        if (splitMode) {
                            val splitSum = validSplits.sumOf { it.amount }
                            if (validSplits.isEmpty() || kotlin.math.abs(splitSum - amt) > 0.01) {
                                errorMsg = "Split line totals must equal ${String.format(java.util.Locale.US, "%.2f", amt)}."
                                return@LiquidGlassButton
                            }
                        }
                        val tx = TransactionEntity(
                            id = existing?.id ?: 0L,
                            type = type,
                            amount = amt,
                            signedSourceAmount = if (type == TransactionType.ADJUSTMENT) amt else null,
                            dateMillis = dateMs,
                            timeText = timeText,
                            accountId = selectedAccountId,
                            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                            categoryId = if (type == TransactionType.TRANSFER) null else selectedCategoryId,
                            subcategoryName = subcategoryText.trim(),
                            description = description.trim(),
                            notes = notes.trim(),
                            tags = tags.trim(),
                            event = eventText.trim(),
                            place = placeText.trim(),
                            transferGroupId = existing?.transferGroupId,
                            sourceVoucherType = existing?.sourceVoucherType.orEmpty(),
                            importBatchId = existing?.importBatchId
                        )
                        onSave(tx, validSplits)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.4f).testTag("tx_save_button")
                )
            }
        }
    }
}
