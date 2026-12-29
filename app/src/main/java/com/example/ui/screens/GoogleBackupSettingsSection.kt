package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.example.data.backup.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.Formatters
import kotlinx.coroutines.launch

private enum class PendingDriveAction { NONE, BACKUP, LIST_FOR_RESTORE, REENCRYPT_PASSWORD }

@Composable
fun GoogleBackupSettingsSection(
    vm: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val settings by vm.settings.collectAsStateWithLifecycle()
    val driveBackups by vm.driveBackups.collectAsStateWithLifecycle()
    val driveBusy by vm.driveBusy.collectAsStateWithLifecycle()
    val driveStatus by vm.driveStatus.collectAsStateWithLifecycle()

    var pendingAction by remember { mutableStateOf(PendingDriveAction.NONE) }
    var pendingBackupPassword by remember { mutableStateOf("") }
    var pendingOldPwdForReencrypt by remember { mutableStateOf("") }
    var pendingNewPwdForReencrypt by remember { mutableStateOf("") }

    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showConfirmBackupPasswordDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var confirmRestoreItem by remember { mutableStateOf<DriveBackupItem?>(null) }
    var showSetupHelp by remember { mutableStateOf(false) }

    val isSignedIn = settings.googleAccountId.isNotBlank()
    val isConfigured = remember { vm.isGoogleAuthConfigured }
    val hasBackupPassword = settings.backupPasswordVerifier.isNotBlank()
    val history = remember(settings.backupHistoryJson) { DriveBackupCoordinator.parseHistory(settings.backupHistoryJson) }

    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val token = GoogleAuthManager.extractTokenFromConsentResult(context, result.data)
        val action = pendingAction
        pendingAction = PendingDriveAction.NONE
        if (token.isNullOrBlank()) {
            pendingBackupPassword = ""
            pendingOldPwdForReencrypt = ""
            pendingNewPwdForReencrypt = ""
            vm.reportDriveMessage("Google Drive authorization was cancelled or denied.")
            return@rememberLauncherForActivityResult
        }
        when (action) {
            PendingDriveAction.BACKUP -> {
                val pwd = pendingBackupPassword
                pendingBackupPassword = ""
                if (pwd.isNotBlank()) vm.backupNowToDrive(token, pwd)
            }
            PendingDriveAction.LIST_FOR_RESTORE -> {
                showRestoreDialog = true
                vm.refreshDriveBackups(token)
            }
            PendingDriveAction.REENCRYPT_PASSWORD -> {
                val oldPwd = pendingOldPwdForReencrypt
                val newPwd = pendingNewPwdForReencrypt
                pendingOldPwdForReencrypt = ""
                pendingNewPwdForReencrypt = ""
                scope.launch {
                    vm.changeBackupEncryptionPassword(oldPwd, newPwd, newPwd, token)
                }
            }
            PendingDriveAction.NONE -> Unit
        }
    }

    fun launchAuthorizedDriveAction(action: PendingDriveAction) {
        if (!isSignedIn) {
            vm.reportDriveMessage("Sign in with Google first to use Google Drive backup.")
            return
        }
        val accountEmail = settings.googleEmail.ifBlank { settings.googleAccountId }
        scope.launch {
            when (val auth = GoogleAuthManager.authorizeDriveFileScope(context, accountEmail)) {
                is DriveAuthResult.Authorized -> {
                    when (action) {
                        PendingDriveAction.BACKUP -> {
                            val pwd = pendingBackupPassword
                            pendingBackupPassword = ""
                            if (pwd.isNotBlank()) vm.backupNowToDrive(auth.accessToken, pwd)
                        }
                        PendingDriveAction.LIST_FOR_RESTORE -> {
                            showRestoreDialog = true
                            vm.refreshDriveBackups(auth.accessToken)
                        }
                        PendingDriveAction.REENCRYPT_PASSWORD -> {
                            val oldPwd = pendingOldPwdForReencrypt
                            val newPwd = pendingNewPwdForReencrypt
                            pendingOldPwdForReencrypt = ""
                            pendingNewPwdForReencrypt = ""
                            vm.changeBackupEncryptionPassword(oldPwd, newPwd, newPwd, auth.accessToken)
                        }
                        PendingDriveAction.NONE -> Unit
                    }
                }
                is DriveAuthResult.NeedsConsent -> {
                    pendingAction = action
                    consentLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                }
                is DriveAuthResult.Error -> {
                    pendingBackupPassword = ""
                    pendingOldPwdForReencrypt = ""
                    pendingNewPwdForReencrypt = ""
                    vm.reportDriveMessage(auth.message)
                }
            }
        }
    }

    fun triggerGoogleSignIn(switchAccount: Boolean = false) {
        val hostActivity = activity ?: run {
            vm.reportDriveMessage("Unable to open Google Sign-In from this screen.")
            return
        }
        scope.launch {
            if (switchAccount) {
                GoogleAuthManager.signOut(context)
            }
            when (val res = GoogleAuthManager.signInWithGoogle(hostActivity)) {
                is GoogleSignInResult.Success -> vm.onGoogleSignedIn(res.profile)
                is GoogleSignInResult.NotConfigured -> showSetupHelp = true
                is GoogleSignInResult.Cancelled -> vm.reportDriveMessage("Google Sign-In cancelled.")
                is GoogleSignInResult.Error -> vm.reportDriveMessage(res.message)
            }
        }
    }

    MilkyCard(cornerRadius = 22.dp, showGlossSwoosh = true, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                LiquidOrbIcon(
                    icon = Icons.Rounded.CloudUpload,
                    lightColor = OrbPurpleLight,
                    coreColor = GlassPurpleCore,
                    deepColor = OrbPurpleDeep,
                    size = 42.dp,
                    iconSize = 21.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        "Google Account & Drive Backup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    Text(
                        "Cross-device portable AES-256-GCM encryption (drive.file)",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }
            if (!isConfigured) {
                SkeuoBadge("Setup", WarningAmber, WarningAmberSoft)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Portable Cross-Device Encryption Status & Recovery Password Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (hasBackupPassword) Color(0xFFEAF7F0) else Color(0xFFFFF8EB))
                .border(
                    1.dp,
                    if (hasBackupPassword) IncomeGreen.copy(alpha = 0.28f) else WarningAmber.copy(alpha = 0.35f),
                    RoundedCornerShape(16.dp)
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (hasBackupPassword) Icons.Rounded.VerifiedUser else Icons.Rounded.Password,
                    contentDescription = "Encryption status",
                    tint = if (hasBackupPassword) IncomeGreen else WarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        if (hasBackupPassword) "Cross-Device Encryption Ready" else "Backup Password Not Set",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    Text(
                        if (hasBackupPassword) {
                            "PBKDF2-HMAC-SHA256 + AES-256-GCM (works on any phone with your password)"
                        } else {
                            "Required so backups can be decrypted & restored on a new device"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = InkSecondary
                    )
                }
            }
            SkeuoBadge(
                text = if (hasBackupPassword) "V2 Portable" else "Required",
                color = if (hasBackupPassword) IncomeGreen else WarningAmber,
                backgroundColor = Color.White
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hasBackupPassword) {
                SkeuoButton(
                    text = "Set Backup Password",
                    icon = Icons.Rounded.Lock,
                    tint = GlassPurpleDeep,
                    height = 42.dp,
                    onClick = { showSetPasswordDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("set_backup_password_button")
                )
            } else {
                SkeuoButton(
                    text = "Change Backup Password",
                    icon = Icons.Rounded.Edit,
                    tint = GlassPurpleDeep,
                    height = 40.dp,
                    onClick = { showChangePasswordDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("change_backup_password_button")
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Warning: Your recovery password is never sent to Google or any server. Losing it may make encrypted cloud backups unrecoverable.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = InkMuted
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (!isSignedIn) {
            Text(
                "Your financial data always stays stored locally on this device. Sign in with Google only if you want optional encrypted backups inside your personal Google Drive folder (\"My Finance Manager\").",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassButton(
                text = "Sign in with Google",
                icon = Icons.Rounded.AccountCircle,
                onClick = { triggerGoogleSignIn(switchAccount = false) },
                modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button")
            )
            if (!isConfigured) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Google Cloud OAuth setup required before live sign-in. Tap for checklist.",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlassPurpleCore,
                    modifier = Modifier.clickable { showSetupHelp = true }.padding(vertical = 4.dp)
                )
            }
        } else {
            // Connected Google Account Profile Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF6F8FC))
                    .border(1.dp, PearlBorderSubtle, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (settings.googlePhotoUrl.startsWith("https://")) {
                    SubcomposeAsyncImage(
                        model = settings.googlePhotoUrl,
                        contentDescription = "Google profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(CircleShape),
                        error = {
                            LiquidOrbIcon(Icons.Rounded.Person, OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep, size = 44.dp, iconSize = 22.dp)
                        }
                    )
                } else {
                    LiquidOrbIcon(Icons.Rounded.Person, OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep, size = 44.dp, iconSize = 22.dp)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        settings.googleDisplayName.ifBlank { "Google Account" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                    Text(
                        settings.googleEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                SkeuoBadge("Connected", IncomeGreen, Color(0xFFEAF7F0))
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeuoButton(
                    text = "Change Account",
                    icon = Icons.Rounded.SwitchAccount,
                    height = 40.dp,
                    onClick = { triggerGoogleSignIn(switchAccount = true) },
                    modifier = Modifier.weight(1f).testTag("google_switch_account_button")
                )
                SkeuoButton(
                    text = "Sign Out",
                    icon = Icons.Rounded.Logout,
                    tint = ExpenseRed,
                    height = 40.dp,
                    onClick = {
                        scope.launch {
                            GoogleAuthManager.signOut(context)
                            vm.signOutGoogleAccount()
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("google_sign_out_button")
                )
            }

            HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))

            // Manual Backup Now & Restore Backup controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassButton(
                    text = if (driveBusy) "Working..." else "Backup Now",
                    icon = Icons.Rounded.Backup,
                    enabled = !driveBusy,
                    height = 44.dp,
                    onClick = {
                        if (!hasBackupPassword) {
                            showSetPasswordDialog = true
                        } else {
                            showConfirmBackupPasswordDialog = true
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("drive_backup_now_button")
                )
                SkeuoButton(
                    text = "Restore Backup",
                    icon = Icons.Rounded.CloudDownload,
                    tint = GlassPurpleDeep,
                    height = 44.dp,
                    onClick = { launchAuthorizedDriveAction(PendingDriveAction.LIST_FOR_RESTORE) },
                    modifier = Modifier.weight(1f).testTag("drive_restore_button")
                )
            }
        }

        // Last / Next backup timestamps
        if (settings.lastDriveBackupAtMillis > 0L || settings.nextScheduledBackupMillis > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            if (settings.lastDriveBackupAtMillis > 0L) {
                Text(
                    "Last successful Drive backup: ${Formatters.formatDate(settings.lastDriveBackupAtMillis, "dd MMM yyyy, hh:mm a")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = IncomeGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (settings.autoBackupEnabled && settings.nextScheduledBackupMillis > 0L) {
                Text(
                    "Next scheduled backup: ${Formatters.formatDate(settings.nextScheduledBackupMillis, "dd MMM yyyy, hh:mm a")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlassPurpleDeep
                )
            }
        }

        if (driveStatus.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(driveStatus, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
        } else if (settings.lastDriveBackupStatus.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(settings.lastDriveBackupStatus, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        }

        HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))

        // Automatic Backup Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Automatic Backup", style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
                Text("Encrypted portable backup via WorkManager", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            Switch(
                checked = settings.autoBackupEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !hasBackupPassword) {
                        showSetPasswordDialog = true
                        vm.reportDriveMessage("Set a backup recovery password first to enable automatic backups.")
                    } else {
                        vm.updateAutoBackupSettings(enabled, settings.autoBackupFrequency, settings.autoBackupWifiOnly)
                    }
                },
                modifier = Modifier.testTag("auto_backup_switch")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Backup Frequency", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BackupFrequency.all.forEach { freq ->
                SkeuoChip(
                    label = BackupFrequency.label(freq),
                    selected = settings.autoBackupFrequency == freq,
                    onClick = {
                        vm.updateAutoBackupSettings(settings.autoBackupEnabled, freq, settings.autoBackupWifiOnly)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Wi-Fi Only", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                Text("Avoid using mobile data for scheduled backups", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            }
            Switch(
                checked = settings.autoBackupWifiOnly,
                onCheckedChange = { wifiOnly ->
                    vm.updateAutoBackupSettings(settings.autoBackupEnabled, settings.autoBackupFrequency, wifiOnly)
                },
                modifier = Modifier.testTag("auto_backup_wifi_switch")
            )
        }

        // Backup History & Status
        if (history.isNotEmpty()) {
            HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
            Text("Backup History", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            history.take(5).forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            Formatters.formatDate(entry.timestampMillis, "dd MMM yyyy, hh:mm a"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary
                        )
                        Text(
                            entry.message,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = InkSecondary,
                            maxLines = 1
                        )
                    }
                    SkeuoBadge(
                        text = entry.status,
                        color = if (entry.status == "SUCCESS") IncomeGreen else ExpenseRed,
                        backgroundColor = if (entry.status == "SUCCESS") Color(0xFFEAF7F0) else Color(0xFFFBECEE)
                    )
                }
            }
        }
    }

    // 1. Set Backup Encryption Password Dialog
    if (showSetPasswordDialog) {
        SetBackupPasswordDialog(
            onDismiss = { showSetPasswordDialog = false },
            onSave = { pwd, confirm ->
                scope.launch {
                    val res = vm.setBackupEncryptionPassword(pwd, confirm)
                    if (res.isSuccess) showSetPasswordDialog = false
                }
            }
        )
    }

    // 2. Change Backup Password Dialog (with optional Drive re-encryption)
    if (showChangePasswordDialog) {
        ChangeBackupPasswordDialog(
            isSignedIn = isSignedIn,
            onDismiss = { showChangePasswordDialog = false },
            onSubmit = { currentPwd, newPwd, confirmNew, reencryptDrive ->
                scope.launch {
                    if (reencryptDrive && isSignedIn) {
                        pendingOldPwdForReencrypt = currentPwd
                        pendingNewPwdForReencrypt = newPwd
                        showChangePasswordDialog = false
                        launchAuthorizedDriveAction(PendingDriveAction.REENCRYPT_PASSWORD)
                    } else {
                        val res = vm.changeBackupEncryptionPassword(currentPwd, newPwd, confirmNew, null)
                        if (res.isSuccess) showChangePasswordDialog = false
                        else vm.reportDriveMessage(res.exceptionOrNull()?.message ?: "Could not update password.")
                    }
                }
            }
        )
    }

    // 3. Confirm Backup Password Before Starting Backup Upload
    if (showConfirmBackupPasswordDialog) {
        EnterBackupPasswordDialog(
            title = "Confirm Backup Password",
            description = "Confirm your recovery password to encrypt this backup in a portable cross-device format (MFM_ENC_V2 / AES-256-GCM). It is never uploaded to Google Drive.",
            confirmLabel = "Encrypt & Backup",
            onDismiss = { showConfirmBackupPasswordDialog = false },
            onConfirm = { pwd ->
                showConfirmBackupPasswordDialog = false
                pendingBackupPassword = pwd
                launchAuthorizedDriveAction(PendingDriveAction.BACKUP)
            }
        )
    }

    // 4. Restore Backup Picker Dialog (displays Portable vs Legacy badge)
    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Restore From Google Drive", fontWeight = FontWeight.Bold, color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (driveBusy) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = GlassPurpleCore, strokeWidth = 2.dp)
                            Text("Fetching backups from \"My Finance Manager\"...", style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (driveBackups.isEmpty()) {
                        Text(
                            "No backups found for this Google account inside the \"My Finance Manager\" folder yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    } else {
                        driveBackups.forEach { item ->
                            val isPortable = BackupEncryptionMode.fromId(item.encryptionMode) == BackupEncryptionMode.PORTABLE_V2
                            MilkyCard(
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { confirmRestoreItem = item }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        Formatters.formatDate(item.createdTimeMillis, "dd MMM yyyy, hh:mm a"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = InkPrimary
                                    )
                                    SkeuoBadge(
                                        text = if (isPortable) "Cross-Device" else "Legacy",
                                        color = if (isPortable) IncomeGreen else WarningAmber,
                                        backgroundColor = if (isPortable) Color(0xFFEAF7F0) else WarningAmberSoft
                                    )
                                }
                                Text(
                                    "Size: ${DriveBackupCoordinator.formatBytes(item.sizeBytes)} • Backup v${item.backupVersion} • App v${item.appVersion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlassPurpleDeep
                                )
                                Text(
                                    if (isPortable) "Password-protected (restores on any device)" else "Device-bound key (original device only)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = InkSecondary
                                )
                                if (item.recordSummary.isNotBlank()) {
                                    Text(item.recordSummary, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { SkeuoButton("Close", { showRestoreDialog = false }) }
        )
    }

    // 5. Enter Recovery Password & Confirm Restore Dialog
    confirmRestoreItem?.let { item ->
        val isPortable = BackupEncryptionMode.fromId(item.encryptionMode) == BackupEncryptionMode.PORTABLE_V2
        if (isPortable) {
            EnterBackupPasswordDialog(
                title = "Enter Recovery Password",
                description = "Enter the backup recovery password used when this backup was created. Google sign-in verifies account ownership, and this password decrypts your data. A local safety snapshot is created automatically before restoring.",
                confirmLabel = "Decrypt & Restore",
                onDismiss = { confirmRestoreItem = null },
                onConfirm = { pwd ->
                    val chosen = item
                    confirmRestoreItem = null
                    showRestoreDialog = false
                    val accountEmail = settings.googleEmail.ifBlank { settings.googleAccountId }
                    scope.launch {
                        when (val auth = GoogleAuthManager.authorizeDriveFileScope(context, accountEmail)) {
                            is DriveAuthResult.Authorized -> vm.restoreFromDriveBackup(auth.accessToken, chosen.fileId, pwd)
                            is DriveAuthResult.NeedsConsent -> {
                                pendingAction = PendingDriveAction.LIST_FOR_RESTORE
                                consentLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                            }
                            is DriveAuthResult.Error -> vm.reportDriveMessage(auth.message)
                        }
                    }
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = { confirmRestoreItem = null },
                containerColor = MilkyWhite,
                shape = RoundedCornerShape(24.dp),
                title = { Text("Legacy Device-Bound Backup", fontWeight = FontWeight.Bold, color = InkPrimary) },
                text = {
                    Text(
                        "This older backup (MFM_ENC_V1) was encrypted with an Android Keystore key bound to the original device. It can only be decrypted on that device. After restoring or on your original device, create a new password-protected backup for cross-device safety.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                },
                confirmButton = {
                    LiquidGlassButton("Try Restore Here", onClick = {
                        val chosen = item
                        confirmRestoreItem = null
                        showRestoreDialog = false
                        val accountEmail = settings.googleEmail.ifBlank { settings.googleAccountId }
                        scope.launch {
                            when (val auth = GoogleAuthManager.authorizeDriveFileScope(context, accountEmail)) {
                                is DriveAuthResult.Authorized -> vm.restoreFromDriveBackup(auth.accessToken, chosen.fileId, null)
                                is DriveAuthResult.NeedsConsent -> {
                                    pendingAction = PendingDriveAction.LIST_FOR_RESTORE
                                    consentLauncher.launch(IntentSenderRequest.Builder(auth.intentSender).build())
                                }
                                is DriveAuthResult.Error -> vm.reportDriveMessage(auth.message)
                            }
                        }
                    })
                },
                dismissButton = { SkeuoButton("Cancel", { confirmRestoreItem = null }) }
            )
        }
    }

    if (showSetupHelp) {
        AlertDialog(
            onDismissRequest = { showSetupHelp = false },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Google Cloud Setup Checklist", fontWeight = FontWeight.Bold, color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("1. Enable Google Drive API in Google Cloud Console.", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    Text("2. Create an OAuth 2.0 Android client for package com.aistudio.myfinancemanager.qkvrxp with your SHA-1 & SHA-256 fingerprints.", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    Text("3. Create an OAuth 2.0 Web client ID and add GOOGLE_WEB_CLIENT_ID in AI Studio Secrets (or .env).", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    Text("4. Add scope .../auth/drive.file on the OAuth consent screen.", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                }
            },
            confirmButton = { SkeuoButton("Got It", { showSetupHelp = false }) }
        )
    }
}

@Composable
private fun SetBackupPasswordDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Set Backup Recovery Password", fontWeight = FontWeight.Bold, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "This password encrypts your cloud backups so you can restore them on any new Android device signed into your Google account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Text(
                    "Important: Never sent to Google. If you lose this password, encrypted backups cannot be recovered.",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber,
                    fontWeight = FontWeight.SemiBold
                )
                SkeuoTextField(
                    value = password,
                    onValueChange = { password = it; error = "" },
                    label = "Recovery Password (min 8 chars)",
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                SkeuoTextField(
                    value = confirm,
                    onValueChange = { confirm = it; error = "" },
                    label = "Confirm Recovery Password",
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showText, onCheckedChange = { showText = it })
                    Text("Show password", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
                if (error.isNotEmpty()) {
                    Text(error, color = ExpenseRed, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            LiquidGlassButton("Save Password", onClick = {
                when {
                    password.length < BackupEnvelopeCodec.MIN_PASSWORD_LENGTH ->
                        error = "Password must be at least ${BackupEnvelopeCodec.MIN_PASSWORD_LENGTH} characters."
                    password != confirm -> error = "Passwords do not match."
                    else -> onSave(password, confirm)
                }
            }, modifier = Modifier.testTag("save_backup_password_confirm"))
        },
        dismissButton = { SkeuoButton("Cancel", onDismiss) }
    )
}

@Composable
private fun ChangeBackupPasswordDialog(
    isSignedIn: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (current: String, newPwd: String, confirmNew: String, reencryptDrive: Boolean) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmNew by remember { mutableStateOf("") }
    var reencryptDrive by remember { mutableStateOf(isSignedIn) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Change Backup Password", fontWeight = FontWeight.Bold, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter your current password and choose a new recovery password. Optionally re-encrypt existing cross-device backups on Google Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                SkeuoTextField(
                    value = current,
                    onValueChange = { current = it; error = "" },
                    label = "Current Recovery Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                SkeuoTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it; error = "" },
                    label = "New Recovery Password (min 8 chars)",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                SkeuoTextField(
                    value = confirmNew,
                    onValueChange = { confirmNew = it; error = "" },
                    label = "Confirm New Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (isSignedIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = reencryptDrive, onCheckedChange = { reencryptDrive = it })
                        Text(
                            "Re-encrypt existing Drive backups with new password",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary
                        )
                    }
                }
                if (error.isNotEmpty()) {
                    Text(error, color = ExpenseRed, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            LiquidGlassButton("Update Password", onClick = {
                when {
                    current.isBlank() -> error = "Enter your current password."
                    newPwd.length < BackupEnvelopeCodec.MIN_PASSWORD_LENGTH ->
                        error = "New password must be at least ${BackupEnvelopeCodec.MIN_PASSWORD_LENGTH} characters."
                    newPwd != confirmNew -> error = "New passwords do not match."
                    else -> onSubmit(current, newPwd, confirmNew, reencryptDrive)
                }
            })
        },
        dismissButton = { SkeuoButton("Cancel", onDismiss) }
    )
}

@Composable
private fun EnterBackupPasswordDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MilkyWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                SkeuoTextField(
                    value = pwd,
                    onValueChange = { pwd = it; error = "" },
                    label = "Backup Recovery Password",
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showText, onCheckedChange = { showText = it })
                    Text("Show password", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
                if (error.isNotEmpty()) {
                    Text(error, color = ExpenseRed, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            LiquidGlassButton(confirmLabel, onClick = {
                if (pwd.isBlank()) error = "Enter your backup recovery password."
                else onConfirm(pwd)
            }, modifier = Modifier.testTag("enter_backup_password_confirm"))
        },
        dismissButton = { SkeuoButton("Cancel", onDismiss) }
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
