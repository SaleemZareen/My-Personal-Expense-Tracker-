package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.MoreRoute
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

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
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
    val settings by vm.settings.collectAsStateWithLifecycle()

    var showPinDialog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Settings & Security",
                subtitle = "Default currency: PKR (Rs.)",
                onBack = { vm.navigateBackFromMore() }
            )
        }

        item {
            var showProfileDialog by remember { mutableStateOf(false) }
            MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true, onClick = { showProfileDialog = true }) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LiquidOrbIcon(Icons.Rounded.Person, OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep, size = 46.dp, iconSize = 22.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(settings.profileName.ifBlank { "Personal Profile" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Text(settings.profileEmail.ifBlank { "Tap to edit name & email" }, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = GlassPurpleCore)
                }
            }
            if (showProfileDialog) {
                var pName by remember { mutableStateOf(settings.profileName) }
                var pEmail by remember { mutableStateOf(settings.profileEmail) }
                AlertDialog(
                    onDismissRequest = { showProfileDialog = false },
                    containerColor = MilkyWhite,
                    title = { Text("Edit Profile", fontWeight = FontWeight.Bold, color = InkPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SkeuoTextField(pName, { pName = it }, "Full Name")
                            SkeuoTextField(pEmail, { pEmail = it }, "Email Address")
                        }
                    },
                    confirmButton = {
                        LiquidGlassButton("Save", onClick = {
                            vm.setProfile(pName, pEmail)
                            showProfileDialog = false
                        })
                    },
                    dismissButton = { SkeuoButton("Cancel", { showProfileDialog = false }) }
                )
            }
        }

        item {
            GoogleBackupSettingsSection(vm = vm)
        }

        item {
            val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val countries = listOf("PK" to "Pakistan", "US" to "United States", "GB" to "United Kingdom", "AE" to "UAE", "SA" to "Saudi Arabia", "IN" to "India", "CA" to "Canada", "AU" to "Australia")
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
                Text("Decimal Places", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1, 2).forEach { dpCount ->
                        SkeuoChip("$dpCount", settings.decimalPlaces == dpCount, { vm.setDecimalPlaces(dpCount) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Number Format", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoChip("Pakistani (1,25,000)", settings.numberFormat == "PK", { vm.setNumberFormat("PK") })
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

        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Security & Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Theme Surface", style = MaterialTheme.typography.bodyLarge)
                        Text("Pure Milky White Skeuomorphic (Default)", style = MaterialTheme.typography.bodySmall)
                    }
                    SkeuoBadge("Locked White", GlassPurpleDeep, GlassPurpleSoft)
                }
                HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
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

        item {
            MilkyCard(cornerRadius = 22.dp) {
                Text("Quick Links & Data Management", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeuoButton("Categories", { vm.navigateMore(MoreRoute.CATEGORIES) }, modifier = Modifier.weight(1f))
                    SkeuoButton("Backup", { vm.navigateMore(MoreRoute.BACKUP) }, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                SkeuoButton(
                    text = "Reset / Clear All Local Data",
                    icon = Icons.Rounded.DeleteForever,
                    tint = ExpenseRed,
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Configure App PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            },
            confirmButton = {
                LiquidGlassButton("Save PIN", onClick = {
                    if (newPin.isNotEmpty() && newPin.length < 4) {
                        pinError = "PIN must be 4 to 6 digits (or leave blank to disable)."
                        return@LiquidGlassButton
                    }
                    vm.setPin(newPin)
                    showPinDialog = false
                })
            },
            dismissButton = { SkeuoButton("Cancel", { showPinDialog = false }) }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Clear All Local Data?") },
            text = { Text("This deletes all accounts, transactions, imports, budgets, goals, and debts stored on this device. Export a backup first.") },
            confirmButton = {
                LiquidGlassButton(
                    text = "Erase Everything",
                    accentStart = ExpenseRed,
                    accentEnd = ExpenseRed,
                    onClick = { vm.clearAllData(); confirmClear = false }
                )
            },
            dismissButton = { SkeuoButton("Cancel", { confirmClear = false }) }
        )
    }
}
