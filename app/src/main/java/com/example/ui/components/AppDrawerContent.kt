package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserSettings
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MoreRoute

@Composable
fun AppDrawerContent(
    settings: UserSettings,
    unreadAlertsCount: Int,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateMore: (MoreRoute) -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }

    ModalDrawerSheet(
        modifier = modifier
            .widthIn(max = 310.dp)
            .fillMaxHeight()
            .shadow(18.dp, RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey),
        drawerContainerColor = MilkyWhite,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White, Color(0xFFFAFBFD), Color(0xFFF3F6FA))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Profile Header Card (matches PDF p.1 in pure white porcelain)
            MilkyCard(
                cornerRadius = 22.dp,
                elevation = 10.dp,
                showGlossSwoosh = true,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    onNavigateMore(MoreRoute.SETTINGS)
                    onCloseDrawer()
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    LiquidOrbIcon(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        lightColor = OrbPurpleLight,
                        coreColor = GlassPurpleCore,
                        deepColor = OrbPurpleDeep,
                        size = 48.dp,
                        iconSize = 24.dp,
                        isCircle = false,
                        contentDescription = "Profile"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            settings.profileName.ifBlank { "Personal Profile" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            settings.profileEmail.ifBlank { "Tap to set profile details" },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = InkMuted, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            DrawerMenuRow(
                icon = Icons.Rounded.AccountBalance,
                iconTint = OrbBlueCore,
                label = "Accounts",
                onClick = { onNavigateTab(MainTab.ACCOUNTS); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.Category,
                iconTint = OrbPurpleCore,
                label = "Category",
                onClick = { onNavigateMore(MoreRoute.CATEGORIES); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.Alarm,
                iconTint = OrbOrangeCore,
                label = "Reminder",
                onClick = { onNavigateMore(MoreRoute.REMINDERS); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.FlightTakeoff,
                iconTint = OrbBlueCore,
                label = "Travel Mode",
                badgeText = if (settings.travelModeEnabled) "ON" else null,
                onClick = { onNavigateMore(MoreRoute.TRAVEL_MODE); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.Notifications,
                iconTint = ExpenseRed,
                label = "Notifications",
                badgeText = if (unreadAlertsCount > 0) "$unreadAlertsCount" else null,
                onClick = { onNavigateMore(MoreRoute.NOTIFICATIONS); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.TrendingUp,
                iconTint = IncomeGreen,
                label = "Investment",
                onClick = { onNavigateMore(MoreRoute.INVESTMENTS); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.Event,
                iconTint = OrbPurpleCore,
                label = "Events",
                onClick = { onNavigateMore(MoreRoute.EVENTS); onCloseDrawer() }
            )

            HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            DrawerMenuRow(
                icon = Icons.Rounded.Share,
                iconTint = IncomeGreen,
                label = "Invite Friends & Family",
                onClick = {
                    onCloseDrawer()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "I manage my personal finances, budgets, debts, and reports offline with My Finance Manager."
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Invite Friends & Family"))
                }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.Settings,
                iconTint = InkSecondary,
                label = "Settings",
                onClick = { onNavigateMore(MoreRoute.SETTINGS); onCloseDrawer() }
            )

            HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            DrawerMenuRow(
                icon = Icons.Rounded.Info,
                iconTint = OrbBlueCore,
                label = "About",
                onClick = { onNavigateMore(MoreRoute.ABOUT); onCloseDrawer() }
            )
            DrawerMenuRow(
                icon = Icons.Rounded.HelpOutline,
                iconTint = OrbOrangeCore,
                label = "Help",
                onClick = { onNavigateMore(MoreRoute.ABOUT); onCloseDrawer() }
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    "Offline Vault • Local SQLite",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Privacy Policy",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassPurpleCore,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showPrivacyDialog = true }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = MilkyWhite,
            title = { Text("Privacy Policy", color = InkPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "My Finance Manager stores all your accounts, transactions, budgets, reminders, events, investments, and receipts locally on your device. No financial data is sent to external servers. Backups you create can be encrypted with AES-256-GCM using your own passphrase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Close", color = GlassPurpleCore, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun DrawerMenuRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("drawer_item_${label.lowercase().replace(" ", "_").replace("&", "and")}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidOrbIcon(
            icon = icon,
            lightColor = iconTint,
            coreColor = iconTint,
            deepColor = iconTint,
            size = 38.dp,
            iconSize = 19.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, GlassPurpleCore.copy(alpha = 0.25f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(badgeText, style = MaterialTheme.typography.labelSmall, color = GlassPurpleCore, fontWeight = FontWeight.Bold)
            }
        }
    }
}
