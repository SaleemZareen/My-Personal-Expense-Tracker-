package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.backup.GoogleAuthManager
import com.example.data.backup.GoogleSignInResult
import com.example.ui.components.FullScreenInfoDialog
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.MilkyCard
import com.example.ui.components.SkeuoBadge
import com.example.ui.components.SkeuoButton
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch

private data class WalkthroughSlide(
    @DrawableRes val imageResId: Int,
    val badge: String,
    val title: String,
    val subtitle: String,
    val highlightColor: Color
)

private val walkthroughSlides = listOf(
    WalkthroughSlide(
        imageResId = R.drawable.img_walk_spendings,
        badge = "SPENDING TRACKER",
        title = "Track Every Rupee Effortlessly",
        subtitle = "Log daily expenses, income, transfers, and people accounts across cash, Pakistani banks, mobile wallets, and international accounts.",
        highlightColor = GlassPurpleCore
    ),
    WalkthroughSlide(
        imageResId = R.drawable.img_walk_budgeting,
        badge = "SMART BUDGETS",
        title = "Plan Monthly Budgets",
        subtitle = "Set category limits, track remaining balance in real time, and get visual alerts before overspending.",
        highlightColor = OrbBlueCore
    ),
    WalkthroughSlide(
        imageResId = R.drawable.img_walk_saving,
        badge = "SAVINGS & GOALS",
        title = "Grow Your Savings Goals",
        subtitle = "Build emergency funds, travel goals, and investment portfolios while keeping net worth up to date automatically.",
        highlightColor = IncomeGreen
    ),
    WalkthroughSlide(
        imageResId = R.drawable.img_walk_charts,
        badge = "VISUAL ANALYTICS",
        title = "Clear Cashflow Insights",
        subtitle = "Understand where your money goes with interactive pie breakdowns, 6-month income vs expense bars, and net worth trends.",
        highlightColor = OrbOrangeCore
    ),
    WalkthroughSlide(
        imageResId = R.drawable.img_walk_reports,
        badge = "REPORTS & BACKUP",
        title = "Export Reports & Secure Backup",
        subtitle = "Export PDF, XLSX, and CSV anytime. Optionally sign in with Google for encrypted cross-device backups inside your own Google Drive.",
        highlightColor = GlassPurpleDeep
    )
)

/**
 * First-launch presentation walkthrough (replayable from Settings) styled in Milky White 3D Liquid Glass.
 * Always keeps offline use available — Google Sign-In is completely optional.
 */
@Composable
fun WelcomeWalkthroughScreen(
    vm: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(pageCount = { walkthroughSlides.size })
    val isLastPage = pagerState.currentPage == walkthroughSlides.lastIndex
    val isSignedIn = settings.googleAccountId.isNotBlank()

    var signInBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var showSetupHelp by remember { mutableStateOf(false) }

    fun finishOffline() {
        vm.setOnboardingCompleted(true)
    }

    fun startGoogleSignIn() {
        val host = activity ?: run {
            statusMessage = "Unable to open Google Sign-In from this screen."
            return
        }
        signInBusy = true
        statusMessage = ""
        scope.launch {
            try {
                when (val res = GoogleAuthManager.signInWithGoogle(host)) {
                    is GoogleSignInResult.Success -> {
                        vm.onGoogleSignedIn(res.profile)
                        vm.setOnboardingCompleted(true)
                    }
                    is GoogleSignInResult.NotConfigured -> {
                        showSetupHelp = true
                    }
                    is GoogleSignInResult.Cancelled -> {
                        statusMessage = "Google Sign-In cancelled. You can continue offline anytime."
                    }
                    is GoogleSignInResult.Error -> {
                        statusMessage = res.message
                    }
                }
            } finally {
                signInBusy = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MilkyWhite, CanvasPearlTop, CanvasPearlBottom)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Brand Row + Skip Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .shadow(6.dp, CircleShape, ambientColor = ShadowAmbient, spotColor = ShadowPurpleGlow)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(OrbPurpleLight, GlassPurpleCore, OrbPurpleDeep)))
                            .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "My Finance Manager",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "My Finance Manager",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary
                    )
                }

                TextButton(
                    onClick = { finishOffline() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("welcome_skip_button")
                ) {
                    Text(
                        text = if (isLastPage) "Close" else "Skip",
                        color = GlassPurpleDeep,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 5-Slide Interactive Presentation Pager (no eager offscreen decode on launch)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("welcome_pager")
            ) { page ->
                val slide = walkthroughSlides[page]
                val imageRequest = remember(context, slide.imageResId) {
                    ImageRequest.Builder(context)
                        .data(slide.imageResId)
                        .size(600)
                        .crossfade(false)
                        .build()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    MilkyCard(
                        cornerRadius = 30.dp,
                        showGlossSwoosh = true,
                        elevation = 10.dp,
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 190.dp, max = 270.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White,
                                            slide.highlightColor.copy(alpha = 0.06f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = imageRequest,
                                contentDescription = slide.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    SkeuoBadge(
                        text = slide.badge,
                        color = slide.highlightColor,
                        backgroundColor = slide.highlightColor.copy(alpha = 0.11f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = slide.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            // Animated Liquid-Glass Page Indicator Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                repeat(walkthroughSlides.size) { index ->
                    val active = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (active) 28.dp else 9.dp,
                        animationSpec = tween(250),
                        label = "dotWidth"
                    )
                    val color by animateColorAsState(
                        targetValue = if (active) GlassPurpleCore else Color(0xFFD5DCE8),
                        animationSpec = tween(250),
                        label = "dotColor"
                    )
                    Box(
                        modifier = Modifier
                            .height(9.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            if (statusMessage.isNotBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            // TODO(TEMP-AUTH-DEBUG): Remove once Google Sign-In is verified working.
            com.example.ui.components.GoogleSignInDebugLogButton(modifier = Modifier.padding(bottom = 8.dp))

            // Bottom Actions: Next (Slides 1..4) OR Google Sign-In + Offline (Slide 5)
            if (!isLastPage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkeuoButton(
                        text = "Continue Offline",
                        onClick = { finishOffline() },
                        height = 50.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("welcome_continue_offline_early")
                    )
                    LiquidGlassButton(
                        text = "Next",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(walkthroughSlides.lastIndex))
                            }
                        },
                        height = 50.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("welcome_next_button")
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSignedIn) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFEAF7F0))
                                .border(1.dp, IncomeGreen.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Connected", tint = IncomeGreen)
                            Text(
                                "Signed in as ${settings.googleEmail.ifBlank { settings.googleDisplayName }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        GoogleBrandSignInButton(
                            text = if (signInBusy) "Signing in..." else "Continue with Google",
                            enabled = !signInBusy,
                            onClick = { startGoogleSignIn() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("welcome_google_sign_in_button")
                        )
                    }

                    LiquidGlassButton(
                        text = if (isSignedIn) "Get Started" else "Continue Offline (No Sign-In)",
                        icon = if (isSignedIn) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.OfflinePin,
                        onClick = { finishOffline() },
                        height = 50.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("welcome_continue_offline")
                    )

                    Text(
                        text = "100% offline-first. Your financial records stay on your device unless you choose optional encrypted Google Drive backup.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = InkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showSetupHelp) {
        FullScreenInfoDialog(
            title = "Google Cloud Setup Needed",
            icon = Icons.Rounded.CloudOff,
            accentColor = WarningAmber,
            onDismiss = { showSetupHelp = false },
            primaryLabel = "Continue Offline",
            onPrimary = {
                showSetupHelp = false
                finishOffline()
            },
            secondaryLabel = "Close"
        ) {
            Text(
                "Add your own GOOGLE_WEB_CLIENT_ID in AI Studio Secrets (and register your Android SHA-1 in Google Cloud Console) to activate live Google Sign-In.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
            )
            Text(
                GoogleAuthManager.configurationStatusSummary(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = WarningAmber
            )
            Text(
                "Note: If you already set GOOGLE_WEB_CLIENT_ID, rebuild/reinstall the APK from AI Studio Preview (or add GOOGLE_WEB_CLIENT_ID in GitHub Repository Secrets if building via GitHub Actions). You can continue offline anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
    }
}

/**
 * Tactile milky-white 3D Google Sign-In button featuring the official multicolor Google "G" mark.
 */
@Composable
fun GoogleBrandSignInButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .shadow(
                elevation = if (enabled) 9.dp else 2.dp,
                shape = shape,
                ambientColor = ShadowAmbient,
                spotColor = ShadowKey
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White, Color(0xFFF4F6FB))
                )
            )
            .border(1.2.dp, Color(0xFFDDE3EF), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_google_g),
                contentDescription = "Google logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) InkPrimary else InkMuted
            )
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
