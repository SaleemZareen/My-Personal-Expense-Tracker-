package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.ContactEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MoreRoute
import kotlinx.coroutines.launch

import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
        )
        setContent {
            val vm: FinanceViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val palette = paletteForTheme(settings.appTheme)
            SideEffect {
                val barColor = palette.canvasTop.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (palette.isDark) SystemBarStyle.dark(barColor) else SystemBarStyle.light(barColor, barColor),
                    navigationBarStyle = if (palette.isDark) SystemBarStyle.dark(barColor) else SystemBarStyle.light(barColor, barColor)
                )
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !palette.isDark
                    isAppearanceLightNavigationBars = !palette.isDark
                }
            }
            MyFinanceManagerTheme(themeId = settings.appTheme) {
                MyFinanceManagerApp(vm)
            }
        }
    }
}

@Composable
private fun MyFinanceManagerApp(vm: FinanceViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isUnlocked by vm.isUnlocked.collectAsStateWithLifecycle()
    val settingsLoaded by vm.settingsLoaded.collectAsStateWithLifecycle()

    val palette = LocalAppPalette.current
    if (!settingsLoaded) {
        Box(modifier = Modifier.fillMaxSize().background(palette.canvasTop))
        return
    }

    if (!isUnlocked) {
        PinLockScreen(onUnlock = { vm.unlockWithPin(it) })
        return
    }

    if (!settings.hasCompletedOnboarding) {
        WelcomeWalkthroughScreen(vm = vm)
        return
    }

    MainAppScaffold(vm = vm, settings = settings)
}

@Composable
private fun MainAppScaffold(
    vm: FinanceViewModel,
    settings: com.example.data.local.UserSettings
) {
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val moreRoute by vm.moreRoute.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val contacts by vm.contacts.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val budgetStatuses by vm.budgetStatuses.collectAsStateWithLifecycle()
    val recurringRules by vm.recurringRules.collectAsStateWithLifecycle()
    val quickAddType by vm.quickAddType.collectAsStateWithLifecycle()
    val quickAddIsAtm by vm.quickAddIsAtm.collectAsStateWithLifecycle()
    val selectedAccountLedgerId by vm.selectedAccountLedgerId.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        vm.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    val unreadAlertsCount = remember(reminders, budgetStatuses, recurringRules) {
        val now = System.currentTimeMillis()
        reminders.count { !it.isCompleted && it.dateMillis <= now + 86_400_000L * 3 } +
            budgetStatuses.count { it.isOverspent || it.progress >= 0.85f } +
            recurringRules.count { it.isActive && it.nextDueDateMillis <= now + 86_400_000L * 3 }
    }

    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val navItems = remember {
        listOf(
            NavDestinationItem(MainTab.HOME.id, "Home", Icons.Outlined.Home, Icons.Rounded.Home),
            NavDestinationItem(MainTab.TRANSACTIONS.id, "Ledger", Icons.Outlined.ReceiptLong, Icons.Rounded.ReceiptLong),
            NavDestinationItem(MainTab.ACCOUNTS.id, "Accounts", Icons.Outlined.AccountBalanceWallet, Icons.Rounded.AccountBalanceWallet),
            NavDestinationItem(MainTab.REPORTS.id, "Reports", Icons.Outlined.Assessment, Icons.Rounded.Assessment)
        )
    }
    val activeDrawerNavId = when {
        selectedTab == MainTab.MORE && moreRoute != MoreRoute.HUB -> "more_${moreRoute.name}"
        else -> "tab_${selectedTab.id}"
    }

    val isDrawerFullyClosed = drawerState.currentValue == DrawerValue.Closed &&
        drawerState.targetValue == DrawerValue.Closed &&
        !drawerState.isAnimationRunning

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color(0x331E293B),
        gesturesEnabled = !settings.drawerPinned,
        drawerContent = {
            AppDrawerContent(
                settings = settings,
                activeNavId = activeDrawerNavId,
                unreadAlertsCount = unreadAlertsCount,
                onNavigateTab = { tab ->
                    vm.selectTab(tab)
                },
                onNavigateMore = { route ->
                    vm.navigateMore(route)
                },
                onTogglePin = {
                    vm.toggleDrawerPinned()
                },
                onCloseDrawer = {
                    scope.launch {
                        if (drawerState.isOpen || drawerState.targetValue == DrawerValue.Open) {
                            drawerState.close()
                        }
                    }
                },
                isClosed = isDrawerFullyClosed
            )
        }
    ) {
        val palette = LocalAppPalette.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvasTop)
        ) {
            val isExpanded = maxWidth >= 700.dp

            Scaffold(
                containerColor = palette.canvasTop,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = palette.inkPrimary,
                            contentColor = palette.canvasTop,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                },
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                bottomBar = {
                    if (!isExpanded) {
                        SkeuoBottomBar(
                            items = navItems,
                            selectedId = selectedTab.id,
                            onSelect = { id ->
                                MainTab.entries.firstOrNull { it.id == id }?.let { vm.selectTab(it) }
                            },
                            onCenterAction = { vm.openQuickAdd(TransactionType.EXPENSE) },
                            centerActionIcon = Icons.Rounded.Add,
                            centerActionDescription = "Add Transaction"
                        )
                    }
                }
            ) { innerPadding ->
                val freezeDashboardHeader = settings.drawerPinned
                val pinnedStartPad = if (settings.drawerPinned) 6.dp else 14.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvasTop)
                        .padding(innerPadding)
                ) {
                    if (freezeDashboardHeader) {
                        DashboardHeaderBar(
                            hideBalances = settings.hideBalances,
                            demoModeEnabled = settings.demoModeEnabled,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onToggleHideBalances = { vm.toggleHideBalances() },
                            onOpenSettings = { vm.navigateMore(MoreRoute.SETTINGS) },
                            modifier = Modifier
                                .background(palette.canvasTop)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                        HorizontalDivider(color = palette.divider)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(palette.canvasTop)
                    ) {
                        if (settings.drawerPinned) {
                            PinnedSideNavBar(
                                settings = settings,
                                activeNavId = activeDrawerNavId,
                                unreadAlertsCount = unreadAlertsCount,
                                onNavigateTab = { vm.selectTab(it) },
                                onNavigateMore = { vm.navigateMore(it) },
                                onUnpin = { vm.setDrawerPinned(false) }
                            )
                        } else if (isExpanded) {
                            SkeuoNavRail(
                                items = navItems,
                                selectedId = selectedTab.id,
                                onSelect = { id ->
                                    MainTab.entries.firstOrNull { it.id == id }?.let { vm.selectTab(it) }
                                },
                                onCenterAction = { vm.openQuickAdd(TransactionType.EXPENSE) },
                                centerActionIcon = Icons.Rounded.Add
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(palette.canvasTop),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentMod = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)

                            Crossfade(targetState = selectedTab to moreRoute, label = "tabCrossfade") { (tab, route) ->
                                when (tab) {
                                    MainTab.HOME -> DashboardScreen(
                                        vm = vm,
                                        onOpenTransactionDetail = { detailTx = it },
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        showHeader = !freezeDashboardHeader,
                                        contentStartPadding = pinnedStartPad,
                                        modifier = contentMod
                                    )
                                    MainTab.TRANSACTIONS -> TransactionsScreen(
                                        vm = vm,
                                        onOpenTransactionDetail = { detailTx = it },
                                        contentStartPadding = if (settings.drawerPinned) 6.dp else 16.dp,
                                        modifier = contentMod
                                    )
                                    MainTab.ACCOUNTS -> AccountsScreen(
                                        vm = vm,
                                        onOpenTransactionDetail = { detailTx = it },
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        showMenuButton = !freezeDashboardHeader,
                                        contentStartPadding = if (settings.drawerPinned) 6.dp else 16.dp,
                                        modifier = contentMod
                                    )
                                    MainTab.REPORTS -> ReportsScreen(
                                        vm = vm,
                                        contentStartPadding = if (settings.drawerPinned) 6.dp else 16.dp,
                                        modifier = contentMod
                                    )
                                    MainTab.MORE -> when (route) {
                                        MoreRoute.HUB -> MoreHubScreen(vm, modifier = contentMod)
                                        MoreRoute.CATEGORIES -> CategoriesScreen(vm, modifier = contentMod)
                                        MoreRoute.BUDGETS -> BudgetsScreen(vm, modifier = contentMod)
                                        MoreRoute.GOALS -> GoalsScreen(vm, modifier = contentMod)
                                        MoreRoute.DEBTS -> DebtsScreen(vm, modifier = contentMod)
                                        MoreRoute.RECURRING -> RecurringScreen(vm, modifier = contentMod)
                                        MoreRoute.CONTACTS -> ContactsScreen(vm, modifier = contentMod)
                                        MoreRoute.REMINDERS -> RemindersScreen(vm, modifier = contentMod)
                                        MoreRoute.EVENTS -> EventsScreen(vm, modifier = contentMod)
                                        MoreRoute.INVESTMENTS -> InvestmentsScreen(vm, modifier = contentMod)
                                        MoreRoute.TRAVEL_MODE -> TravelModeScreen(vm, modifier = contentMod)
                                        MoreRoute.NOTIFICATIONS -> NotificationsScreen(vm, modifier = contentMod)
                                        MoreRoute.MIGRATION -> MigrationCenterScreen(vm, modifier = contentMod)
                                        MoreRoute.BACKUP -> BackupRestoreScreen(vm, modifier = contentMod)
                                        MoreRoute.SETTINGS -> SettingsScreen(vm, modifier = contentMod)
                                        MoreRoute.ABOUT -> AboutHelpScreen(vm, modifier = contentMod)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        BackHandler(enabled = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open) {
            scope.launch { drawerState.close() }
        }
        BackHandler(
            enabled = !(drawerState.isOpen || drawerState.targetValue == DrawerValue.Open) &&
                selectedTab != MainTab.HOME &&
                !(selectedTab == MainTab.MORE && moreRoute != MoreRoute.HUB)
        ) {
            vm.selectTab(MainTab.HOME)
        }
    }

    // Full-Screen Account Ledger / Statement (opened directly from Dashboard or All Accounts)
    selectedAccountLedgerId?.let { accId ->
        AccountStatementFullScreen(
            accountId = accId,
            vm = vm,
            onDismiss = { vm.dismissAccountLedger() },
            onOpenTransactionDetail = { detailTx = it }
        )
    }

    // Add / Edit Transaction Modal
    if (quickAddType != null || editingTx != null) {
        TransactionEditorDialog(
            initialType = quickAddType ?: editingTx?.type ?: TransactionType.EXPENSE,
            existing = editingTx,
            accounts = accounts,
            categories = categories,
            contacts = contacts,
            events = events,
            currencySymbol = settings.currencySymbol,
            isAtmPreset = quickAddIsAtm,
            onDismiss = {
                vm.dismissQuickAdd()
                editingTx = null
            },
            onSave = { tx, splits ->
                vm.saveTransaction(tx, splits)
                vm.dismissQuickAdd()
                editingTx = null
            },
            onCreateQuickAccount = { name ->
                vm.saveAccount(AccountEntity(name = name, type = AccountType.CASH, currency = settings.currencyCode))
            },
            onCreateQuickPerson = { name ->
                vm.saveContact(ContactEntity(name = name))
            },
            onSavePeopleAction = { action, amount, accountId, personName, contactId, desc, dateMs ->
                vm.recordPeopleAction(action, amount, accountId, personName, contactId, desc, dateMs)
            },
            onCreateRecurringRule = { rule ->
                vm.saveRecurringRule(rule)
            }
        )
    }

    // Transaction Detail Modal
    detailTx?.let { tx ->
        val accMap = accounts.associateBy { it.id }
        val catMap = categories.associateBy { it.id }
        TransactionDetailDialog(
            tx = tx,
            accountName = accMap[tx.accountId]?.let { com.example.ui.screens.accountDisplayName(it) } ?: "Account",
            toAccountName = tx.toAccountId?.let { accMap[it]?.let { a -> com.example.ui.screens.accountDisplayName(a) } },
            categoryName = tx.categoryId?.let { catMap[it]?.name } ?: "Uncategorized",
            currencySymbol = settings.currencySymbol,
            numberFormat = settings.numberFormat,
            dateFormat = settings.dateFormat,
            account = accMap[tx.accountId],
            toAccount = tx.toAccountId?.let { accMap[it] },
            category = tx.categoryId?.let { catMap[it] },
            onDismiss = { detailTx = null },
            onEdit = {
                editingTx = tx
                detailTx = null
            },
            onDuplicate = {
                vm.duplicateTransaction(tx)
                detailTx = null
            },
            onDelete = {
                vm.deleteTransaction(tx)
                detailTx = null
            }
        )
    }
}

@Composable
private fun LiquidGlassFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        shape = CircleShape,
        containerColor = Color.Transparent,
        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
        modifier = modifier
            .size(62.dp)
            .shadow(14.dp, CircleShape, ambientColor = ShadowPurpleGlow, spotColor = ShadowPurpleGlow)
            .clip(CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
    ) {
        LiquidOrbIcon(
            icon = Icons.Rounded.Add,
            lightColor = OrbPurpleLight,
            coreColor = OrbPurpleCore,
            deepColor = OrbPurpleDeep,
            size = 62.dp,
            iconSize = 28.dp,
            contentDescription = "Add Transaction"
        )
    }
}

@Composable
private fun PinLockScreen(onUnlock: (String) -> Boolean) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier.fillMaxSize().background(palette.canvasTop).padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        MilkyCard(cornerRadius = 26.dp, modifier = Modifier.widthIn(max = 360.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = palette.accent, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("My Finance Manager", style = MaterialTheme.typography.headlineSmall)
                Text("Enter your local PIN to unlock", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(16.dp))
                SkeuoTextField(
                    value = pin,
                    onValueChange = { pin = it; err = "" },
                    label = "PIN",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                if (err.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(err, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassButton(
                    text = "Unlock",
                    onClick = {
                        if (!onUnlock(pin)) {
                            err = "Incorrect PIN. Try again."
                            pin = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
