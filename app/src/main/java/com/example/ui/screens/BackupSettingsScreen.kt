package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MoreRoute
import com.example.util.Formatters
import com.example.util.SupportedCurrencies

@Composable
fun BackupRestoreScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    var encryptPassword by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }

    val jsonBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportJsonBackup(uri, encryptPassword.ifBlank { null })
    }
    val jsonRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restoreJsonBackup(uri, restorePassword.ifBlank { null }) { msg -> statusText = msg }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri)
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) vm.exportXlsx(uri)
    }

    val palette = LocalAppPalette.current
    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(palette.canvasTop, palette.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Backup & Restore",
                subtitle = "Local snapshots & optional encrypted Google Drive backup",
                onBack = { vm.navigateBackFromMore() }
            )
        }
        item {
            GoogleBackupSettingsSection(vm = vm)
        }
        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Local Database Snapshot", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "${accounts.size} accounts • ${categories.size} categories • ${transactions.size} transactions",
                    style = MaterialTheme.typography.bodySmall
                )
                if (settings.lastBackupAt.isNotBlank()) {
                    Text("Last backup: ${settings.lastBackupAt}", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
                }
                Spacer(modifier = Modifier.height(12.dp))
                SkeuoTextField(
                    value = encryptPassword,
                    onValueChange = { encryptPassword = it },
                    label = "Optional Encryption Passphrase (AES-256-GCM)",
                    placeholder = "Leave empty for plain JSON backup",
                    visualTransformation = PasswordVisualTransformation()
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassButton(
                    text = if (isBusy) "Creating Backup..." else "Export Full JSON Backup",
                    icon = Icons.Rounded.Save,
                    enabled = !isBusy,
                    onClick = { jsonBackupLauncher.launch("MyFinanceManager_Backup_${System.currentTimeMillis()}.json") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoButton("Export CSV", { csvLauncher.launch("MFM_All_${System.currentTimeMillis()}.csv") }, icon = Icons.Rounded.Description, modifier = Modifier.weight(1f))
                    SkeuoButton("Export XLSX", { xlsxLauncher.launch("MFM_All_${System.currentTimeMillis()}.xlsx") }, icon = Icons.Rounded.TableChart, modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Restore From Backup", style = MaterialTheme.typography.titleMedium)
                Text("Verifies SHA-256 checksum integrity before applying.", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoTextField(
                    value = restorePassword,
                    onValueChange = { restorePassword = it },
                    label = "Decryption Passphrase (if encrypted)",
                    placeholder = "Leave empty for unencrypted backup",
                    visualTransformation = PasswordVisualTransformation()
                )
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoButton(
                    text = "Choose Backup File to Restore",
                    icon = Icons.Rounded.Restore,
                    tint = GlassPurpleCore,
                    onClick = { jsonRestoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (statusText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(statusText, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()

    var showPinDialog by remember { mutableStateOf(false) }
    var showAddressDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val palette = LocalAppPalette.current
    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(palette.canvasTop, palette.canvasBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Settings & Security",
                subtitle = "Currency: ${settings.currencyCode} (${settings.currencySymbol}) • ${settings.decimalPlaces} decimal(s)",
                onBack = { vm.navigateBackFromMore() }
            )
        }

        // 1. Extended Profile Card (Edit Profile parity: Name, Email, Phone, DOB, Gender, User Type)
        item {
            var showProfileDialog by remember { mutableStateOf(false) }
            val metaLine = listOfNotNull(
                settings.profilePhone.takeIf { it.isNotBlank() },
                settings.profileUserType.takeIf { it.isNotBlank() },
                settings.profileDob.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true, onClick = { showProfileDialog = true }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LiquidOrbIcon(Icons.Rounded.Person, OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep, size = 46.dp, iconSize = 22.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(settings.profileName.ifBlank { "Personal Profile" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Text(settings.profileEmail.ifBlank { "Tap to edit profile details" }, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        if (metaLine.isNotBlank()) {
                            Text(metaLine, style = MaterialTheme.typography.labelSmall, color = GlassPurpleCore)
                        }
                    }
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = GlassPurpleCore)
                }
            }
            if (showProfileDialog) {
                var pName by remember { mutableStateOf(settings.profileName) }
                var pEmail by remember { mutableStateOf(settings.profileEmail) }
                var pPhone by remember { mutableStateOf(settings.profilePhone) }
                var pDob by remember { mutableStateOf(settings.profileDob) }
                var pGender by remember { mutableStateOf(settings.profileGender) }
                var pUserType by remember { mutableStateOf(settings.profileUserType) }
                val userTypes = listOf("Salaried", "Business", "Freelancer", "Student", "Homemaker", "Other")
                FullScreenModalScreen(
                    title = "Edit Profile",
                    subtitle = "Personal details stored locally on this device",
                    onDismiss = { showProfileDialog = false },
                    bottomBar = {
                        SkeuoButton("Cancel", { showProfileDialog = false }, modifier = Modifier.weight(1f))
                        LiquidGlassButton("Save", onClick = {
                            vm.setProfileDetails(pName, pEmail, pPhone, pDob, pGender, pUserType)
                            showProfileDialog = false
                        }, modifier = Modifier.weight(1f))
                    }
                ) {
                    MilkyCard(cornerRadius = 22.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SkeuoTextField(pName, { pName = it }, "Full Name")
                            SkeuoTextField(pEmail, { pEmail = it }, "Email Address", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                            SkeuoTextField(pPhone, { pPhone = it }, "Phone Number", placeholder = "+92 300 1234567", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                            SkeuoTextField(pDob, { pDob = it }, "Date of Birth", placeholder = "e.g., 14 Aug 1995")
                            Text("Gender", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Male", "Female", "Other").forEach { g ->
                                    SkeuoChip(g, pGender == g, { pGender = g })
                                }
                            }
                            Text("User Type", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(userTypes) { t ->
                                    SkeuoChip(t, pUserType == t, { pUserType = t })
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Google Account & Drive Backup (unchanged)
        item {
            GoogleBackupSettingsSection(vm = vm)
        }

        // 3. Currency, Financial Year, Country, Decimal Places (0..3 with live format preview), Number & Date Format
        item {
            val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val countries = listOf("PK" to "Pakistan", "US" to "United States", "GB" to "United Kingdom", "AE" to "UAE", "SA" to "Saudi Arabia", "IN" to "India", "CA" to "Canada", "AU" to "Australia")
            val previewFormat = remember(settings.currencySymbol, settings.numberFormat, settings.decimalPlaces) {
                Formatters.formatAmountWithPrecision(
                    value = 125000.5,
                    symbol = settings.currencySymbol,
                    numberFormat = settings.numberFormat,
                    decimalPlaces = settings.decimalPlaces,
                    stripZeroDecimals = false
                )
            }
            MilkyCard(cornerRadius = 22.dp) {
                Text("Currency", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SupportedCurrencies.list) { curr ->
                        SkeuoChip(
                            label = "${curr.code} (${curr.symbol})",
                            selected = settings.currencyCode == curr.code,
                            onClick = { vm.setCurrency(curr.code, curr.symbol) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Financial Year (Starting Month)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(12) { idx ->
                        val m = idx + 1
                        SkeuoChip(monthNames[idx], settings.financialYearStartMonth == m, { vm.setFinancialYearStartMonth(m) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Country", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(countries) { (code, label) ->
                        SkeuoChip("$code • $label", settings.countryCode == code, { vm.setCountryCode(code) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Decimal Places", style = MaterialTheme.typography.titleMedium)
                    SkeuoBadge("Preview: $previewFormat", GlassPurpleDeep, GlassPurpleSoft)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1, 2, 3).forEach { dpCount ->
                        SkeuoChip(
                            "$dpCount",
                            settings.decimalPlaces == dpCount,
                            { vm.setDecimalPlaces(dpCount) },
                            modifier = Modifier.testTag("decimal_places_chip_$dpCount")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Number Format", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoChip("Pakistani (125,000)", settings.numberFormat == "PK", { vm.setNumberFormat("PK") })
                    SkeuoChip("Intl (125,000)", settings.numberFormat == "INTL", { vm.setNumberFormat("INTL") })
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Date Format", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "MM/dd/yyyy")) { pat ->
                        SkeuoChip(pat, settings.dateFormat == pat, { vm.setDateFormat(pat) })
                    }
                }
            }
        }

        // 4. Notifications, Location Services, Saved Address & Balance Privacy
        item {
            val savedAddress = listOf(settings.addressStreet, settings.addressArea, settings.addressCity)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            MilkyCard(cornerRadius = 22.dp) {
                Text("Notifications, Privacy & Location", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSwitchRow(
                    title = "App Notifications",
                    subtitle = "Show bill, budget, and account alerts",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = {
                        vm.setNotificationPreferences(it, settings.budgetAlertsEnabled, settings.reminderAutoPostEnabled)
                    },
                    testTag = "switch_notifications"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Budget Overspend Alerts",
                    subtitle = "Flag categories exceeding spending limits",
                    checked = settings.budgetAlertsEnabled,
                    onCheckedChange = {
                        vm.setNotificationPreferences(settings.notificationsEnabled, it, settings.reminderAutoPostEnabled)
                    },
                    testTag = "switch_budget_alerts"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Reminder Auto-Posting",
                    subtitle = "Allow due reminders to flag for automatic posting",
                    checked = settings.reminderAutoPostEnabled,
                    onCheckedChange = {
                        vm.setNotificationPreferences(settings.notificationsEnabled, settings.budgetAlertsEnabled, it)
                    },
                    testTag = "switch_reminder_autopost"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Hide Balances on Dashboard",
                    subtitle = "Mask financial amounts with dots for privacy",
                    checked = settings.hideBalances,
                    onCheckedChange = { vm.toggleHideBalances() },
                    testTag = "switch_hide_balances"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Location Tagging Preference",
                    subtitle = "Opt-in place labels when adding transactions (local only)",
                    checked = settings.locationTaggingEnabled,
                    onCheckedChange = { vm.setLocationTaggingEnabled(it) },
                    testTag = "switch_location_services"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("My Address / Location", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            savedAddress.ifBlank { "Add your home city, area & address (stored locally)" },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    SkeuoButton(
                        text = if (savedAddress.isBlank()) "Add" else "Edit",
                        onClick = { showAddressDialog = true },
                        height = 40.dp,
                        modifier = Modifier.testTag("settings_edit_address_button")
                    )
                }
            }
        }

        // 5. Manage Dashboard (show/hide Dashboard modules)
        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Manage Dashboard", style = MaterialTheme.typography.titleMedium)
                Text("Choose which sections appear on your Home Dashboard", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSwitchRow(
                    title = "Accounts Overview Card",
                    subtitle = "Show 'What You Have' balance grid",
                    checked = settings.dashShowAccounts,
                    onCheckedChange = {
                        vm.setDashboardSections(settings.dashShowOverview, it, settings.dashShowExpenseBreakdown, settings.dashShowIncomeBreakdown, settings.dashShowBudgets, settings.dashShowRecentTransactions)
                    },
                    testTag = "switch_dash_accounts"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Spending Overview (Pie Chart)",
                    subtitle = "Show period spending breakdown chart",
                    checked = settings.dashShowOverview,
                    onCheckedChange = {
                        vm.setDashboardSections(it, settings.dashShowAccounts, settings.dashShowExpenseBreakdown, settings.dashShowIncomeBreakdown, settings.dashShowBudgets, settings.dashShowRecentTransactions)
                    },
                    testTag = "switch_dash_overview"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Recent Transactions",
                    subtitle = "Show latest 5 transactions card",
                    checked = settings.dashShowRecentTransactions,
                    onCheckedChange = {
                        vm.setDashboardSections(settings.dashShowOverview, settings.dashShowAccounts, settings.dashShowExpenseBreakdown, settings.dashShowIncomeBreakdown, settings.dashShowBudgets, it)
                    },
                    testTag = "switch_dash_recent"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Your Budget",
                    subtitle = "Show active budgets summary card",
                    checked = settings.dashShowBudgets,
                    onCheckedChange = {
                        vm.setDashboardSections(settings.dashShowOverview, settings.dashShowAccounts, settings.dashShowExpenseBreakdown, settings.dashShowIncomeBreakdown, it, settings.dashShowRecentTransactions)
                    },
                    testTag = "switch_dash_budgets"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Account & Net Worth Summary",
                    subtitle = "Show Cash/Bank/Wallet & distribution bar",
                    checked = settings.dashShowExpenseBreakdown,
                    onCheckedChange = {
                        vm.setDashboardSections(settings.dashShowOverview, settings.dashShowAccounts, it, settings.dashShowIncomeBreakdown, settings.dashShowBudgets, settings.dashShowRecentTransactions)
                    },
                    testTag = "switch_dash_networth"
                )
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                SettingsSwitchRow(
                    title = "Income vs Expenses & Trends",
                    subtitle = "Show 6-month bar & net worth trend charts",
                    checked = settings.dashShowIncomeBreakdown,
                    onCheckedChange = {
                        vm.setDashboardSections(settings.dashShowOverview, settings.dashShowAccounts, settings.dashShowExpenseBreakdown, it, settings.dashShowBudgets, settings.dashShowRecentTransactions)
                    },
                    testTag = "switch_dash_trends"
                )
            }
        }

        // 6. Security & Theme
        item {
            val activeTheme = AppThemeOption.fromId(settings.appTheme)
            val palette = LocalAppPalette.current
            MilkyCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("App Theme & Security", style = MaterialTheme.typography.titleMedium)
                    SkeuoBadge(activeTheme.label, palette.accentDeep, palette.accentSoft)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Choose a color theme for surfaces, cards & accents",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AppThemeOption.entries) { option ->
                        val selected = option.id == activeTheme.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) palette.accentSoft else Color.Transparent)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) option.previewSwatch else palette.divider,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { vm.setAppTheme(option.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .widthIn(min = 76.dp)
                                .testTag("theme_option_${option.id.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(option.previewBg)
                                    .border(3.dp, option.previewSwatch, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${option.label} selected",
                                        tint = if (option.isDark) Color.White else option.previewSwatch,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(option.previewSwatch)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) palette.accentDeep else palette.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
                HorizontalDivider(color = palette.divider, modifier = Modifier.padding(vertical = 12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App PIN Lock", style = MaterialTheme.typography.bodyLarge)
                        Text(if (settings.pinHash.isBlank()) "Disabled" else "Enabled (Salted PBKDF2 hash)", style = MaterialTheme.typography.bodySmall)
                    }
                    SkeuoButton(if (settings.pinHash.isBlank()) "Enable" else "Change/Off", { showPinDialog = true }, height = 40.dp)
                }
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Demo Mode", style = MaterialTheme.typography.bodyLarge)
                        Text("Isolated sample data — never mixes with imports", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.demoModeEnabled,
                        onCheckedChange = { vm.toggleDemoMode(it) }
                    )
                }
            }
        }

        // 7. Export, Share & Data Management
        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Export, Share & Data Management", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoButton("Categories", { vm.navigateMore(MoreRoute.CATEGORIES) }, modifier = Modifier.weight(1f))
                    SkeuoButton("Export / Backup", { vm.navigateMore(MoreRoute.BACKUP) }, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                SkeuoButton(
                    text = "Replay Welcome Tour & Sign-In",
                    icon = Icons.Rounded.Slideshow,
                    tint = GlassPurpleDeep,
                    onClick = { vm.setOnboardingCompleted(false) },
                    modifier = Modifier.fillMaxWidth().testTag("settings_replay_welcome_button")
                )
                Spacer(modifier = Modifier.height(8.dp))
                SkeuoButton(
                    text = "Share My Finance Manager",
                    icon = Icons.Rounded.Share,
                    tint = IncomeGreen,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "I track my accounts, budgets, debts, and reports offline using My Finance Manager."
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share App"))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoButton(
                    text = "Wipe All Local Data",
                    icon = Icons.Rounded.DeleteForever,
                    tint = ExpenseRed,
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showAddressDialog) {
        var city by remember { mutableStateOf(settings.addressCity) }
        var area by remember { mutableStateOf(settings.addressArea) }
        var street by remember { mutableStateOf(settings.addressStreet) }
        FullScreenModalScreen(
            title = "My Address / Location",
            subtitle = "Saved locally on your device",
            onDismiss = { showAddressDialog = false },
            bottomBar = {
                SkeuoButton("Cancel", { showAddressDialog = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save", onClick = {
                    vm.setAddress(city, area, street)
                    showAddressDialog = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeuoTextField(city, { city = it }, "City", placeholder = "e.g., Karachi / Lahore")
                    SkeuoTextField(area, { area = it }, "Area / Sector", placeholder = "e.g., DHA Phase 6")
                    SkeuoTextField(street, { street = it }, "Street Address", placeholder = "House #, Block / Street")
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf("") }
        FullScreenModalScreen(
            title = "Configure App PIN",
            subtitle = "Salted PBKDF2 hash stored locally",
            onDismiss = { showPinDialog = false },
            bottomBar = {
                SkeuoButton("Cancel", { showPinDialog = false }, modifier = Modifier.weight(1f))
                LiquidGlassButton("Save PIN", onClick = {
                    if (newPin.isNotEmpty() && newPin.length < 4) {
                        pinError = "PIN must be 4 to 6 digits (or leave blank to disable)."
                        return@LiquidGlassButton
                    }
                    vm.setPin(newPin)
                    showPinDialog = false
                }, modifier = Modifier.weight(1f))
            }
        ) {
            MilkyCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Protect your financial records on this device with a 4–6 digit PIN lock. Leave blank and tap Save PIN to disable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    SkeuoTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) { newPin = it; pinError = "" } },
                        label = "4–6 Digit PIN (blank to disable)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (pinError.isNotEmpty()) {
                        Text(pinError, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        FullScreenInfoDialog(
            title = "Clear All Local Data?",
            icon = Icons.Rounded.DeleteForever,
            accentColor = ExpenseRed,
            primaryAccent = ExpenseRed,
            onDismiss = { confirmClear = false },
            primaryLabel = "Erase Everything",
            onPrimary = { vm.clearAllData(); confirmClear = false },
            secondaryLabel = "Cancel"
        ) {
            Text(
                "This deletes all accounts, transactions, imports, budgets, goals, and debts stored on this device. Export a backup first.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
