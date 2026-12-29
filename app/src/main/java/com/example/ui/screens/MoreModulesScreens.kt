package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.viewmodel.MoreRoute
import com.example.util.Formatters

@Composable
fun MoreHubScreen(
    vm: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val moreItems = listOf(
        Triple(MoreRoute.CATEGORIES, Icons.Rounded.Category, "Income & expense taxonomy"),
        Triple(MoreRoute.BUDGETS, Icons.Rounded.PieChart, "Spending limits & alerts"),
        Triple(MoreRoute.GOALS, Icons.Rounded.Diamond, "Track targets & contributions"),
        Triple(MoreRoute.DEBTS, Icons.Rounded.Handshake, "Borrowed & lent balances"),
        Triple(MoreRoute.RECURRING, Icons.Rounded.Repeat, "Scheduled bills & salary"),
        Triple(MoreRoute.CONTACTS, Icons.Rounded.People, "People linked to debts"),
        Triple(MoreRoute.REMINDERS, Icons.Rounded.Alarm, "Monthly calendar & bill alerts"),
        Triple(MoreRoute.EVENTS, Icons.Rounded.Event, "Trips, weddings & projects"),
        Triple(MoreRoute.INVESTMENTS, Icons.Rounded.TrendingUp, "Stocks, gold & portfolio P/L"),
        Triple(MoreRoute.TRAVEL_MODE, Icons.Rounded.FlightTakeoff, "Foreign currency & FX rate"),
        Triple(MoreRoute.NOTIFICATIONS, Icons.Rounded.Notifications, "Upcoming bills & budget alerts"),
        Triple(MoreRoute.MIGRATION, Icons.Rounded.UploadFile, "Hysab Kytab XLSX/CSV import"),
        Triple(MoreRoute.BACKUP, Icons.Rounded.Security, "JSON, encrypted & CSV backup"),
        Triple(MoreRoute.SETTINGS, Icons.Rounded.Settings, "PKR currency, lock & demo"),
        Triple(MoreRoute.ABOUT, Icons.Rounded.Info, "App guide, share & privacy")
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("More Modules", style = MaterialTheme.typography.headlineSmall)
                Text("Accounting tools, migration, backup & preferences", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(moreItems) { (route, icon, desc) ->
            MilkyCard(
                cornerRadius = 20.dp,
                onClick = { vm.navigateMore(route) },
                modifier = Modifier.testTag("more_${route.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val orbCols = if (route == MoreRoute.MIGRATION || route == MoreRoute.BACKUP) {
                        Triple(OrbPurpleLight, OrbPurpleCore, OrbPurpleDeep)
                    } else {
                        Triple(OrbBlueLight, OrbBlueCore, OrbBlueDeep)
                    }
                    LiquidOrbIcon(
                        icon = icon,
                        lightColor = orbCols.first,
                        coreColor = orbCols.second,
                        deepColor = orbCols.third,
                        size = 44.dp,
                        iconSize = 21.dp,
                        isCircle = false,
                        contentDescription = route.title
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(route.title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted)
                }
            }
        }
    }
}

@Composable
fun SubScreenHeader(title: String, subtitle: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeuoIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.testTag("subscreen_back_button")
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        if (trailing != null) trailing()
    }
}

// ---- CATEGORIES SCREEN ----
@Composable
fun CategoriesScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val categories by vm.categories.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var selectedType by remember { mutableStateOf(CategoryType.EXPENSE) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var creatingParent by remember { mutableStateOf<CategoryEntity?>(null) }
    val expandedIds = remember { mutableStateListOf<Long>() }

    val topLevel = remember(categories, selectedType) {
        categories.filter { it.type == selectedType && it.parentId == null }
    }
    val subByParent = remember(categories, selectedType) {
        categories.filter { it.type == selectedType && it.parentId != null }.groupBy { it.parentId }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Manage Categories",
                subtitle = "${topLevel.size} ${selectedType.lowercase()} categories • ${categories.count { it.type == selectedType && it.parentId != null }} subcategories",
                onBack = { vm.navigateBackFromMore() },
                trailing = {
                    LiquidGlassButton("Add", icon = Icons.Rounded.Add, height = 40.dp, onClick = { creatingParent = null; creating = true })
                }
            )
        }
        item {
            GooeySegmentedMenu(
                options = listOf("Expense", "Income"),
                selectedIndex = if (selectedType == CategoryType.EXPENSE) 0 else 1,
                onSelect = { idx -> selectedType = if (idx == 0) CategoryType.EXPENSE else CategoryType.INCOME }
            )
        }
        items(topLevel, key = { it.id }) { cat ->
            val children = subByParent[cat.id].orEmpty()
            val isExpanded = expandedIds.contains(cat.id)
            val spent = transactions.filter {
                it.categoryId == cat.id &&
                    it.type != TransactionType.TRANSFER &&
                    it.type != TransactionType.ADJUSTMENT &&
                    ((cat.type == CategoryType.INCOME && it.type == TransactionType.INCOME) ||
                        (cat.type == CategoryType.EXPENSE && (it.type == TransactionType.EXPENSE || it.type == TransactionType.REFUND)))
            }.sumOf { if (it.type == TransactionType.REFUND) -it.amount else it.amount }.coerceAtLeast(0.0)
            val accent = CategoryIcons.colorFromHex(cat.colorHex)
            MilkyCard(
                cornerRadius = 18.dp,
                onClick = {
                    if (isExpanded) expandedIds.remove(cat.id) else expandedIds.add(cat.id)
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val orbLight = if (cat.type == CategoryType.INCOME) OrbPurpleLight else OrbBlueLight
                    val orbCore = if (cat.type == CategoryType.INCOME) OrbPurpleCore else OrbBlueCore
                    val orbDeep = if (cat.type == CategoryType.INCOME) OrbPurpleDeep else OrbBlueDeep
                    LiquidOrbIcon(
                        icon = CategoryIcons.iconFor(cat.iconKey),
                        lightColor = orbLight,
                        coreColor = orbCore,
                        deepColor = orbDeep,
                        size = 40.dp,
                        iconSize = 20.dp,
                        contentDescription = cat.name
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                            if (cat.isArchived) SkeuoBadge("Hidden", InkMuted, SoftWell)
                        }
                        Text(
                            buildString {
                                if (children.isNotEmpty()) append("${children.size} subcategories")
                                else append("Tap to add subcategories")
                                if (spent > 0) append(" • ${Formatters.formatCompactAmount(spent, settings.currencySymbol)}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Expand subcategories",
                        tint = InkMuted
                    )
                    IconButton(
                        onClick = { vm.toggleArchiveCategory(cat) },
                        modifier = Modifier.testTag("cat_eye_${cat.id}")
                    ) {
                        Icon(
                            imageVector = if (cat.isArchived) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (cat.isArchived) "Show category" else "Hide category",
                            tint = if (cat.isArchived) InkMuted else GlassPurpleCore
                        )
                    }
                }

                if (isExpanded) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = PearlBorderSubtle)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (children.isEmpty()) {
                        Text(
                            "No subcategories yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            children.forEach { sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF6F8FC))
                                        .border(1.dp, Color(0xFFE3E8F2), RoundedCornerShape(12.dp))
                                        .clickable { editing = sub }
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.SubdirectoryArrowRight,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        sub.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (sub.isArchived) InkMuted else InkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { vm.toggleArchiveCategory(sub) },
                                        modifier = Modifier.testTag("cat_eye_${sub.id}")
                                    ) {
                                        Icon(
                                            if (sub.isArchived) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (sub.isArchived) "Show subcategory" else "Hide subcategory",
                                            tint = if (sub.isArchived) InkMuted else accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeuoButton(
                            text = "+ Subcategory",
                            tint = GlassPurpleCore,
                            height = 38.dp,
                            onClick = {
                                creatingParent = cat
                                creating = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SkeuoButton(
                            text = "Edit",
                            tint = InkSecondary,
                            height = 38.dp,
                            onClick = { editing = cat },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            LiquidGlassButton(
                text = "ADD CATEGORY",
                icon = Icons.Rounded.Add,
                onClick = { creatingParent = null; creating = true },
                modifier = Modifier.fillMaxWidth().testTag("add_category_bottom_button")
            )
        }
    }

    if (creating || editing != null) {
        var name by remember(editing, creatingParent) { mutableStateOf(editing?.name.orEmpty()) }
        var iconKey by remember(editing, creatingParent) { mutableStateOf(editing?.iconKey ?: creatingParent?.iconKey ?: "category") }
        var colorHex by remember(editing, creatingParent) { mutableStateOf(editing?.colorHex ?: creatingParent?.colorHex ?: "#5E569E") }
        var budgetTxt by remember(editing) { mutableStateOf(editing?.monthlyBudget?.let { if (it == 0.0) "" else it.toString() } ?: "") }

        FullScreenModalScreen(
            title = when {
                editing != null -> "Edit ${if (editing!!.parentId != null) "Subcategory" else "Category"}"
                creatingParent != null -> "New Subcategory"
                else -> "New Category"
            },
            subtitle = creatingParent?.let { "Inside ${it.name}" },
            onDismiss = { creating = false; editing = null; creatingParent = null },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false; editing = null; creatingParent = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    if (name.isNotBlank()) {
                        vm.saveCategory(
                            CategoryEntity(
                                id = editing?.id ?: 0L,
                                name = name.trim(),
                                parentId = editing?.parentId ?: creatingParent?.id,
                                type = editing?.type ?: creatingParent?.type ?: selectedType,
                                iconKey = iconKey,
                                colorHex = colorHex,
                                monthlyBudget = budgetTxt.toDoubleOrNull() ?: 0.0,
                                isArchived = editing?.isArchived ?: false
                            )
                        )
                        creatingParent?.id?.let { if (!expandedIds.contains(it)) expandedIds.add(it) }
                        creating = false; editing = null; creatingParent = null
                    }
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, if (creatingParent != null) "Subcategory Name" else "Category Name")
                    if (creatingParent == null && editing?.parentId == null) {
                        SkeuoTextField(budgetTxt, { budgetTxt = it }, "Monthly Budget (Optional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Text("Icon", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryIcons.options) { (key, vec) ->
                            SkeuoIconButton(vec, key, { iconKey = key }, selected = iconKey == key, visualSize = 36.dp)
                        }
                    }
                    Text("Color", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryIcons.colorPalette) { hex ->
                            val c = CategoryIcons.colorFromHex(hex)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (colorHex == hex) 3.dp else 1.dp, if (colorHex == hex) InkPrimary else Color.White, CircleShape)
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                    if (editing != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkeuoButton(if (editing!!.isArchived) "Show" else "Hide", { vm.toggleArchiveCategory(editing!!); editing = null }, modifier = Modifier.weight(1f))
                            SkeuoButton("Delete", { vm.deleteCategory(editing!!); editing = null }, tint = ExpenseRed, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ---- BUDGETS SCREEN ----
@Composable
fun BudgetsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val statuses by vm.budgetStatuses.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Budgets",
                subtitle = "Monthly, yearly & category limits",
                onBack = { vm.navigateBackFromMore() },
                trailing = {
                    LiquidGlassButton("New", icon = Icons.Rounded.Add, height = 40.dp, onClick = { creating = true })
                }
            )
        }
        if (statuses.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.PieChart,
                    title = "No budgets yet",
                    message = "Set overall or category spending limits to receive overspending alerts.",
                    actionLabel = "Create Budget",
                    onAction = { creating = true }
                )
            }
        } else {
            items(statuses, key = { it.budget.id }) { bs ->
                MilkyCard(cornerRadius = 20.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bs.budget.name, style = MaterialTheme.typography.titleMedium)
                            Text("${bs.categoryName} • ${bs.budget.periodType}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (bs.isOverspent) SkeuoBadge("Overspent!", ExpenseRed, ExpenseRedSoft)
                        else SkeuoBadge("${String.format("%.0f", bs.progress * 100)}%", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(
                        progress = bs.progress,
                        colorStart = if (bs.isOverspent) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                        colorEnd = if (bs.isOverspent) ExpenseRed else Color(0xFFBCC4D6),
                        height = 14.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Spent ${Formatters.formatAmount(bs.spent, sym, fmt, false)} / ${Formatters.formatAmount(bs.budget.limitAmount, sym, fmt, false)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete budget", { vm.deleteBudget(bs.budget) }, tint = ExpenseRed, visualSize = 34.dp)
                    }
                }
            }
        }
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        var limitText by remember { mutableStateOf("") }
        var periodType by remember { mutableStateOf(BudgetPeriodType.MONTHLY) }
        var selectedCatId by remember { mutableStateOf<Long?>(null) }

        FullScreenModalScreen(
            title = "Create Budget",
            subtitle = "Set monthly or yearly spending limits",
            onDismiss = { creating = false },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val lim = limitText.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    val start = if (periodType == BudgetPeriodType.YEARLY) Formatters.startOfCurrentYear() else Formatters.startOfCurrentMonth()
                    val end = if (periodType == BudgetPeriodType.YEARLY) Formatters.endOfCurrentYear() else Formatters.endOfCurrentMonth()
                    vm.saveBudget(
                        BudgetEntity(
                            name = name.ifBlank { "Budget" },
                            categoryId = selectedCatId,
                            limitAmount = lim,
                            periodType = periodType,
                            startDateMillis = start,
                            endDateMillis = end
                        )
                    )
                    creating = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, "Budget Name", placeholder = "e.g., Monthly Groceries")
                    SkeuoTextField(limitText, { limitText = it }, "Spending Limit ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Period", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(BudgetPeriodType.MONTHLY, BudgetPeriodType.YEARLY).forEach { p ->
                            SkeuoChip(p.lowercase().replaceFirstChar { it.uppercase() }, periodType == p, { periodType = p })
                        }
                    }
                    Text("Category", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { SkeuoChip("All Expenses", selectedCatId == null, { selectedCatId = null }) }
                        items(categories.filter { it.type == CategoryType.EXPENSE && !it.isArchived }, key = { it.id }) { c ->
                            SkeuoChip(c.name, selectedCatId == c.id, { selectedCatId = c.id })
                        }
                    }
                }
            }
        }
    }
}

// ---- SAVINGS GOALS SCREEN ----
@Composable
fun GoalsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val goals by vm.goals.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var movingGoal by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Savings Goals",
                subtitle = "${goals.size} goal(s) tracked",
                onBack = { vm.navigateBackFromMore() },
                trailing = { LiquidGlassButton("CREATE", icon = Icons.Rounded.Add, height = 40.dp, onClick = { creating = true }) }
            )
        }
        item {
            val totalSaved = goals.sumOf { it.currentAmount }
            val totalTarget = goals.sumOf { it.targetAmount }
            val remaining = (totalTarget - totalSaved).coerceAtLeast(0.0)
            val pct = if (totalTarget > 0) (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f) else 0f
            MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true) {
                Text("Total Savings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    AmountText(
                        Formatters.formatAmount(totalSaved, sym, fmt, showDecimals = false),
                        color = IncomeGreen,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        " / ${Formatters.formatAmount(totalTarget, sym, fmt, showDecimals = false)}",
                        fontFamily = NumericFontFamily,
                        fontSize = 13.sp,
                        color = InkSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Remaining Amount: ${Formatters.formatAmount(remaining, sym, fmt, showDecimals = false)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoProgressBar(pct, colorStart = Color(0xFFECEFF6), colorEnd = GlassPurpleCore, height = 12.dp)
            }
        }
        if (goals.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.Diamond,
                    title = "No savings goals yet",
                    message = "Save toward an Emergency Fund, Umrah, Car, or Home with progress tracking.",
                    actionLabel = "Create Goal",
                    onAction = { creating = true }
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val pct = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
                MilkyCard(cornerRadius = 22.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium)
                            Text("Target date: ${Formatters.formatDate(goal.targetDateMillis)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (goal.isCompleted) SkeuoBadge("Completed", IncomeGreen, IncomeGreenSoft)
                        else SkeuoBadge("${String.format("%.0f", pct * 100)}%", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(pct, colorStart = Color(0xFFECEFF6), colorEnd = Color(0xFFBCC4D6), height = 14.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${Formatters.formatAmount(goal.currentAmount, sym, fmt, false)} of ${Formatters.formatAmount(goal.targetAmount, sym, fmt, false)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassButton("Contribute", height = 40.dp, onClick = { movingGoal = goal to true }, modifier = Modifier.weight(1f))
                        SkeuoButton("Withdraw", { movingGoal = goal to false }, height = 40.dp, modifier = Modifier.weight(1f))
                        SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete goal", { vm.deleteGoal(goal) }, tint = ExpenseRed, visualSize = 36.dp)
                    }
                }
            }
        }
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var saved by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        FullScreenModalScreen(
            title = "New Savings Goal",
            subtitle = "Track progress toward your target",
            onDismiss = { creating = false },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val t = target.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    val c = saved.replace(",", "").toDoubleOrNull() ?: 0.0
                    vm.saveGoal(
                        SavingsGoalEntity(
                            name = name.ifBlank { "Savings Goal" },
                            targetAmount = t,
                            currentAmount = c,
                            targetDateMillis = System.currentTimeMillis() + 86400000L * 180,
                            description = desc,
                            isCompleted = c >= t
                        )
                    )
                    creating = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, "Goal Name", placeholder = "Emergency Fund")
                    SkeuoTextField(target, { target = it }, "Target Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SkeuoTextField(saved, { saved = it }, "Already Saved (Optional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SkeuoTextField(desc, { desc = it }, "Description")
                }
            }
        }
    }

    movingGoal?.let { (goal, isContrib) ->
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var accId by remember { mutableStateOf<Long?>(null) }
        FullScreenModalScreen(
            title = if (isContrib) "Contribute" else "Withdraw",
            subtitle = goal.name,
            onDismiss = { movingGoal = null },
            bottomBar = {
                SkeuoButton("Cancel", { movingGoal = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Confirm", onClick = {
                    val amt = amount.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    vm.recordGoalMovement(goal.id, amt, isContrib, accId, note)
                    movingGoal = null
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(amount, { amount = it }, "Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Adjust linked account (optional)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { SkeuoChip("Track Only", accId == null, { accId = null }) }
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
