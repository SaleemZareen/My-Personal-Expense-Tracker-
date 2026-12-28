package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.Formatters

@Composable
fun MigrationCenterScreen(vm: FinanceViewModel, modifier: Modifier = Modifier) {
    BackHandler { vm.navigateBackFromMore() }
    val context = LocalContext.current
    val preview by vm.importPreview.collectAsStateWithLifecycle()
    val lastReport by vm.lastImportReport.collectAsStateWithLifecycle()
    val batches by vm.importBatches.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var skipDuplicates by remember { mutableStateOf(true) }
    var rollbackTargetId by remember { mutableStateOf<Long?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: "hysab_kytab_export.xlsx"
            vm.parseImportFile(uri, fileName)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Migration Center",
                subtitle = "Hysab Kytab XLSX / CSV / XML-XLS",
                onBack = { vm.navigateBackFromMore() }
            )
        }

        // Intro card explaining exact 3-sheet schema preservation
        item {
            MilkyCard(cornerRadius = 22.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = GlassPurpleCore, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Hysab Kytab Workbook Importer", style = MaterialTheme.typography.titleMedium)
                        Text("100% local & offline. No data leaves your device.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Automatically detects ACTIVITIES, ACCOUNT, and CATEGORY worksheets, preserves original dates, signed amounts, tags, events, places, travel currency fields, and raw source rows separately for auditability.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Accounting Guarantee: Paired transfer legs are combined into single double-entry transfers so they never inflate income or expenses.",
                    style = MaterialTheme.typography.labelSmall,
                    color = IncomeGreen
                )
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassButton(
                    text = if (isBusy) "Analyzing Workbook..." else "Select XLSX, CSV, or XLS File",
                    icon = Icons.Rounded.FolderOpen,
                    enabled = !isBusy,
                    onClick = {
                        filePicker.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "text/comma-separated-values",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_hysab_file_button")
                )
            }
        }

        // Preview before confirmation
        preview?.let { p ->
            item {
                MilkyCard(cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Import Preview", style = MaterialTheme.typography.titleLarge)
                            Text(p.fileName, style = MaterialTheme.typography.bodySmall)
                        }
                        SkeuoIconButton(Icons.Rounded.Close, "Cancel preview", { vm.clearImportPreview() })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (p.detectedSheets.isNotEmpty()) {
                        Text("Detected Sheets: ${p.detectedSheets.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = GlassPurpleCore)
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PreviewStatBox("Activities", p.activities.size.toString(), Modifier.weight(1f))
                        PreviewStatBox("Accounts", p.accounts.size.toString(), Modifier.weight(1f))
                        PreviewStatBox("Categories", p.categories.size.toString(), Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PreviewStatBox("Duplicates", p.duplicateCandidateCount.toString(), Modifier.weight(1f))
                        PreviewStatBox("Transfer Pairs", p.pairedTransferCount.toString(), Modifier.weight(1f))
                        PreviewStatBox("Errors", p.errors.size.toString(), Modifier.weight(1f))
                    }

                    if (p.errors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ExpenseRedSoft)
                                .padding(10.dp)
                        ) {
                            Text("Errors", style = MaterialTheme.typography.labelMedium, color = ExpenseRed)
                            p.errors.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = ExpenseRed) }
                        }
                    }

                    if (p.warnings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarningAmberSoft)
                                .padding(10.dp)
                        ) {
                            Text("Warnings", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                            p.warnings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = InkSecondary) }
                        }
                    }

                    if (!p.unsupportedBinaryXls && p.activities.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Sample Rows (First 5)", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        p.activities.take(5).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${row.voucherDateRaw} • ${row.description.ifBlank { row.categoryName }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    Formatters.formatCompactAmount(row.voucherAmount, settings.currencySymbol),
                                    fontFamily = NumericFontFamily,
                                    fontSize = 11.sp,
                                    color = if (row.voucherAmount >= 0) IncomeGreen else ExpenseRed
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Skip duplicate candidates", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = skipDuplicates, onCheckedChange = { skipDuplicates = it })
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkeuoButton("Cancel", { vm.clearImportPreview() }, modifier = Modifier.weight(1f))
                            LiquidGlassButton(
                                text = "Confirm Import",
                                icon = Icons.Rounded.Check,
                                enabled = !isBusy,
                                onClick = { vm.confirmImport(skipDuplicates) },
                                modifier = Modifier.weight(1.4f).testTag("confirm_import_button")
                            )
                        }
                    }
                }
            }
        }

        // Import Summary & Audit Report
        lastReport?.let { rep ->
            item {
                MilkyCard(cornerRadius = 22.dp) {
                    Text("Import Audit Report", style = MaterialTheme.typography.titleLarge, color = IncomeGreen)
                    Text(rep.fileName, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    AuditLine("Total Source Records", rep.totalSourceRecords.toString())
                    AuditLine("Imported Activities", rep.importedActivities.toString())
                    AuditLine("Imported Accounts", rep.importedAccounts.toString())
                    AuditLine("Imported Categories", rep.importedCategories.toString())
                    AuditLine("Paired Transfers", rep.pairedTransfers.toString())
                    AuditLine("Skipped (Duplicates)", rep.skippedRecords.toString())
                    AuditLine("Failed Rows", rep.failedRecords.toString())
                    Spacer(modifier = Modifier.height(8.dp))
                    if (rep.reconciliationDiffs.isEmpty()) {
                        SkeuoBadge("All account balances match source closing balances!", IncomeGreen, IncomeGreenSoft)
                    } else {
                        Text("Reconciliation Differences:", style = MaterialTheme.typography.labelMedium, color = WarningAmber)
                        rep.reconciliationDiffs.forEach { d ->
                            Text("• $d", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                    }
                }
            }
        }

        // Import History + Safe Rollback
        if (batches.isNotEmpty()) {
            item {
                Text("Import History & Rollback", style = MaterialTheme.typography.titleMedium)
            }
            items(batches, key = { it.id }) { batch ->
                MilkyCard(cornerRadius = 18.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(batch.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${Formatters.formatDate(batch.importedAt)} • ${batch.importedCount} imported / ${batch.skippedCount} skipped / ${batch.failedCount} failed",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (batch.isRolledBack) {
                            SkeuoBadge("Rolled Back", InkMuted, SoftWell)
                        } else {
                            SkeuoButton("Rollback", { rollbackTargetId = batch.id }, tint = ExpenseRed, height = 38.dp)
                        }
                    }
                    if (batch.reconciliationNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(batch.reconciliationNotes, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                }
            }
        }
    }

    rollbackTargetId?.let { id ->
        AlertDialog(
            onDismissRequest = { rollbackTargetId = null },
            containerColor = MilkyWhite,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Rollback Import Batch?") },
            text = { Text("This safely reverses every imported transaction, removes accounts/categories created exclusively by this batch, and clears its staged raw rows.") },
            confirmButton = {
                LiquidGlassButton(
                    text = "Confirm Rollback",
                    accentStart = ExpenseRed,
                    accentEnd = ExpenseRed,
                    onClick = { vm.rollbackBatch(id); rollbackTargetId = null }
                )
            },
            dismissButton = { SkeuoButton("Cancel", { rollbackTargetId = null }) }
        )
    }
}

@Composable
private fun PreviewStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SoftWell)
            .border(1.dp, PearlBorderSubtle, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = NumericFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = InkPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
    }
}

@Composable
private fun AuditLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        Text(value, fontFamily = NumericFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = InkPrimary)
    }
}
