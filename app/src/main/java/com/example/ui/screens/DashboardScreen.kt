package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MoreRoute
import com.example.util.Formatters
import com.example.util.PeriodFilter

@Composable
fun DashboardHeaderBar(
    hideBalances: Boolean,
    demoModeEnabled: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleHideBalances: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hamburger drawer menu button
        SkeuoIconButton(
            icon = Icons.Rounded.Menu,
            contentDescription = "Open menu",
            onClick = onOpenDrawer,
            tint = InkPrimary,
            visualSize = 48.dp,
            modifier = Modifier.testTag("header_drawer_button")
        )

        // Raised porcelain squircle holding privacy toggle orb
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE7EBF7))))
                .border(1.5.dp, Color.White, RoundedCornerShape(16.dp))
                .clickable { onToggleHideBalances() },
            contentAlignment = Alignment.Center
        ) {
            LiquidOrbIcon(
                icon = if (hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.AccountBalanceWallet,
                lightColor = OrbPurpleLight,
                coreColor = OrbPurpleCore,
                deepColor = OrbPurpleDeep,
                size = 38.dp,
                iconSize = 19.dp,
                isCircle = false,
                contentDescription = "Toggle privacy"
            )
        }

        // Molded glossy title capsule
        MilkyCard(
            cornerRadius = 20.dp,
            elevation = 10.dp,
            showGlossSwoosh = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "My Finance Manager",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = InkPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (demoModeEnabled) "Demo Mode • Sample data" else "Plan • Track • Grow",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (demoModeEnabled) WarningAmber else InkMuted,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }

        // Circular sculpted settings button
        SkeuoIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            tint = InkPrimary,
            visualSize = 48.dp,
            modifier = Modifier.testTag("header_settings_button")
        )
    }
}

@Composable
fun DashboardScreen(
    vm: FinanceViewModel,
    onOpenTransactionDetail: (TransactionEntity) -> Unit,
    onOpenDrawer: () -> Unit = {},
    showHeader: Boolean = true,
    contentStartPadding: androidx.compose.ui.unit.Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val summary by vm.dashboardSummary.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val selectedPeriod by vm.selectedPeriod.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val budgetStatuses by vm.budgetStatuses.collectAsStateWithLifecycle()

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat
    val hide = settings.hideBalances
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    var showCustomDates by remember { mutableStateOf(false) }
    var showPeriodMenu by remember { mutableStateOf(false) }

    // Savings rate for Total Balance trend badge
    val savingsRatePct = if (summary.periodIncome > 0.0) {
        ((summary.periodIncome - summary.periodExpenses) / summary.periodIncome * 100.0)
    } else 0.0

    MilkyCanvasBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = contentStartPadding,
                end = if (showHeader) 14.dp else 10.dp,
                top = if (showHeader) 12.dp else 8.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Sculpted 3D Header (hidden here when frozen above PinnedSideNavBar in pinned mode)
            if (showHeader) {
                item {
                    DashboardHeaderBar(
                        hideBalances = hide,
                        demoModeEnabled = settings.demoModeEnabled,
                        onOpenDrawer = onOpenDrawer,
                        onToggleHideBalances = { vm.toggleHideBalances() },
                        onOpenSettings = { vm.navigateMore(MoreRoute.SETTINGS) }
                    )
                }
            }

            // Clearly labeled Demo Mode banner when active
            if (settings.demoModeEnabled) {
                item {
                    MilkyCard(
                        cornerRadius = 18.dp,
                        elevation = 8.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                LiquidOrbIcon(
                                    icon = Icons.Rounded.Science,
                                    lightColor = OrbOrangeLight,
                                    coreColor = OrbOrangeCore,
                                    deepColor = OrbOrangeDeep,
                                    size = 28.dp,
                                    iconSize = 15.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    "Sample demo data active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                            SkeuoButton(
                                text = "Exit",
                                tint = GlassPurpleDeep,
                                height = 36.dp,
                                cornerRadius = 12.dp,
                                onClick = { vm.toggleDemoMode(false) }
                            )
                        }
                    }
                }
            }

            // 2. Hero "What You Have" Card with 2x3 Account Balance Quick Grid + Add tile (PDF p.7)
            if (settings.dashShowAccounts) item {
                val activeAccs = remember(accounts, transactions) {
                    val txCounts = mutableMapOf<Long, Int>()
                    transactions.forEach { tx ->
                        txCounts[tx.accountId] = (txCounts[tx.accountId] ?: 0) + 1
                        tx.toAccountId?.let { toId -> txCounts[toId] = (txCounts[toId] ?: 0) + 1 }
                    }
                    val pool = accounts.filter { !it.isArchived }
                    val realAccounts = pool.filter { !isGenericPlaceholderAccount(it, txCounts[it.id] ?: 0) }
                    val realTypes = realAccounts.map { it.type }.toSet()
                    // Prefer real accounts (never let an untouched starter placeholder push out a real bank like ABL),
                    // and hide generic starter placeholders of any type that already has a real account.
                    val visible = if (realAccounts.isNotEmpty()) {
                        realAccounts + pool.filter { acc ->
                            acc.type !in realTypes && isGenericPlaceholderAccount(acc, txCounts[acc.id] ?: 0)
                        }
                    } else {
                        pool
                    }
                    visible
                        .sortedWith(
                            compareBy<AccountEntity> { isGenericPlaceholderAccount(it, txCounts[it.id] ?: 0) }
                                .thenByDescending { it.currentBalance }
                                .thenBy { accountDisplayName(it).lowercase() }
                        )
                        .take(6)
                }
                MilkyCard(
                    cornerRadius = 24.dp,
                    elevation = 14.dp,
                    showGlossSwoosh = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "What You Have",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { vm.selectTab(MainTab.ACCOUNTS) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("All Accounts", style = MaterialTheme.typography.labelSmall, color = GlassPurpleCore, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = GlassPurpleCore, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.6f)) {
                            Spacer(modifier = Modifier.height(2.dp))
                            AmountText(
                                text = Formatters.formatAmount(summary.totalAvailableBalance, sym, fmt, showDecimals = false, hidden = hide),
                                color = InkPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .width(1.5.dp)
                                .height(42.dp)
                                .background(Brush.verticalGradient(listOf(Color(0xFFCDD3E7), Color.White)))
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (savingsRatePct >= 0) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    tint = if (savingsRatePct >= 0) IncomeGreen else ExpenseRed,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (hide) "••%" else "${if (savingsRatePct >= 0) "+" else ""}${String.format("%.1f", savingsRatePct)}%",
                                    fontFamily = NumericFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = if (savingsRatePct >= 0) IncomeGreen else ExpenseRed
                                )
                            }
                            Text(
                                text = "savings rate",
                                style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                                maxLines = 1
                            )
                        }
                    }

                    if (activeAccs.isNotEmpty() || true) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val tiles = activeAccs.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tiles.forEach { rowItems ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowItems.forEach { acc ->
                                        val tileName = accountDisplayName(acc)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF6F8FC))))
                                                .border(1.dp, Color(0xFFDDE3EF), RoundedCornerShape(14.dp))
                                                .clickable { vm.openAccountLedger(acc.id) }
                                                .padding(horizontal = 9.dp, vertical = 8.dp)
                                                .testTag("dashboard_account_tile_${acc.id}")
                                        ) {
                                            Text(tileName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                if (hide) "••••" else Formatters.formatAmount(acc.currentBalance, sym, fmt, showDecimals = false),
                                                fontFamily = NumericFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (acc.currentBalance >= 0) GlassPurpleCore else ExpenseRed,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        if (it == 0 && activeAccs.size < 6) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color.White)
                                                    .border(1.dp, Color(0xFFDDE3EF), RoundedCornerShape(14.dp))
                                                    .clickable { vm.selectTab(MainTab.ACCOUNTS) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = "Add account", tint = GlassPurpleCore)
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            if (activeAccs.isEmpty() || activeAccs.size == 6 || activeAccs.size == 3) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White)
                                            .border(1.dp, Color(0xFFDDE3EF), RoundedCornerShape(14.dp))
                                            .clickable { vm.selectTab(MainTab.ACCOUNTS) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add account", tint = GlassPurpleCore)
                                    }
                                    Spacer(modifier = Modifier.weight(2f))
                                }
                            }
                        }
                    }
                }
            }

            // 3. Three Chunky Sculpted KPI Cards (calm pure-white + soft pearl/iris orbs, crisp semantic figures)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    OrbKpiTile(
                        label = "Income",
                        amount = Formatters.formatCompactAmount(summary.periodIncome, sym),
                        valueColor = IncomeGreen,
                        icon = Icons.Rounded.ArrowDownward,
                        light = OrbGreenLight,
                        core = OrbGreenCore,
                        deep = OrbGreenDeep,
                        hidden = hide,
                        modifier = Modifier.weight(1f)
                    )
                    OrbKpiTile(
                        label = "Expenses",
                        amount = Formatters.formatCompactAmount(summary.periodExpenses, sym),
                        valueColor = ExpenseRed,
                        icon = Icons.Rounded.ArrowUpward,
                        light = OrbRedLight,
                        core = OrbRedCore,
                        deep = OrbRedDeep,
                        hidden = hide,
                        modifier = Modifier.weight(1f)
                    )
                    OrbKpiTile(
                        label = "Net Saving",
                        amount = Formatters.formatCompactAmount(summary.netSavings, sym),
                        valueColor = GlassPurpleDeep,
                        icon = Icons.Rounded.Balance,
                        light = OrbPurpleLight,
                        core = OrbPurpleCore,
                        deep = OrbPurpleDeep,
                        hidden = hide,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Metaball Merging Period Selector (live stationary droplets + magnetic pull & liquid bridge!)
            item {
                val quickPeriods = listOf(PeriodFilter.TODAY, PeriodFilter.THIS_WEEK, PeriodFilter.THIS_MONTH, PeriodFilter.THIS_YEAR)
                val rawIdx = quickPeriods.indexOf(selectedPeriod)
                val pIdx = if (rawIdx >= 0) rawIdx else 2
                GooeySegmentedMenu(
                    options = listOf("Today", "Week", "Month", "Year"),
                    selectedIndex = pIdx,
                    onSelect = { idx -> vm.setPeriod(quickPeriods[idx]) },
                    modifier = Modifier.testTag("dashboard_period_selector")
                )
            }

            // 4. Spending Overview Card with 3D Extruded Glossy Pie Chart + Period Dropdown Pill
            if (settings.dashShowOverview) item {
                MilkyCard(
                    cornerRadius = 24.dp,
                    elevation = 14.dp,
                    showGlossSwoosh = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LiquidOrbIcon(
                                icon = Icons.Rounded.PieChart,
                                lightColor = OrbPurpleLight,
                                coreColor = OrbPurpleCore,
                                deepColor = OrbPurpleDeep,
                                size = 30.dp,
                                iconSize = 16.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "Spending Overview",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = InkPrimary
                                )
                            )
                        }

                        Box {
                            SkeuoButton(
                                text = selectedPeriod.label,
                                icon = Icons.Rounded.KeyboardArrowDown,
                                tint = GlassPurpleDeep,
                                height = 38.dp,
                                cornerRadius = 16.dp,
                                onClick = { showPeriodMenu = true },
                                modifier = Modifier.testTag("period_dropdown_button")
                            )
                            DropdownMenu(
                                expanded = showPeriodMenu,
                                onDismissRequest = { showPeriodMenu = false },
                                modifier = Modifier.background(LocalAppPalette.current.cardTop)
                            ) {
                                listOf(
                                    PeriodFilter.TODAY,
                                    PeriodFilter.THIS_WEEK,
                                    PeriodFilter.THIS_MONTH,
                                    PeriodFilter.LAST_MONTH,
                                    PeriodFilter.THIS_YEAR,
                                    PeriodFilter.LAST_YEAR,
                                    PeriodFilter.CUSTOM
                                ).forEach { p ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                p.label,
                                                fontWeight = if (selectedPeriod == p) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selectedPeriod == p) GlassPurpleCore else InkPrimary
                                            )
                                        },
                                        onClick = {
                                            showPeriodMenu = false
                                            if (p == PeriodFilter.CUSTOM) showCustomDates = true
                                            else vm.setPeriod(p)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    CategoryDonutChart(summary.categorySlices, sym, fmt)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { vm.selectTab(MainTab.REPORTS) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Expense Details",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlassPurpleCore,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = GlassPurpleCore, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // 5. Four Chunky 3D Sculpted Quick Action Square Tiles (matching reference grid!)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    SculptedQuickTile(
                        label = "Add\nTransaction",
                        icon = Icons.Rounded.Add,
                        orbStyle = true,
                        onClick = { vm.openQuickAdd(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f).testTag("quick_add_expense")
                    )
                    SculptedQuickTile(
                        label = "Reports",
                        icon = Icons.Rounded.BarChart,
                        orbStyle = false,
                        onClick = { vm.selectTab(MainTab.REPORTS) },
                        modifier = Modifier.weight(1f).testTag("quick_reports")
                    )
                    SculptedQuickTile(
                        label = "Budget",
                        icon = Icons.Rounded.TrackChanges,
                        orbStyle = false,
                        onClick = { vm.navigateMore(MoreRoute.BUDGETS) },
                        modifier = Modifier.weight(1f).testTag("quick_budget")
                    )
                    SculptedQuickTile(
                        label = "Savings",
                        icon = Icons.Rounded.Diamond,
                        orbStyle = false,
                        onClick = { vm.navigateMore(MoreRoute.GOALS) },
                        modifier = Modifier.weight(1f).testTag("quick_savings")
                    )
                }
            }

            // Matching 3D Sculpted Quick Action Row (Income / Transfer / ATM / Import)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    SculptedQuickTile(
                        label = "Income",
                        icon = Icons.Rounded.ArrowDownward,
                        orbStyle = false,
                        iconTint = IncomeGreen,
                        onClick = { vm.openQuickAdd(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f).testTag("quick_add_income")
                    )
                    SculptedQuickTile(
                        label = "Transfer",
                        icon = Icons.Rounded.SwapHoriz,
                        orbStyle = false,
                        iconTint = LocalAppPalette.current.accent,
                        onClick = { vm.openQuickAdd(TransactionType.TRANSFER) },
                        modifier = Modifier.weight(1f).testTag("quick_transfer")
                    )
                    SculptedQuickTile(
                        label = "ATM",
                        icon = Icons.Rounded.LocalAtm,
                        orbStyle = false,
                        iconTint = OrbBlueCore,
                        onClick = { vm.openQuickAdd(TransactionType.TRANSFER, isAtmPreset = true) },
                        modifier = Modifier.weight(1f).testTag("quick_atm")
                    )
                    SculptedQuickTile(
                        label = "Import",
                        icon = Icons.Rounded.UploadFile,
                        orbStyle = false,
                        iconTint = LocalAppPalette.current.inkPrimary,
                        onClick = { vm.navigateMore(MoreRoute.MIGRATION) },
                        modifier = Modifier.weight(1f).testTag("quick_import")
                    )
                }
            }

            // 6. Unified Recent Transactions Molded Card with 3D Glossy Category Orbs
            if (settings.dashShowRecentTransactions) item {
                MilkyCard(
                    cornerRadius = 24.dp,
                    elevation = 14.dp,
                    showGlossSwoosh = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LiquidOrbIcon(
                                icon = Icons.Rounded.FormatListBulleted,
                                lightColor = OrbPurpleLight,
                                coreColor = OrbPurpleCore,
                                deepColor = OrbPurpleDeep,
                                size = 30.dp,
                                iconSize = 16.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "Recent Transactions",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                        SkeuoButton(
                            text = "View All",
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            tint = GlassPurpleDeep,
                            height = 36.dp,
                            cornerRadius = 16.dp,
                            onClick = { vm.selectTab(MainTab.TRANSACTIONS) }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (transactions.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "No records yet. Import your Hysab Kytab file or tap Demo Mode to preview 3D charts & live balances.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LiquidGlassButton(
                                    text = "Import XLSX",
                                    icon = Icons.Rounded.UploadFile,
                                    height = 42.dp,
                                    onClick = { vm.navigateMore(MoreRoute.MIGRATION) },
                                    modifier = Modifier.weight(1f)
                                )
                                SkeuoButton(
                                    text = "Demo Mode",
                                    icon = Icons.Rounded.Science,
                                    tint = GlassPurpleCore,
                                    height = 42.dp,
                                    onClick = { vm.toggleDemoMode(true) },
                                    modifier = Modifier.weight(1f).testTag("enable_demo_mode_btn")
                                )
                            }
                        }
                    } else {
                        transactions.take(5).forEachIndexed { idx, tx ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = Color(0xFFDDE2F1),
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            CompactOrbTransactionRow(
                                tx = tx,
                                accountName = accMap[tx.accountId]?.let { accountDisplayName(it) } ?: "Account",
                                toAccountName = tx.toAccountId?.let { accMap[it]?.let { a -> accountDisplayName(a) } },
                                category = tx.categoryId?.let { catMap[it] },
                                currencySymbol = sym,
                                numberFormat = fmt,
                                dateFormat = settings.dateFormat,
                                hideBalances = hide,
                                account = accMap[tx.accountId],
                                toAccount = tx.toAccountId?.let { accMap[it] },
                                onClick = { onOpenTransactionDetail(tx) }
                            )
                        }
                    }
                }
            }

            // 6b. "Your Budget" Card with CREATE button (PDF p.8)
            if (settings.dashShowBudgets) item {
                MilkyCard(cornerRadius = 24.dp, elevation = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your Budget", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                        SkeuoButton(
                            text = "CREATE",
                            icon = Icons.Rounded.Add,
                            tint = GlassPurpleCore,
                            height = 36.dp,
                            cornerRadius = 16.dp,
                            onClick = { vm.navigateMore(MoreRoute.BUDGETS) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (budgetStatuses.isEmpty()) {
                        Text(
                            "Plan monthly limits for categories like Food, Grocery, or Bills and track progress live here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    } else {
                        budgetStatuses.take(3).forEachIndexed { idx, bs ->
                            if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bs.categoryName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                                Text(
                                    "${Formatters.formatCompactAmount(bs.spent, sym)} / ${Formatters.formatCompactAmount(bs.budget.limitAmount, sym)}",
                                    fontFamily = NumericFontFamily,
                                    fontSize = 11.sp,
                                    color = if (bs.isOverspent) ExpenseRed else InkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            SkeuoProgressBar(
                                progress = bs.progress.coerceIn(0f, 1f),
                                colorStart = if (bs.isOverspent) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                                colorEnd = if (bs.isOverspent) ExpenseRed else GlassPurpleCore
                            )
                        }
                    }
                }
            }

            // 7. Liquid Balance Breakdown (Cash / Bank / Wallet) & Net Worth Snapshot
            if (settings.dashShowExpenseBreakdown) item {
                MilkyCard(cornerRadius = 24.dp, elevation = 12.dp) {
                    Text("Account & Net Worth Summary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BalanceMiniWell("Cash", summary.cashBalance, sym, hide, Icons.Rounded.Wallet, Modifier.weight(1f))
                        BalanceMiniWell("Bank", summary.bankBalance, sym, hide, Icons.Rounded.AccountBalance, Modifier.weight(1f))
                        BalanceMiniWell("Wallet", summary.walletBalance, sym, hide, Icons.Rounded.PhoneAndroid, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Assets", style = MaterialTheme.typography.labelSmall)
                            AmountText(Formatters.formatCompactAmount(summary.totalAssets, sym), color = IncomeGreen, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Liabilities", style = MaterialTheme.typography.labelSmall)
                            AmountText(Formatters.formatCompactAmount(summary.totalLiabilities, sym), color = ExpenseRed, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Worth", style = MaterialTheme.typography.labelSmall)
                            AmountText(Formatters.formatCompactAmount(summary.netWorth, sym), color = GlassPurpleDeep, fontSize = 14.sp)
                        }
                    }
                    val distSegs = accounts.filter { !it.isArchived && it.currentBalance > 0 }
                        .sortedByDescending { it.currentBalance }
                        .map { acc ->
                            val dispName = accountDisplayName(acc)
                            AccountSegmentDatum(
                                name = dispName,
                                amount = acc.currentBalance,
                                color = LedgerTextColors.accountColor(acc, dispName)
                            )
                        }
                    if (distSegs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AccountDistributionBarColored(distSegs, sym)
                    }
                }
            }

            // 8. 3D Cylindrical Income vs Expenses Chart
            if (settings.dashShowIncomeBreakdown) item {
                MilkyCard(cornerRadius = 24.dp, elevation = 12.dp) {
                    Text("Income vs Expenses", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    Text("Last 6 months • transfers excluded", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    IncomeExpenseBarChart(summary.monthlyBars, sym)
                }
            }

            // 9. Net Worth Progression Curve
            if (settings.dashShowIncomeBreakdown) item {
                MilkyCard(cornerRadius = 24.dp, elevation = 12.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Savings Goals Progress", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                        val pct = if (summary.savingsGoalTarget > 0) (summary.savingsGoalSaved / summary.savingsGoalTarget * 100) else 0.0
                        Text("${String.format("%.0f", pct)}%", fontFamily = NumericFontFamily, fontWeight = FontWeight.Bold, color = GlassPurpleCore)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeuoProgressBar(
                        progress = if (summary.savingsGoalTarget > 0) (summary.savingsGoalSaved / summary.savingsGoalTarget).toFloat() else 0f,
                        colorStart = Color(0xFFECEFF6),
                        colorEnd = Color(0xFFBCC4D6)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Net Worth Progression", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                    Spacer(modifier = Modifier.height(8.dp))
                    TrendLineChart(summary.netWorthPoints, sym)
                }
            }
        }
    }

    if (showCustomDates) {
        CustomDateRangeDialog(
            onDismiss = { showCustomDates = false },
            onApply = { start, end ->
                vm.setPeriod(PeriodFilter.CUSTOM, start, end)
                showCustomDates = false
            }
        )
    }
}

@Composable
private fun OrbKpiTile(
    label: String,
    amount: String,
    valueColor: Color,
    icon: ImageVector,
    light: Color,
    core: Color,
    deep: Color,
    hidden: Boolean,
    modifier: Modifier = Modifier
) {
    MilkyCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        elevation = 10.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            LiquidOrbIcon(
                icon = icon,
                lightColor = light,
                coreColor = core,
                deepColor = deep,
                size = 34.dp,
                iconSize = 17.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = InkPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (hidden) "••••" else amount,
                    fontFamily = NumericFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SculptedQuickTile(
    label: String,
    icon: ImageVector,
    orbStyle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color? = null
) {
    val palette = LocalAppPalette.current
    MilkyCard(
        modifier = modifier.height(92.dp),
        cornerRadius = 20.dp,
        elevation = 11.dp,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (orbStyle) {
                LiquidOrbIcon(
                    icon = icon,
                    lightColor = OrbPurpleLight,
                    coreColor = palette.accent,
                    deepColor = palette.accentDeep,
                    size = 36.dp,
                    iconSize = 20.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint ?: palette.accent,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun CompactOrbTransactionRow(
    tx: TransactionEntity,
    accountName: String,
    toAccountName: String?,
    category: CategoryEntity?,
    currencySymbol: String,
    numberFormat: String,
    dateFormat: String,
    hideBalances: Boolean,
    account: AccountEntity? = null,
    toAccount: AccountEntity? = null,
    onClick: () -> Unit
) {
    val (light, core, deep, amountColor, prefix, icon) = orbStyleForTransaction(tx, category)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidOrbIcon(
            icon = icon,
            lightColor = light,
            coreColor = core,
            deepColor = deep,
            size = 40.dp,
            iconSize = 19.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            val titleColor = if (tx.type == TransactionType.TRANSFER) {
                InkPrimary
            } else {
                category?.let { LedgerTextColors.categoryColor(it, InkPrimary) } ?: InkPrimary
            }
            Text(
                text = if (tx.type == TransactionType.TRANSFER) "Transfer" else category?.name ?: TransactionType.label(tx.type),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = titleColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val routeLabel: AnnotatedString = buildAnnotatedString {
                if (tx.type == TransactionType.TRANSFER && !toAccountName.isNullOrBlank()) {
                    val (fromColor, toColor) = LedgerTextColors.transferAccountColors(
                        fromAccount = account,
                        fromName = accountName,
                        toAccount = toAccount,
                        toName = toAccountName
                    )
                    withStyle(SpanStyle(color = fromColor, fontWeight = FontWeight.SemiBold)) {
                        append(accountName)
                    }
                    withStyle(SpanStyle(color = InkMuted)) { append(" → ") }
                    withStyle(SpanStyle(color = toColor, fontWeight = FontWeight.SemiBold)) {
                        append(toAccountName)
                    }
                } else {
                    val accColor = LedgerTextColors.accountColor(account, accountName)
                    withStyle(SpanStyle(color = accColor, fontWeight = FontWeight.SemiBold)) {
                        append(accountName)
                    }
                    withStyle(SpanStyle(color = InkMuted)) {
                        append(" • ${Formatters.formatDate(tx.dateMillis, dateFormat)}")
                    }
                }
            }
            Text(
                text = routeLabel,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tx.description.isNotBlank() && !tx.description.equals(category?.name, ignoreCase = true)) {
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        AmountText(
            text = "$prefix${Formatters.formatAmount(tx.amount, currencySymbol, numberFormat, showDecimals = false, hidden = hideBalances)}",
            color = amountColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

data class TxOrbStyle(
    val light: Color,
    val core: Color,
    val deep: Color,
    val amountColor: Color,
    val prefix: String,
    val icon: ImageVector
)

fun orbStyleForTransaction(tx: TransactionEntity, category: CategoryEntity?): TxOrbStyle {
    val icon = category?.let { CategoryIcons.iconFor(it.iconKey) } ?: when (tx.type) {
        TransactionType.INCOME -> Icons.Rounded.ArrowDownward
        TransactionType.EXPENSE -> Icons.Rounded.ArrowUpward
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz
        TransactionType.REFUND -> Icons.Rounded.Replay
        else -> Icons.Rounded.Tune
    }
    return when (tx.type) {
        TransactionType.INCOME, TransactionType.REFUND ->
            TxOrbStyle(OrbGreenLight, OrbGreenCore, OrbGreenDeep, IncomeGreen, "+ ", icon)
        TransactionType.TRANSFER ->
            TxOrbStyle(OrbPurpleLight, OrbPurpleCore, OrbPurpleDeep, TransferIndigo, "", Icons.Rounded.SwapHoriz)
        TransactionType.EXPENSE ->
            TxOrbStyle(OrbRedLight, OrbRedCore, OrbRedDeep, ExpenseRed, "- ", icon)
        else ->
            TxOrbStyle(OrbPearlLight, OrbPearlCore, OrbPearlDeep, InkSecondary, "", icon)
    }
}

@Composable
private fun BalanceMiniWell(
    label: String,
    amount: Double,
    symbol: String,
    hidden: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE7EBF7), Color(0xFFF7F8FD))))
            .border(1.dp, Color(0xFFCFD6E8), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = GlassPurpleCore, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted, maxLines = 1)
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (hidden) "••••" else Formatters.formatCompactAmount(amount, symbol),
            fontFamily = NumericFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    accountName: String,
    toAccountName: String?,
    category: CategoryEntity?,
    currencySymbol: String,
    numberFormat: String,
    dateFormat: String,
    hideBalances: Boolean,
    selected: Boolean = false,
    account: AccountEntity? = null,
    toAccount: AccountEntity? = null,
    onClick: () -> Unit
) {
    val style = orbStyleForTransaction(tx, category)
    MilkyCard(
        cornerRadius = 20.dp,
        elevation = if (selected) 13.dp else 9.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, GlassPurpleCore, RoundedCornerShape(20.dp))
                else Modifier
            )
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LiquidOrbIcon(
                icon = style.icon,
                lightColor = style.light,
                coreColor = style.core,
                deepColor = style.deep,
                size = 42.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { category?.name ?: TransactionType.label(tx.type) },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildAnnotatedString {
                    withStyle(SpanStyle(color = InkMuted)) {
                        append(Formatters.formatDate(tx.dateMillis, dateFormat))
                        append(" • ")
                    }
                    if (tx.type == TransactionType.TRANSFER && !toAccountName.isNullOrBlank()) {
                        val (fromColor, toColor) = LedgerTextColors.transferAccountColors(
                            fromAccount = account,
                            fromName = accountName,
                            toAccount = toAccount,
                            toName = toAccountName
                        )
                        withStyle(SpanStyle(color = fromColor, fontWeight = FontWeight.SemiBold)) {
                            append(accountName)
                        }
                        withStyle(SpanStyle(color = InkMuted)) {
                            append(" → ")
                        }
                        withStyle(SpanStyle(color = toColor, fontWeight = FontWeight.SemiBold)) {
                            append(toAccountName)
                        }
                    } else {
                        val catColor = LedgerTextColors.categoryColor(category, InkSecondary)
                        val accColor = LedgerTextColors.accountColor(account, accountName)
                        withStyle(SpanStyle(color = catColor, fontWeight = FontWeight.SemiBold)) {
                            append(category?.name ?: TransactionType.label(tx.type))
                        }
                        withStyle(SpanStyle(color = InkMuted)) {
                            append(" (")
                        }
                        withStyle(SpanStyle(color = accColor, fontWeight = FontWeight.SemiBold)) {
                            append(accountName)
                        }
                        withStyle(SpanStyle(color = InkMuted)) {
                            append(")")
                        }
                    }
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (tx.tags.isNotBlank() || tx.isDemoData) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (tx.isDemoData) SkeuoBadge("DEMO", WarningAmber, WarningAmberSoft)
                        if (tx.tags.isNotBlank()) SkeuoBadge("#${tx.tags.split(",").first().trim()}", GlassPurpleDeep, GlassPurpleSoft)
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            AmountText(
                text = "${style.prefix}${Formatters.formatAmount(tx.amount, currencySymbol, numberFormat, showDecimals = false, hidden = hideBalances)}",
                color = style.amountColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun CustomDateRangeDialog(
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit
) {
    var startText by remember { mutableStateOf(Formatters.formatDate(Formatters.startOfCurrentMonth(), "yyyy-MM-dd")) }
    var endText by remember { mutableStateOf(Formatters.formatDate(Formatters.endOfCurrentMonth(), "yyyy-MM-dd")) }
    var error by remember { mutableStateOf("") }

    FullScreenModalScreen(
        title = "Custom Date Range",
        subtitle = "Filter dashboard & reports between two dates",
        onDismiss = onDismiss,
        bottomBar = {
            SkeuoButton("Cancel", onDismiss, modifier = Modifier.weight(1f))
            LiquidGlassButton("Apply", onClick = {
                val s = Formatters.parseFlexibleDate(startText)
                val e = Formatters.parseFlexibleDate(endText)
                if (s == null || e == null || e < s) error = "Enter valid dates (start <= end)."
                else onApply(s, e + 86399999L)
            }, modifier = Modifier.weight(1f))
        }
    ) {
        MilkyCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeuoTextField(startText, { startText = it }, "Start Date (YYYY-MM-DD)", placeholder = "2026-01-01")
                SkeuoTextField(endText, { endText = it }, "End Date (YYYY-MM-DD)", placeholder = "2026-12-31")
                if (error.isNotEmpty()) Text(error, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
