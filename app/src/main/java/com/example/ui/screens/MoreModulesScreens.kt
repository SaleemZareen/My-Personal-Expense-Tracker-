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
import com.example.data.repo.AccountingEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MoreRoute
import com.example.util.Formatters
import java.util.Calendar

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

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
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
                onClick = { vm.navigateMore(route, fromHub = true) },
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
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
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
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val periodTabs = remember { listOf("ALL", BudgetPeriodType.MONTHLY, BudgetPeriodType.QUARTERLY, BudgetPeriodType.HALF_YEARLY, BudgetPeriodType.YEARLY) }
    var selectedTab by remember { mutableStateOf("ALL") }
    var creating by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var presetCategoryId by remember { mutableStateOf<Long?>(null) }
    var analyzingBudgetId by remember { mutableStateOf<Long?>(null) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val visibleStatuses = remember(statuses, selectedTab) {
        if (selectedTab == "ALL") statuses else statuses.filter { it.budget.periodType == selectedTab }
    }
    val totalSpent = remember(visibleStatuses) { visibleStatuses.sumOf { it.spent } }
    val totalLimit = remember(visibleStatuses) { visibleStatuses.sumOf { it.budget.limitAmount } }
    val totalRemaining = totalLimit - totalSpent
    val totalProgress = if (totalLimit > 0.0) (totalSpent / totalLimit).toFloat().coerceIn(0f, 1f) else 0f

    val budgetedCategoryIds = remember(visibleStatuses) {
        visibleStatuses.mapNotNull { it.budget.categoryId }.toSet()
    }
    val unbudgetedCategories = remember(categories, budgetedCategoryIds) {
        categories.filter {
            it.type == CategoryType.EXPENSE && it.parentId == null && !it.isArchived && it.id !in budgetedCategoryIds
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Budgets",
                subtitle = "Monthly, quarterly, half-yearly & yearly limits",
                onBack = { vm.navigateBackFromMore() },
                trailing = {
                    LiquidGlassButton(
                        "New",
                        icon = Icons.Rounded.Add,
                        height = 40.dp,
                        onClick = { editingBudget = null; presetCategoryId = null; creating = true },
                        modifier = Modifier.testTag("budget_new_button")
                    )
                }
            )
        }
        // Multi-interval filter tabs (fragment_budget.xml parity)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(periodTabs) { tab ->
                    val label = if (tab == "ALL") "All" else BudgetPeriodType.label(tab)
                    SkeuoChip(
                        label = label,
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        modifier = Modifier.testTag("budget_tab_${tab.lowercase()}")
                    )
                }
            }
        }
        // Top Budget Summary Card (Total Budget Spent / Remaining / Progress)
        item {
            MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true, modifier = Modifier.testTag("budget_summary_card")) {
                Text("Total Budget Spent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    AmountText(
                        Formatters.formatAmount(totalSpent, sym, fmt, showDecimals = false),
                        color = if (totalLimit > 0 && totalSpent > totalLimit) ExpenseRed else GlassPurpleDeep,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        " / ${Formatters.formatAmount(totalLimit, sym, fmt, showDecimals = false)}",
                        fontFamily = NumericFontFamily,
                        fontSize = 13.sp,
                        color = InkSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (totalRemaining >= 0) "Remaining Amount: ${Formatters.formatAmount(totalRemaining, sym, fmt, showDecimals = false)}"
                    else "Over Budget By: ${Formatters.formatAmount(-totalRemaining, sym, fmt, showDecimals = false)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (totalRemaining >= 0) IncomeGreen else ExpenseRed,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoProgressBar(
                    progress = totalProgress,
                    colorStart = if (totalLimit > 0 && totalSpent > totalLimit) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                    colorEnd = if (totalLimit > 0 && totalSpent > totalLimit) ExpenseRed else GlassPurpleCore,
                    height = 12.dp
                )
            }
        }
        if (visibleStatuses.isEmpty()) {
            item {
                SkeuoEmptyState(
                    icon = Icons.Rounded.PieChart,
                    title = "No budgets yet",
                    message = "Set overall or category spending limits to track progress and receive overspending alerts.",
                    actionLabel = "Create Budget",
                    onAction = { editingBudget = null; presetCategoryId = null; creating = true }
                )
            }
        } else {
            items(visibleStatuses, key = { it.budget.id }) { bs ->
                val cat = bs.budget.categoryId?.let { catMap[it] }
                MilkyCard(
                    cornerRadius = 20.dp,
                    onClick = { analyzingBudgetId = bs.budget.id },
                    modifier = Modifier.testTag("budget_card_${bs.budget.id}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val iconColor = cat?.colorHex?.let { CategoryIcons.colorFromHex(it) } ?: GlassPurpleCore
                            LiquidOrbIcon(
                                icon = cat?.let { CategoryIcons.iconFor(it.iconKey) } ?: Icons.Rounded.PieChart,
                                lightColor = iconColor,
                                coreColor = iconColor,
                                deepColor = iconColor,
                                size = 38.dp,
                                iconSize = 19.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bs.budget.name, style = MaterialTheme.typography.titleMedium)
                                Text("${bs.categoryName} • ${BudgetPeriodType.label(bs.budget.periodType)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (bs.isOverspent) SkeuoBadge("Overspent!", ExpenseRed, ExpenseRedSoft)
                        else SkeuoBadge("${String.format("%.0f", bs.progress * 100)}%", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(
                        progress = bs.progress.coerceIn(0f, 1f),
                        colorStart = if (bs.isOverspent) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                        colorEnd = if (bs.isOverspent) ExpenseRed else GlassPurpleCore,
                        height = 14.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Spent ${Formatters.formatAmount(bs.spent, sym, fmt, false)} / ${Formatters.formatAmount(bs.budget.limitAmount, sym, fmt, false)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Tap for 6-month analysis",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlassPurpleCore
                            )
                        }
                        Row {
                            SkeuoIconButton(Icons.Rounded.Edit, "Edit budget", { editingBudget = bs.budget; creating = true }, tint = GlassPurpleDeep, visualSize = 34.dp)
                            SkeuoIconButton(Icons.Rounded.DeleteOutline, "Delete budget", { vm.deleteBudget(bs.budget) }, tint = ExpenseRed, visualSize = 34.dp)
                        }
                    }
                }
            }
        }
        // Unbudgeted categories quick-setup section (rv_no_budget parity)
        if (unbudgetedCategories.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Set Budget on Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                Text("Tap any category below to add a spending limit", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            items(unbudgetedCategories.take(12), key = { "nobudget_${it.id}" }) { cat ->
                val accent = CategoryIcons.colorFromHex(cat.colorHex)
                MilkyCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    onClick = {
                        editingBudget = null
                        presetCategoryId = cat.id
                        creating = true
                    },
                    modifier = Modifier.testTag("set_budget_cat_${cat.id}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LiquidOrbIcon(CategoryIcons.iconFor(cat.iconKey), accent, accent, accent, size = 34.dp, iconSize = 17.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = InkPrimary, modifier = Modifier.weight(1f))
                        SkeuoBadge("Set Budget", GlassPurpleDeep, GlassPurpleSoft)
                    }
                }
            }
        }
    }

    // Full-screen Budget Analysis (fragment_budget_analysis.xml parity)
    analyzingBudgetId?.let { bId ->
        val bs = statuses.firstOrNull { it.budget.id == bId }
        if (bs != null) {
            val cat = bs.budget.categoryId?.let { catMap[it] }
            val monthBars = remember(transactions, bs.budget.categoryId) {
                val cal = Calendar.getInstance()
                (5 downTo 0).map { offset ->
                    val mCal = (cal.clone() as Calendar).apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, -offset)
                    }
                    val mKey = Formatters.monthKey(mCal.timeInMillis)
                    val mTxs = transactions.filter {
                        Formatters.monthKey(it.dateMillis) == mKey &&
                            (bs.budget.categoryId == null || it.categoryId == bs.budget.categoryId)
                    }
                    val gross = mTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                    val ref = mTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
                    MonthlyBarDatum(
                        label = Formatters.formatShortMonth(mCal.timeInMillis),
                        income = bs.budget.limitAmount,
                        expense = (gross - ref).coerceAtLeast(0.0)
                    )
                }
            }
            val linkedTxs = remember(transactions, bs.budget) {
                transactions.filter { tx ->
                    tx.dateMillis in bs.budget.startDateMillis..bs.budget.endDateMillis &&
                        (bs.budget.categoryId == null || tx.categoryId == bs.budget.categoryId) &&
                        (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.REFUND)
                }.sortedByDescending { it.dateMillis }
            }
            FullScreenModalScreen(
                title = bs.budget.name,
                subtitle = "${bs.categoryName} • ${BudgetPeriodType.label(bs.budget.periodType)}",
                onDismiss = { analyzingBudgetId = null },
                bottomBar = {
                    SkeuoButton(
                        text = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        tint = ExpenseRed,
                        onClick = { vm.deleteBudget(bs.budget); analyzingBudgetId = null },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = "Edit Budget",
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            analyzingBudgetId = null
                            editingBudget = bs.budget
                            creating = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            ) {
                MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val iconColor = cat?.colorHex?.let { CategoryIcons.colorFromHex(it) } ?: GlassPurpleCore
                        LiquidOrbIcon(cat?.let { CategoryIcons.iconFor(it.iconKey) } ?: Icons.Rounded.PieChart, iconColor, iconColor, iconColor, size = 44.dp, iconSize = 22.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Spent vs Limit", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                            AmountText(
                                "${Formatters.formatAmount(bs.spent, sym, fmt, false)} / ${Formatters.formatAmount(bs.budget.limitAmount, sym, fmt, false)}",
                                color = if (bs.isOverspent) ExpenseRed else InkPrimary,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(
                        progress = bs.progress.coerceIn(0f, 1f),
                        colorStart = if (bs.isOverspent) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                        colorEnd = if (bs.isOverspent) ExpenseRed else GlassPurpleCore,
                        height = 14.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        if (bs.remaining >= 0) "Remaining: ${Formatters.formatAmount(bs.remaining, sym, fmt, false)}"
                        else "Overspent by: ${Formatters.formatAmount(-bs.remaining, sym, fmt, false)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bs.remaining >= 0) IncomeGreen else ExpenseRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                MilkyCard(cornerRadius = 22.dp) {
                    Text("6-Month Spending Analysis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Budget target vs actual net spend (refunds deducted)", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    IncomeExpenseBarChart(monthBars, sym)
                }
                if (linkedTxs.isNotEmpty()) {
                    Text("Matching Expenses (${linkedTxs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    linkedTxs.take(20).forEach { tx ->
                        MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.description.ifBlank { TransactionType.label(tx.type) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(Formatters.formatDate(tx.dateMillis, settings.dateFormat), style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                }
                                AmountText(
                                    Formatters.formatAmount(tx.amount, sym, fmt, false),
                                    color = if (tx.type == TransactionType.REFUND) IncomeGreen else ExpenseRed,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        val editing = editingBudget
        val presetCat = presetCategoryId?.let { catMap[it] }
        var name by remember(editing, presetCategoryId) {
            mutableStateOf(editing?.name ?: presetCat?.name?.let { "$it Budget" }.orEmpty())
        }
        var limitText by remember(editing) {
            mutableStateOf(editing?.limitAmount?.let { if (it == 0.0) "" else it.toString() }.orEmpty())
        }
        var periodType by remember(editing) {
            mutableStateOf(editing?.periodType ?: if (selectedTab != "ALL") selectedTab else BudgetPeriodType.MONTHLY)
        }
        var selectedCatId by remember(editing, presetCategoryId) {
            mutableStateOf(editing?.categoryId ?: presetCategoryId)
        }

        FullScreenModalScreen(
            title = if (editing == null) "Create Budget" else "Edit Budget",
            subtitle = "Set monthly, quarterly, half-yearly or yearly limit",
            onDismiss = { creating = false; editingBudget = null; presetCategoryId = null },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false; editingBudget = null; presetCategoryId = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val lim = limitText.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    if (lim <= 0.0) return@LiquidGlassButton
                    val (start, end) = AccountingEngine.budgetRangeForPeriod(periodType)
                    vm.saveBudget(
                        BudgetEntity(
                            id = editing?.id ?: 0L,
                            name = name.trim().ifBlank { selectedCatId?.let { catMap[it]?.name } ?: "Budget" },
                            categoryId = selectedCatId,
                            limitAmount = lim,
                            periodType = periodType,
                            startDateMillis = start,
                            endDateMillis = end,
                            isActive = editing?.isActive ?: true
                        )
                    )
                    creating = false; editingBudget = null; presetCategoryId = null
                }, modifier = Modifier.weight(1f).testTag("save_budget_button"))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, "Budget Name", placeholder = "e.g., Monthly Groceries")
                    SkeuoTextField(limitText, { limitText = it }, "Spending Limit ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Text("Period", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BudgetPeriodType.all) { p ->
                            SkeuoChip(BudgetPeriodType.label(p), periodType == p, { periodType = p })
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
    val goalMovements by vm.goalMovements.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var selectedGoalId by remember { mutableStateOf<Long?>(null) }
    var movingGoal by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) }

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat
    val accMap = remember(accounts) { accounts.associateBy { it.id } }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Brush.verticalGradient(listOf(LocalAppPalette.current.canvasTop, LocalAppPalette.current.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Savings Goals",
                subtitle = "${goals.size} goal(s) tracked",
                onBack = { vm.navigateBackFromMore() },
                trailing = { LiquidGlassButton("CREATE", icon = Icons.Rounded.Add, height = 40.dp, onClick = { editingGoal = null; creating = true }) }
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
                    onAction = { editingGoal = null; creating = true }
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val pct = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
                val monthlyMin = AccountingEngine.goalMonthlyMinimum(goal)
                MilkyCard(
                    cornerRadius = 22.dp,
                    onClick = { selectedGoalId = goal.id },
                    modifier = Modifier.testTag("goal_card_${goal.id}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium)
                            Text("Target date: ${Formatters.formatDate(goal.targetDateMillis)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (goal.isCompleted) SkeuoBadge("Achieved", IncomeGreen, IncomeGreenSoft)
                        else SkeuoBadge("${String.format("%.0f", pct * 100)}%", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(pct.coerceIn(0f, 1f), colorStart = Color(0xFFECEFF6), colorEnd = if (goal.isCompleted) IncomeGreen else GlassPurpleCore, height = 14.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${Formatters.formatAmount(goal.currentAmount, sym, fmt, false)} of ${Formatters.formatAmount(goal.targetAmount, sym, fmt, false)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!goal.isCompleted && monthlyMin > 0.0) {
                        Text(
                            "Min / month needed: ${Formatters.formatAmount(monthlyMin, sym, fmt, false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassPurpleCore,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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

    // Full-Screen Active Goal Detail (fragment_active_goal_details.xml parity)
    selectedGoalId?.let { gId ->
        val goal = goals.firstOrNull { it.id == gId }
        if (goal != null) {
            val moves = remember(goalMovements, goal.id) {
                goalMovements.filter { it.goalId == goal.id }.sortedByDescending { it.dateMillis }
            }
            val lastMove = moves.firstOrNull()
            val monthlyMin = AccountingEngine.goalMonthlyMinimum(goal)
            val pct = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat() else 0f
            val remaining = (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0)

            FullScreenModalScreen(
                title = goal.name,
                subtitle = if (goal.isCompleted) "Goal achieved" else "Target: ${Formatters.formatDate(goal.targetDateMillis, settings.dateFormat)}",
                onDismiss = { selectedGoalId = null },
                trailingAction = {
                    SkeuoIconButton(Icons.Rounded.Edit, "Edit goal", {
                        selectedGoalId = null
                        editingGoal = goal
                        creating = true
                    }, visualSize = 40.dp)
                },
                bottomBar = {
                    SkeuoButton("Withdraw", { movingGoal = goal to false }, modifier = Modifier.weight(1f))
                    LiquidGlassButton("Add Saving", { movingGoal = goal to true }, modifier = Modifier.weight(1f))
                }
            ) {
                MilkyCard(cornerRadius = 24.dp, showGlossSwoosh = true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Goal Amount", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        if (goal.isCompleted) SkeuoBadge("Achieved", IncomeGreen, IncomeGreenSoft)
                        else SkeuoBadge("${String.format("%.0f", pct * 100)}%", GlassPurpleDeep, GlassPurpleSoft)
                    }
                    AmountText(
                        "${Formatters.formatAmount(goal.currentAmount, sym, fmt, false)} / ${Formatters.formatAmount(goal.targetAmount, sym, fmt, false)}",
                        color = if (goal.isCompleted) IncomeGreen else InkPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeuoProgressBar(pct.coerceIn(0f, 1f), colorStart = Color(0xFFECEFF6), colorEnd = if (goal.isCompleted) IncomeGreen else GlassPurpleCore, height = 14.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Remaining", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            Text(Formatters.formatAmount(remaining, sym, fmt, false), fontFamily = NumericFontFamily, fontWeight = FontWeight.Bold, color = InkPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Min Monthly Saving", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                            Text(
                                Formatters.formatAmount(monthlyMin, sym, fmt, false),
                                fontFamily = NumericFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = GlassPurpleDeep
                            )
                        }
                    }
                    if (lastMove != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Last ${if (lastMove.type == "CONTRIBUTION") "added" else "withdrawn"}: ${Formatters.formatAmount(lastMove.amount, sym, fmt, false)} on ${Formatters.formatDate(lastMove.dateMillis, settings.dateFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    if (goal.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(goal.description, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoButton(
                        text = if (goal.isCompleted) "Reopen Goal" else "Set Goal as Achieved",
                        icon = if (goal.isCompleted) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
                        tint = IncomeGreen,
                        onClick = { vm.saveGoal(goal.copy(isCompleted = !goal.isCompleted)) },
                        modifier = Modifier.weight(1f).testTag("toggle_goal_achieved_button")
                    )
                    SkeuoButton(
                        text = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        tint = ExpenseRed,
                        onClick = { vm.deleteGoal(goal); selectedGoalId = null },
                        modifier = Modifier.weight(0.55f)
                    )
                }
                Text("Savings History (${moves.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (moves.isEmpty()) {
                    MilkyCard(cornerRadius = 16.dp) {
                        Text("No savings movements recorded yet. Tap Add Saving to start.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                } else {
                    moves.forEach { m ->
                        val isDep = m.type == "CONTRIBUTION"
                        MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                LiquidOrbIcon(
                                    icon = if (isDep) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                    lightColor = if (isDep) IncomeGreen else ExpenseRed,
                                    coreColor = if (isDep) IncomeGreen else ExpenseRed,
                                    deepColor = if (isDep) IncomeGreen else ExpenseRed,
                                    size = 34.dp,
                                    iconSize = 17.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isDep) "Saving Added" else "Withdrawal", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    val sub = listOfNotNull(
                                        Formatters.formatDate(m.dateMillis, settings.dateFormat),
                                        m.accountId?.let { accMap[it]?.name },
                                        m.note.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = InkMuted)
                                }
                                AmountText(
                                    Formatters.formatAmount(if (isDep) m.amount else -m.amount, sym, fmt, false, includeSign = true),
                                    color = if (isDep) IncomeGreen else ExpenseRed,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        val editing = editingGoal
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var target by remember(editing) { mutableStateOf(editing?.targetAmount?.toString().orEmpty()) }
        var saved by remember(editing) { mutableStateOf(editing?.currentAmount?.let { if (it == 0.0) "" else it.toString() }.orEmpty()) }
        var desc by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
        var monthsAhead by remember(editing) {
            val diff = ((editing?.targetDateMillis ?: (System.currentTimeMillis() + 86400000L * 180)) - System.currentTimeMillis())
            mutableStateOf(((diff / (86400000L * 30L)).toInt()).coerceIn(1, 120).toString())
        }
        FullScreenModalScreen(
            title = if (editing == null) "New Savings Goal" else "Edit Savings Goal",
            subtitle = "Track progress toward your target",
            onDismiss = { creating = false; editingGoal = null },
            bottomBar = {
                SkeuoButton("Cancel", { creating = false; editingGoal = null }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    val t = target.replace(",", "").toDoubleOrNull() ?: return@LiquidGlassButton
                    if (t <= 0.0) return@LiquidGlassButton
                    val c = saved.replace(",", "").toDoubleOrNull() ?: 0.0
                    val months = monthsAhead.toIntOrNull()?.coerceIn(1, 240) ?: 6
                    val targetDate = Calendar.getInstance().apply { add(Calendar.MONTH, months) }.timeInMillis
                    vm.saveGoal(
                        SavingsGoalEntity(
                            id = editing?.id ?: 0L,
                            name = name.trim().ifBlank { "Savings Goal" },
                            targetAmount = t,
                            currentAmount = c,
                            targetDateMillis = editing?.targetDateMillis ?: targetDate,
                            description = desc.trim(),
                            isCompleted = c >= t
                        )
                    )
                    creating = false; editingGoal = null
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeuoTextField(name, { name = it }, "Goal Name", placeholder = "Emergency Fund")
                    SkeuoTextField(target, { target = it }, "Target Amount ($sym)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    SkeuoTextField(saved, { saved = it }, "Already Saved (Optional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    if (editing == null) {
                        SkeuoTextField(monthsAhead, { monthsAhead = it }, "Target Horizon (months)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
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
