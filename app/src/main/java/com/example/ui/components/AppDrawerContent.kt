package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.UserSettings
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MoreRoute
import kotlin.math.abs

private data class DrawerNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val badgeText: String? = null,
    val tagSuffix: String = label.lowercase().replace(" ", "_").replace("&", "and"),
    val isShareAction: Boolean = false,
    val onSelect: () -> Unit
)

@Composable
private fun buildDrawerItems(
    settings: UserSettings,
    unreadAlertsCount: Int,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateMore: (MoreRoute) -> Unit,
    onCloseDrawer: () -> Unit,
    onShare: () -> Unit
): List<DrawerNavItem> = remember(settings.travelModeEnabled, unreadAlertsCount) {
    listOf(
        DrawerNavItem("tab_${MainTab.HOME.id}", "Home", Icons.Rounded.Home, GlassPurpleDeep) {
            onNavigateTab(MainTab.HOME); onCloseDrawer()
        },
        DrawerNavItem("tab_${MainTab.ACCOUNTS.id}", "Accounts", Icons.Rounded.AccountBalance, OrbBlueCore) {
            onNavigateTab(MainTab.ACCOUNTS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.CATEGORIES.name}", "Category", Icons.Rounded.Category, OrbPurpleCore) {
            onNavigateMore(MoreRoute.CATEGORIES); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.BUDGETS.name}", "Budgets", Icons.Rounded.PieChart, OrbPurpleCore) {
            onNavigateMore(MoreRoute.BUDGETS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.GOALS.name}", "Savings Goals", Icons.Rounded.Diamond, IncomeGreen) {
            onNavigateMore(MoreRoute.GOALS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.DEBTS.name}", "Debts & Lending", Icons.Rounded.Handshake, OrbOrangeCore) {
            onNavigateMore(MoreRoute.DEBTS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.RECURRING.name}", "Recurring Rules", Icons.Rounded.Repeat, OrbBlueCore) {
            onNavigateMore(MoreRoute.RECURRING); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.CONTACTS.name}", "Contacts", Icons.Rounded.People, OrbBlueCore) {
            onNavigateMore(MoreRoute.CONTACTS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.REMINDERS.name}", "Reminder", Icons.Rounded.Alarm, OrbOrangeCore) {
            onNavigateMore(MoreRoute.REMINDERS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.EVENTS.name}", "Events", Icons.Rounded.Event, OrbPurpleCore) {
            onNavigateMore(MoreRoute.EVENTS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.INVESTMENTS.name}", "Investment", Icons.Rounded.TrendingUp, IncomeGreen) {
            onNavigateMore(MoreRoute.INVESTMENTS); onCloseDrawer()
        },
        DrawerNavItem(
            "more_${MoreRoute.TRAVEL_MODE.name}",
            "Travel Mode",
            Icons.Rounded.FlightTakeoff,
            OrbBlueCore,
            badgeText = if (settings.travelModeEnabled) "ON" else null
        ) {
            onNavigateMore(MoreRoute.TRAVEL_MODE); onCloseDrawer()
        },
        DrawerNavItem(
            "more_${MoreRoute.NOTIFICATIONS.name}",
            "Notifications",
            Icons.Rounded.Notifications,
            ExpenseRed,
            badgeText = if (unreadAlertsCount > 0) "$unreadAlertsCount" else null
        ) {
            onNavigateMore(MoreRoute.NOTIFICATIONS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.MIGRATION.name}", "Migration Center", Icons.Rounded.UploadFile, OrbPurpleCore) {
            onNavigateMore(MoreRoute.MIGRATION); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.BACKUP.name}", "Backup & Restore", Icons.Rounded.Security, OrbBlueCore) {
            onNavigateMore(MoreRoute.BACKUP); onCloseDrawer()
        },
        DrawerNavItem("action_invite", "Invite Friends & Family", Icons.Rounded.Share, IncomeGreen, isShareAction = true) {
            onCloseDrawer(); onShare()
        },
        DrawerNavItem("more_${MoreRoute.SETTINGS.name}", "Settings", Icons.Rounded.Settings, InkSecondary) {
            onNavigateMore(MoreRoute.SETTINGS); onCloseDrawer()
        },
        DrawerNavItem("more_${MoreRoute.ABOUT.name}", "About & Help", Icons.Rounded.Info, OrbBlueCore) {
            onNavigateMore(MoreRoute.ABOUT); onCloseDrawer()
        }
    )
}

/**
 * Full slide-out Side Navigation Drawer holding ALL app modules (including former "More" content),
 * with crystal-clear 3D water surface-tension selection matching the bottom bar, raised 3D icons/text,
 * and a Pin / Unpin toggle to dock it as an icon-only rail.
 */
@Composable
fun AppDrawerContent(
    settings: UserSettings,
    activeNavId: String,
    unreadAlertsCount: Int,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateMore: (MoreRoute) -> Unit,
    onTogglePin: () -> Unit,
    onCloseDrawer: () -> Unit,
    isClosed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val shareAction = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "I manage my personal finances, budgets, debts, and reports offline with My Finance Manager."
            )
        }
        context.startActivity(Intent.createChooser(shareIntent, "Invite Friends & Family"))
    }

    val drawerItems = buildDrawerItems(
        settings = settings,
        unreadAlertsCount = unreadAlertsCount,
        onNavigateTab = onNavigateTab,
        onNavigateMore = onNavigateMore,
        onCloseDrawer = onCloseDrawer,
        onShare = shareAction
    )

    val activeIndex = drawerItems.indexOfFirst { it.id == activeNavId }
    var lastValidIdx by remember { mutableIntStateOf(if (activeIndex >= 0) activeIndex else 0) }
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) lastValidIdx = activeIndex
    }
    val targetIdx = if (activeIndex >= 0) activeIndex else lastValidIdx
    val animatedIndex by animateFloatAsState(
        targetValue = targetIdx.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.62f),
        label = "drawerWaterLensPos"
    )
    val stretchRatio = 1f + (abs(targetIdx.toFloat() - animatedIndex) * 0.22f).coerceAtMost(0.28f)

    val rowHeight = 52.dp
    val density = LocalDensity.current
    val drawerScrollState = rememberScrollState()

    LaunchedEffect(isClosed) {
        if (isClosed) {
            drawerScrollState.scrollTo(0)
        }
    }

    val palette = LocalAppPalette.current
    ModalDrawerSheet(
        modifier = modifier
            .width(300.dp)
            .fillMaxHeight()
            .then(if (isClosed) Modifier.clearAndSetSemantics {} else Modifier),
        drawerContainerColor = palette.canvasTop,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ) {
        if (!isClosed) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(palette.canvasTop, palette.canvasBottom)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Menu",
                    style = MaterialTheme.typography.titleMedium.copy(shadow = if (palette.isDark) null else raisedTextShadow(3.0f)),
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    SkeuoIconButton(
                        icon = if (settings.drawerPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (settings.drawerPinned) "Unpin menu" else "Pin menu as icons",
                        selected = settings.drawerPinned,
                        onClick = {
                            onTogglePin()
                            onCloseDrawer()
                        },
                        tint = if (settings.drawerPinned) GlassPurpleDeep else InkSecondary,
                        visualSize = 38.dp,
                        modifier = Modifier.testTag("drawer_pin_button")
                    )
                    SkeuoIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close menu",
                        onClick = onCloseDrawer,
                        visualSize = 38.dp,
                        modifier = Modifier.testTag("drawer_close_button")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(drawerScrollState)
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
                        size = 46.dp,
                        iconSize = 23.dp,
                        isCircle = false,
                        contentDescription = "Profile"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            settings.profileName.ifBlank { "Personal Profile" },
                            style = MaterialTheme.typography.titleMedium.copy(shadow = raisedTextShadow(2.8f)),
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            settings.profileEmail.ifBlank { "Tap to set profile details" },
                            style = MaterialTheme.typography.bodySmall.copy(shadow = raisedTextShadow(1.8f)),
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Raised3DIcon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = InkMuted,
                        size = 18.dp,
                        depth = 0.8.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Vertical list with exact same crystal-clear 3D water surface tension lens overlay!
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stepPx = with(density) { rowHeight.toPx() }
                val totalH = rowHeight * drawerItems.size

                Column(modifier = Modifier.fillMaxWidth()) {
                    drawerItems.forEachIndexed { idx, item ->
                        val active = idx == activeIndex
                        val itemScale by animateFloatAsState(
                            targetValue = if (active) 1.02f else 1f,
                            animationSpec = spring(stiffness = 380f, dampingRatio = 0.65f),
                            label = "drawerItemScale"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight)
                                .scale(itemScale)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = item.onSelect)
                                .padding(horizontal = 10.dp)
                                .testTag("drawer_item_${item.tagSuffix}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidOrbIcon(
                                icon = item.icon,
                                lightColor = item.tint,
                                coreColor = if (active) GlassPurpleDeep else item.tint,
                                deepColor = item.tint,
                                size = 36.dp,
                                iconSize = 18.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                item.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = if (active) palette.accentDeep else palette.inkPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    shadow = if (palette.isDark) null else raisedTextShadow(if (active) 3.1f else 2.1f)
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!item.badgeText.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(1.dp, GlassPurpleCore.copy(alpha = 0.28f), CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        item.badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(shadow = raisedTextShadow(1.8f)),
                                        color = GlassPurpleCore,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeIndex >= 0) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(totalH)) {
                        val activeY = animatedIndex * stepPx + stepPx / 2f
                        // Compact organic water puddle over the active icon (10dp pad + 18dp half of 36dp orb)
                        // instead of stretching into a long 5:1 oval across the full text row
                        val iconCenterX = 28.dp.toPx()
                        drawClearWaterLensOverlay(
                            anchorCenters = emptyList(),
                            activeCenter = Offset(iconCenterX, activeY),
                            lensRadiusX = 25.dp.toPx(),
                            lensRadiusY = (stepPx * 0.44f).coerceAtMost(22.dp.toPx()),
                            magneticReach = 0f,
                            stretchRatio = stretchRatio,
                            verticalAxis = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 6.dp))

            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    "Offline Vault • Local SQLite",
                    style = MaterialTheme.typography.labelSmall.copy(shadow = raisedTextShadow(1.6f)),
                    color = InkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Privacy Policy",
                    style = MaterialTheme.typography.bodySmall.copy(shadow = raisedTextShadow(2.0f)),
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
        }
    }

    if (showPrivacyDialog) {
        FullScreenInfoDialog(
            title = "Privacy Policy",
            icon = Icons.Rounded.Shield,
            accentColor = GlassPurpleCore,
            onDismiss = { showPrivacyDialog = false }
        ) {
            Text(
                "My Finance Manager stores all your accounts, transactions, budgets, reminders, events, investments, and receipts locally on your device. No financial data is sent to external servers. Backups you create can be encrypted with AES-256-GCM using your own passphrase.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
            Text(
                "Optional Google Drive backup only accesses files created by this app (drive.file scope) inside your own Google Drive folder.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
    }
}

/**
 * Compact pinned icon-only Side Navigation Bar docked on the left edge when user pins the drawer.
 * Starts cleanly without a duplicate 3-lines menu button, uses 3D raised embossed porcelain
 * medallions, and glides a crystal-clear 3D water surface-tension dome vertically (zero tracking marks!).
 */
@Composable
fun PinnedSideNavBar(
    settings: UserSettings,
    activeNavId: String,
    unreadAlertsCount: Int,
    onNavigateTab: (MainTab) -> Unit,
    onNavigateMore: (MoreRoute) -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shareAction = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "I manage my personal finances, budgets, debts, and reports offline with My Finance Manager."
            )
        }
        context.startActivity(Intent.createChooser(shareIntent, "Invite Friends & Family"))
    }
    val drawerItems = buildDrawerItems(
        settings = settings,
        unreadAlertsCount = unreadAlertsCount,
        onNavigateTab = onNavigateTab,
        onNavigateMore = onNavigateMore,
        onCloseDrawer = {},
        onShare = shareAction
    )

    val activeIndex = drawerItems.indexOfFirst { it.id == activeNavId }
    var lastValidIdx by remember { mutableIntStateOf(if (activeIndex >= 0) activeIndex else 0) }
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) lastValidIdx = activeIndex
    }
    val targetIdx = if (activeIndex >= 0) activeIndex else lastValidIdx
    val animatedIndex by animateFloatAsState(
        targetValue = targetIdx.toFloat(),
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.62f),
        label = "pinnedRailWaterLensPos"
    )
    val stretchRatio = 1f + (abs(targetIdx.toFloat() - animatedIndex) * 0.22f).coerceAtMost(0.28f)

    val slotH = 48.dp
    val density = LocalDensity.current

    val palette = LocalAppPalette.current
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(50.dp)
            .background(Brush.verticalGradient(listOf(palette.canvasTop, palette.canvasBottom)))
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(top = 6.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SkeuoIconButton(
                icon = Icons.Rounded.PushPin,
                contentDescription = "Unpin menu",
                selected = true,
                onClick = onUnpin,
                tint = GlassPurpleDeep,
                visualSize = 32.dp,
                modifier = Modifier.testTag("pinned_unpin_button")
            )
            HorizontalDivider(
                color = PearlBorderSubtle,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                val stepPx = with(density) { slotH.toPx() }
                val totalH = slotH * drawerItems.size

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    drawerItems.forEachIndexed { idx, item ->
                        val active = idx == activeIndex
                        val iconScale by animateFloatAsState(
                            targetValue = if (active) 1.08f else 0.96f,
                            animationSpec = spring(stiffness = 380f, dampingRatio = 0.60f),
                            label = "pinnedIconScale"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(slotH)
                                .clickable(onClick = item.onSelect)
                                .testTag("pinned_item_${item.tagSuffix}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.scale(iconScale), contentAlignment = Alignment.Center) {
                                LiquidOrbIcon(
                                    icon = item.icon,
                                    lightColor = item.tint,
                                    coreColor = if (active) GlassPurpleDeep else item.tint,
                                    deepColor = item.tint,
                                    size = 33.dp,
                                    iconSize = 17.dp,
                                    contentDescription = item.label
                                )
                                if (!item.badgeText.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (item.badgeText == "ON") IncomeGreen else ExpenseRed)
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeIndex >= 0) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(totalH)) {
                        val activeY = animatedIndex * stepPx + stepPx / 2f
                        drawClearWaterLensOverlay(
                            anchorCenters = emptyList(),
                            activeCenter = Offset(size.width / 2f, activeY),
                            lensRadiusX = (size.width * 0.44f).coerceAtMost(21.dp.toPx()),
                            lensRadiusY = (stepPx * 0.42f).coerceAtMost(20.dp.toPx()),
                            magneticReach = 0f,
                            stretchRatio = stretchRatio,
                            verticalAxis = true
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(PearlBorderSubtle)
        )
    }
}
