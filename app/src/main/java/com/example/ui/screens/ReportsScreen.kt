package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.Formatters
import com.example.util.PeriodFilter
import java.util.Calendar

enum class ReportType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    CASH_FLOW("Cash Flow"),
    ACCOUNT_STATEMENT("Account Statement"),
    CATEGORY("Category"),
    MONTHLY_COMP("Monthly Compare"),
    ANNUAL_COMP("Annual Compare"),
    BUDGET_PERF("Budget Performance"),
    SAVINGS("Savings"),
    DEBT_LENDING("Debt & Lending"),
    NET_WORTH("Net Worth"),
    HISTORY("Transaction History")
}

@Composable
fun ReportsScreen(
    vm: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val budgetStatuses by vm.budgetStatuses.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val debts by vm.debts.collectAsStateWithLifecycle()
    val summary by vm.dashboardSummary.collectAsStateWithLifecycle()
    val selectedPeriod by vm.selectedPeriod.collectAsStateWithLifecycle()
    val customStart by vm.customStartMillis.collectAsStateWithLifecycle()
    val customEnd by vm.customEndMillis.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val sym = settings.currencySymbol
    val fmt = settings.numberFormat
    val hide = settings.hideBalances

    var reportType by remember { mutableStateOf(ReportType.CASH_FLOW) }
    var filterAccountId by remember { mutableStateOf<Long?>(null) }

    val range = remember(selectedPeriod, customStart, customEnd) {
        Formatters.periodDateRange(selectedPeriod, customStart, customEnd)
    }
    val accMap = remember(accounts) { accounts.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val activeAccountFilter = if (reportType == ReportType.ACCOUNT_STATEMENT) filterAccountId else null
    val periodTxs = remember(transactions, range, activeAccountFilter) {
        transactions.filter { tx ->
            tx.dateMillis in range.startMillis..range.endMillis &&
                (activeAccountFilter == null || tx.accountId == activeAccountFilter || tx.toAccountId == activeAccountFilter)
        }
    }

    val incomeTotal = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    val refundTotal = periodTxs.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
    val expenseTotal = (periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } - refundTotal).coerceAtLeast(0.0)
    val transferTotal = periodTxs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.amount }

    // Prepare export launchers (zero-permission SAF CreateDocument)
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.exportCsv(uri, periodTxs)
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) vm.exportXlsx(uri, periodTxs)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val summaryLines = listOf(
                "Period" to selectedPeriod.label,
                "Total Income" to Formatters.formatAmount(incomeTotal, sym, fmt),
                "Total Expenses (net)" to Formatters.formatAmount(expenseTotal, sym, fmt),
                "Net Cash Flow" to Formatters.formatAmount(incomeTotal - expenseTotal, sym, fmt),
                "Transfers (Excluded from I/E)" to Formatters.formatAmount(transferTotal, sym, fmt),
                "Net Worth" to Formatters.formatAmount(summary.netWorth, sym, fmt)
            )
            val rows = periodTxs.take(120).map { tx ->
                Triple(
                    tx.description.ifBlank { TransactionType.label(tx.type) },
                    "${Formatters.formatDate(tx.dateMillis)} • ${accMap[tx.accountId]?.name.orEmpty()}",
                    Formatters.formatAmount(tx.amount, sym, fmt)
                )
            }
            vm.exportPdfReport(
                uri = uri,
                title = "${reportType.label} Report",
                subtitle = "Generated ${Formatters.formatDate(System.currentTimeMillis())} • ${periodTxs.size} records",
                summaryLines = summaryLines,
                rows = rows
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(CanvasPearlTop, CanvasPearlBottom))),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Reports & Analytics", style = MaterialTheme.typography.headlineSmall)
                Text("12 real-time reports • exports run locally offline", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Export action buttons (PDF, Excel XLSX, CSV)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LiquidGlassButton(
                    text = "PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    height = 42.dp,
                    onClick = { pdfLauncher.launch("MFM_${reportType.name}_${System.currentTimeMillis()}.pdf") },
                    modifier = Modifier.weight(1f).testTag("export_pdf_button")
                )
                SkeuoButton(
                    text = "Excel",
                    icon = Icons.Rounded.TableChart,
                    tint = IncomeGreen,
                    height = 42.dp,
                    onClick = { xlsxLauncher.launch("MFM_Workbook_${System.currentTimeMillis()}.xlsx") },
                    modifier = Modifier.weight(1f).testTag("export_xlsx_button")
                )
                SkeuoButton(
                    text = "CSV",
                    icon = Icons.Rounded.Description,
                    tint = GlassPurpleCore,
                    height = 42.dp,
                    onClick = { csvLauncher.launch("MFM_Report_${System.currentTimeMillis()}.csv") },
                    modifier = Modifier.weight(1f).testTag("export_csv_button")
                )
            }
        }

        // 12 report pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportType.entries) { rt ->
                    SkeuoChip(rt.label, reportType == rt, { reportType = rt })
                }
            }
        }

        // Period & Account filter strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(PeriodFilter.THIS_MONTH, PeriodFilter.LAST_MONTH, PeriodFilter.THIS_YEAR, PeriodFilter.LAST_YEAR, PeriodFilter.ALL_TIME)) { p ->
                    SkeuoChip(p.label, selectedPeriod == p, { vm.setPeriod(p) })
                }
            }
        }

        if (accounts.isNotEmpty() && reportType == ReportType.ACCOUNT_STATEMENT) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { SkeuoChip("All Accounts", filterAccountId == null, { filterAccountId = null }) }
                    items(accounts, key = { it.id }) { a ->
                        SkeuoChip(a.name, filterAccountId == a.id, { filterAccountId = a.id })
                    }
                }
            }
        }

        // Dynamic report body based on selected ReportType
        when (reportType) {
            ReportType.CASH_FLOW, ReportType.INCOME, ReportType.EXPENSE -> {
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("${reportType.label} Summary (${selectedPeriod.label})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        ReportMetricLine("Total Income", Formatters.formatAmount(incomeTotal, sym, fmt, hidden = hide), IncomeGreen)
                        ReportMetricLine("Total Expenses (net)", Formatters.formatAmount(expenseTotal, sym, fmt, hidden = hide), ExpenseRed)
                        ReportMetricLine("Refunds Received", Formatters.formatAmount(refundTotal, sym, fmt, hidden = hide), IncomeGreen)
                        ReportMetricLine("Transfers (excluded)", Formatters.formatAmount(transferTotal, sym, fmt, hidden = hide), TransferIndigo)
                        HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                        ReportMetricLine(
                            "Net Cash Flow",
                            Formatters.formatAmount(incomeTotal - expenseTotal, sym, fmt, hidden = hide),
                            if (incomeTotal - expenseTotal >= 0) GlassPurpleCore else ExpenseRed
                        )
                    }
                }
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("6-Month Trend", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        IncomeExpenseBarChart(summary.monthlyBars, sym)
                    }
                }
                val filteredRows = periodTxs.filter {
                    when (reportType) {
                        ReportType.INCOME -> it.type == TransactionType.INCOME
                        ReportType.EXPENSE -> it.type == TransactionType.EXPENSE || it.type == TransactionType.REFUND
                        else -> true
                    }
                }
                items(filteredRows.take(30), key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx,
                        accMap[tx.accountId]?.name ?: "Account",
                        tx.toAccountId?.let { accMap[it]?.name },
                        tx.categoryId?.let { catMap[it] },
                        sym, fmt, settings.dateFormat, hide,
                        onClick = {}
                    )
                }
            }

            ReportType.CATEGORY -> {
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        CategoryDonutChart(summary.categorySlices, sym, fmt)
                    }
                }
                items(summary.categorySlices) { s ->
                    MilkyCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(s.categoryName, style = MaterialTheme.typography.titleMedium)
                            AmountText(Formatters.formatAmount(s.amount, sym, fmt, hidden = hide), color = ExpenseRed, fontSize = 14.sp)
                        }
                    }
                }
            }

            ReportType.MONTHLY_COMP -> {
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("Monthly Comparison (Last 6 Months)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        IncomeExpenseBarChart(summary.monthlyBars, sym)
                        Spacer(modifier = Modifier.height(10.dp))
                        summary.monthlyBars.forEach { b ->
                            ReportMetricLine(
                                b.label,
                                "In ${Formatters.formatCompactAmount(b.income, sym)}  |  Out ${Formatters.formatCompactAmount(b.expense, sym)}",
                                if (b.income >= b.expense) IncomeGreen else ExpenseRed
                            )
                        }
                    }
                }
            }

            ReportType.ANNUAL_COMP -> {
                val cal = Calendar.getInstance()
                val yearData = transactions.groupBy {
                    cal.timeInMillis = it.dateMillis
                    cal.get(Calendar.YEAR)
                }.toSortedMap(compareByDescending { it })

                if (yearData.isEmpty()) {
                    item {
                        SkeuoEmptyState(Icons.Rounded.CalendarMonth, "No annual records yet", "Transactions across years will appear here.")
                    }
                } else {
                    items(yearData.entries.toList()) { (year, list) ->
                        val inc = list.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                        val ref = list.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
                        val exp = (list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } - ref).coerceAtLeast(0.0)
                        MilkyCard(cornerRadius = 20.dp) {
                            Text("Year $year", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            ReportMetricLine("Income", Formatters.formatAmount(inc, sym, fmt, false, hidden = hide), IncomeGreen)
                            ReportMetricLine("Expense (net)", Formatters.formatAmount(exp, sym, fmt, false, hidden = hide), ExpenseRed)
                            ReportMetricLine("Net", Formatters.formatAmount(inc - exp, sym, fmt, false, hidden = hide), GlassPurpleCore)
                        }
                    }
                }
            }

            ReportType.BUDGET_PERF -> {
                if (budgetStatuses.isEmpty()) {
                    item { SkeuoEmptyState(Icons.Rounded.PieChart, "No budgets configured", "Create budgets in More → Budgets to track performance.") }
                } else {
                    items(budgetStatuses, key = { it.budget.id }) { bs ->
                        MilkyCard(cornerRadius = 18.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bs.budget.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${String.format("%.0f", bs.progress * 100)}%",
                                    color = if (bs.isOverspent) ExpenseRed else GlassPurpleCore,
                                    fontFamily = NumericFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            SkeuoProgressBar(
                                bs.progress,
                                colorStart = if (bs.isOverspent) Color(0xFFF6E8EA) else Color(0xFFECEFF6),
                                colorEnd = if (bs.isOverspent) ExpenseRed else Color(0xFFBCC4D6)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "${Formatters.formatAmount(bs.spent, sym, fmt, false)} spent of ${Formatters.formatAmount(bs.budget.limitAmount, sym, fmt, false)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            ReportType.SAVINGS -> {
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("Savings Summary", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        ReportMetricLine("Total Goal Saved", Formatters.formatAmount(summary.savingsGoalSaved, sym, fmt, false), IncomeGreen)
                        ReportMetricLine("Total Goal Target", Formatters.formatAmount(summary.savingsGoalTarget, sym, fmt, false), GlassPurpleCore)
                        ReportMetricLine("Period Net Savings", Formatters.formatAmount(summary.netSavings, sym, fmt, false), if (summary.netSavings >= 0) IncomeGreen else ExpenseRed)
                    }
                }
                items(goals, key = { it.id }) { g ->
                    MilkyCard(cornerRadius = 18.dp) {
                        Text(g.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        SkeuoProgressBar(if (g.targetAmount > 0) (g.currentAmount / g.targetAmount).toFloat() else 0f)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${Formatters.formatAmount(g.currentAmount, sym, fmt, false)} / ${Formatters.formatAmount(g.targetAmount, sym, fmt, false)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            ReportType.DEBT_LENDING -> {
                val owedToMe = debts.filter { !it.isSettled && it.direction == DebtDirection.OWED_TO_ME }.sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }
                val iOwe = debts.filter { !it.isSettled && it.direction == DebtDirection.I_OWE }.sumOf { (it.principalAmount - it.repaidAmount).coerceAtLeast(0.0) }
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("Debt & Lending Position", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        ReportMetricLine("Money Owed to Me", Formatters.formatAmount(owedToMe, sym, fmt, false), IncomeGreen)
                        ReportMetricLine("Money I Owe", Formatters.formatAmount(iOwe, sym, fmt, false), ExpenseRed)
                        ReportMetricLine("Net Lending Position", Formatters.formatAmount(owedToMe - iOwe, sym, fmt, false), GlassPurpleCore)
                    }
                }
                items(debts, key = { it.id }) { d ->
                    val rem = (d.principalAmount - d.repaidAmount).coerceAtLeast(0.0)
                    MilkyCard(cornerRadius = 16.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(d.personName, style = MaterialTheme.typography.titleMedium)
                                Text(if (d.direction == DebtDirection.I_OWE) "I Owe" else "Owed to Me", style = MaterialTheme.typography.bodySmall)
                            }
                            AmountText(Formatters.formatAmount(rem, sym, fmt, false), color = if (d.direction == DebtDirection.I_OWE) ExpenseRed else IncomeGreen, fontSize = 14.sp)
                        }
                    }
                }
            }

            ReportType.NET_WORTH -> {
                item {
                    MilkyCard(cornerRadius = 22.dp) {
                        Text("Net Worth Report", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        ReportMetricLine("Total Assets", Formatters.formatAmount(summary.totalAssets, sym, fmt, false, hidden = hide), IncomeGreen)
                        ReportMetricLine("Total Liabilities", Formatters.formatAmount(summary.totalLiabilities, sym, fmt, false, hidden = hide), ExpenseRed)
                        HorizontalDivider(color = PearlBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                        ReportMetricLine("Net Worth", Formatters.formatAmount(summary.netWorth, sym, fmt, false, hidden = hide), GlassPurpleCore)
                        Spacer(modifier = Modifier.height(14.dp))
                        TrendLineChart(summary.netWorthPoints, sym)
                    }
                }
            }

            ReportType.ACCOUNT_STATEMENT, ReportType.HISTORY -> {
                if (periodTxs.isEmpty()) {
                    item { SkeuoEmptyState(Icons.Rounded.History, "No records in selected filter", "Switch period or account to view statements.") }
                } else {
                    items(periodTxs, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx,
                            accMap[tx.accountId]?.name ?: "Account",
                            tx.toAccountId?.let { accMap[it]?.name },
                            tx.categoryId?.let { catMap[it] },
                            sym, fmt, settings.dateFormat, hide,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricLine(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Text(
            value,
            fontFamily = NumericFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = valueColor
        )
    }
}
