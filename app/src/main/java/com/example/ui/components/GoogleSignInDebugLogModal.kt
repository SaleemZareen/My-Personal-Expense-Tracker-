package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.backup.GoogleSignInDebugLog
import com.example.ui.theme.*

/**
 * TODO(TEMP-AUTH-DEBUG): Temporary testing button + full-screen error log viewer for
 * diagnosing Google Sign-In failures. Remove once Google Sign-In is verified working.
 */
@Composable
fun GoogleSignInDebugLogButton(
    modifier: Modifier = Modifier
) {
    val entries by GoogleSignInDebugLog.entries.collectAsStateWithLifecycle()
    var showLog by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    if (entries.isNotEmpty()) {
        SkeuoButton(
            text = "View Sign-In Error Log (${entries.size})",
            icon = Icons.Rounded.BugReport,
            tint = WarningAmber,
            height = 48.dp,
            onClick = {
                copied = false
                showLog = true
            },
            modifier = modifier
                .fillMaxWidth()
                .testTag("google_sign_in_debug_log_button")
        )
    }

    if (showLog) {
        val report = remember(entries) { GoogleSignInDebugLog.formattedReport() }
        FullScreenModalScreen(
            title = "Sign-In Debug Log",
            subtitle = "Temporary testing log (no secret IDs or tokens logged)",
            onDismiss = { showLog = false },
            bottomBar = {
                SkeuoButton(
                    text = "Clear",
                    icon = Icons.Rounded.DeleteOutline,
                    tint = ExpenseRed,
                    onClick = {
                        GoogleSignInDebugLog.clear()
                        showLog = false
                    },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassButton(
                    text = if (copied) "Copied!" else "Copy Log",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(report))
                        copied = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_google_sign_in_log_button")
                )
            }
        ) {
            Text(
                text = "Tap Copy Log and share it so we can see the exact Google error code and installed APK SHA-1.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF6F8FC))
                    .border(1.dp, PearlBorderSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = report,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Normal,
                        color = InkPrimary
                    )
                }
            }
        }
    }
}
