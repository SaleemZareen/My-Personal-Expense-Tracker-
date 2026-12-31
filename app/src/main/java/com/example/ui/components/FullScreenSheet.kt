package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*

/**
 * Full-screen Milky White 3D Liquid Glass overlay replacing popup AlertDialog cards across the app.
 * Provides guaranteed native Android back gesture + hardware back button handling via [BackHandler]
 * and a visible 48.dp top-left Back arrow button.
 */
@Composable
fun FullScreenModalScreen(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    trailingAction: (@Composable RowScope.() -> Unit)? = null,
    bottomBar: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val palette = LocalAppPalette.current
        BackHandler(onBack = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(palette.canvasTop, palette.canvasBottom)
                    )
                )
                .statusBarsPadding()
                .imePadding()
        ) {
            // Sticky Full-Screen Header with Back Arrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.canvasTop.copy(alpha = 0.96f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeuoIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onDismiss,
                    tint = palette.inkPrimary,
                    visualSize = 44.dp,
                    modifier = Modifier.testTag("fullscreen_back_button")
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trailingAction != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = trailingAction
                    )
                }
            }
            HorizontalDivider(color = PearlBorderSubtle)

            // Main Body Content
            val bodyMod = if (scrollable) {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            } else {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            }
            Column(
                modifier = bodyMod,
                verticalArrangement = if (scrollable) Arrangement.spacedBy(12.dp) else Arrangement.Top,
                content = content
            )

            // Optional Sticky Bottom Action Bar
            if (bottomBar != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), ambientColor = ShadowAmbient, spotColor = ShadowKey)
                        .background(
                            Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F6FB))),
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                        )
                        .border(1.dp, Color.White, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = bottomBar
                    )
                }
            } else {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

/**
 * Full-screen confirmation or information view replacing compact AlertDialog boxes.
 */
@Composable
fun FullScreenInfoDialog(
    title: String,
    icon: ImageVector,
    accentColor: Color = GlassPurpleCore,
    onDismiss: () -> Unit,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    primaryAccent: Color = GlassPurpleDeep,
    secondaryLabel: String = "Cancel",
    content: @Composable ColumnScope.() -> Unit
) {
    FullScreenModalScreen(
        title = title,
        onDismiss = onDismiss,
        bottomBar = {
            SkeuoButton(
                text = if (primaryLabel == null) "Close" else secondaryLabel,
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            if (primaryLabel != null && onPrimary != null) {
                LiquidGlassButton(
                    text = primaryLabel,
                    accentStart = accentColor,
                    accentEnd = primaryAccent,
                    onClick = onPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        MilkyCard(
            cornerRadius = 24.dp,
            showGlossSwoosh = true,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidOrbIcon(
                    icon = icon,
                    lightColor = accentColor,
                    coreColor = accentColor,
                    deepColor = accentColor,
                    size = 46.dp,
                    iconSize = 22.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}
