package com.example.data.io

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.room.withTransaction
import com.example.data.local.*
import com.example.data.repo.FinanceRepository
import com.example.util.Formatters
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class ParsedActivityRow(
    val rowIndex: Int,
    val voucherType: String,
    val voucherDateRaw: String,
    val dateMillis: Long?,
    val voucherAmount: Double,
    val description: String,
    val categoryName: String,
    val accountName: String,
    val tags: String,
    val events: String,
    val place: String,
    val travelCurrencyRate: Double?,
    val travelCurrencySymbol: String,
    val travelCurrencyAmount: Double?,
    val travelLocation: String,
    val travelDate: String,
    val mappedType: String,
    val isDuplicateCandidate: Boolean,
    val rawMap: Map<String, String>,
    val toAccountName: String = ""
)

data class ParsedAccountRow(
    val rowIndex: Int,
    val title: String,
    val openingBalance: Double,
    val balanceAmount: Double,
    val closingBalance: Double,
    val rawMap: Map<String, String>
)

data class ParsedCategoryRow(
    val rowIndex: Int,
    val title: String,
    val balanceAmount: Double,
    val categoryType: String,
    val rawMap: Map<String, String>
)

data class ImportPreviewResult(
    val fileName: String,
    val detectedSheets: List<String>,
    val activities: List<ParsedActivityRow>,
    val accounts: List<ParsedAccountRow>,
    val categories: List<ParsedCategoryRow>,
    val warnings: List<String>,
    val errors: List<String>,
    val duplicateCandidateCount: Int,
    val pairedTransferCount: Int,
    val unsupportedBinaryXls: Boolean = false
)

data class ImportCommitReport(
    val batchId: Long,
    val fileName: String,
    val totalSourceRecords: Int,
    val importedActivities: Int,
    val importedAccounts: Int,
    val importedCategories: Int,
    val skippedRecords: Int,
    val duplicateCandidates: Int,
    val failedRecords: Int,
    val pairedTransfers: Int,
    val reconciliationDiffs: List<String>
)

object HysabKytabParser {

    fun parseFromUri(context: Context, uri: Uri, fileName: String): ImportPreviewResult {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return ImportPreviewResult(
                fileName = fileName,
                detectedSheets = emptyList(),
                activities = emptyList(),
                accounts = emptyList(),
                categories = emptyList(),
                warnings = emptyList(),
                errors = listOf("Unable to read selected file."),
                duplicateCandidateCount = 0,
                pairedTransferCount = 0
            )
        return parseBytes(bytes, fileName)
    }

    fun parseBytes(bytes: ByteArray, fileName: String): ImportPreviewResult {
        if (bytes.isEmpty()) {
            return ImportPreviewResult(
                fileName, emptyList(), emptyList(), emptyList(), emptyList(),
                emptyList(), listOf("The selected file is empty."), 0, 0
            )
        }

        // Check ZIP signature (XLSX / OOXML)
        val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        // Check legacy binary OLE2 .xls signature (D0 CF 11 E0)
        val isOle2 = bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

        if (isOle2) {
            return ImportPreviewResult(
                fileName = fileName,
                detectedSheets = emptyList(),
                activities = emptyList(),
                accounts = emptyList(),
                categories = emptyList(),
                warnings = emptyList(),
                errors = listOf(
                    "Legacy binary .xls (OLE2 BIFF8) files cannot be decoded offline without server conversion. Please open the file in Excel or Google Sheets and save/export it as .xlsx or .csv, then import it here."
                ),
                duplicateCandidateCount = 0,
                pairedTransferCount = 0,
                unsupportedBinaryXls = true
            )
        }

        val warnings = mutableListOf<String>()
        val errors = mutableListOf<String>()

        val sheetTables: Map<String, List<Map<String, String>>> = if (isZip) {
            try {
                readXlsxWorkbook(ByteArrayInputStream(bytes))
            } catch (e: Exception) {
                errors.add("Failed to parse XLSX archive: ${e.message}")
                emptyMap()
            }
        } else {
            val text = decodeText(bytes)
            when {
                text.trimStart().startsWith("<?xml", ignoreCase = true) && text.contains("Workbook", ignoreCase = true) -> {
                    readSpreadsheetMlXml(text)
                }
                else -> {
                    mapOf("ACTIVITIES" to parseCsvToMaps(text))
                }
            }
        }

        if (sheetTables.isEmpty() && errors.isEmpty()) {
            errors.add("No readable worksheets or rows were detected.")
        }

        val detected = sheetTables.keys.toList()
        val activityTable = findSheet(sheetTables, listOf("ACTIVITIES", "ACTIVITY", "TRANSACTIONS", "VOUCHERS"))
            ?: if (sheetTables.size == 1) sheetTables.values.first() else emptyList()
        val accountTable = findSheet(sheetTables, listOf("ACCOUNT", "ACCOUNTS")) ?: emptyList()
        val categoryTable = findSheet(sheetTables, listOf("CATEGORY", "CATEGORIES")) ?: emptyList()

        if (activityTable.isEmpty()) warnings.add("No ACTIVITIES worksheet rows found.")
        if (accountTable.isEmpty()) warnings.add("No ACCOUNT worksheet found; accounts will be created automatically from activity rows.")
        if (categoryTable.isEmpty()) warnings.add("No CATEGORY worksheet found; categories will be created automatically from activity rows.")

        val parsedAccounts = accountTable.mapIndexedNotNull { idx, row ->
            val title = col(row, "Title", "Account Name", "Name")
            if (title.isBlank()) return@mapIndexedNotNull null
            ParsedAccountRow(
                rowIndex = idx + 2,
                title = title,
                openingBalance = parseDouble(col(row, "Opening Balance", "Opening")),
                balanceAmount = parseDouble(col(row, "Balance Amount", "Balance")),
                closingBalance = parseDouble(col(row, "Closing Balance", "Closing")),
                rawMap = row
            )
        }

        val parsedCategories = categoryTable.mapIndexedNotNull { idx, row ->
            val title = col(row, "Title", "Category Name", "Name")
            if (title.isBlank()) return@mapIndexedNotNull null
            val rawType = col(row, "Category Type", "Type").uppercase()
            val normType = if (rawType.contains("INC") || rawType.contains("CREDIT")) CategoryType.INCOME else CategoryType.EXPENSE
            ParsedCategoryRow(
                rowIndex = idx + 2,
                title = title,
                balanceAmount = parseDouble(col(row, "Balance Amount", "Balance")),
                categoryType = normType,
                rawMap = row
            )
        }

        val seenSignatures = mutableSetOf<String>()
        var dupCount = 0
        var unparsedDates = 0

        val parsedActivities = activityTable.mapIndexedNotNull { idx, row ->
            val vType = col(row, "Voucher Type", "Type")
            val vDate = col(row, "Voucher Date", "Date")
            val vAmtRaw = col(row, "Voucher Amount", "Amount")
            val desc = col(row, "Description", "Particulars", "Memo", "Note")
            val catName = col(row, "Category Name", "Category")
            val accName = col(row, "Account Name", "Account")

            if (vType.isBlank() && vDate.isBlank() && vAmtRaw.isBlank() && desc.isBlank()) {
                return@mapIndexedNotNull null
            }

            val dateMillis = Formatters.parseFlexibleDate(vDate)
            if (dateMillis == null && vDate.isNotBlank()) unparsedDates++

            val amt = parseDouble(vAmtRaw)
            val mappedType = classifyVoucherType(vType, amt)
            val dayKey = dateMillis?.let { Formatters.formatDate(it, "yyyy-MM-dd") } ?: vDate.trim()

            val sig = "$dayKey|${String.format(Locale.US, "%.2f", amt)}|${accName.trim().lowercase()}|${desc.trim().lowercase()}|${catName.trim().lowercase()}"
            val isDup = !seenSignatures.add(sig)
            if (isDup) dupCount++

            val travelRateRaw = col(row, "Travel Currency Rate")
            val travelAmtRaw = col(row, "Travel Currency Amount")

            ParsedActivityRow(
                rowIndex = idx + 2,
                voucherType = vType,
                voucherDateRaw = vDate,
                dateMillis = dateMillis,
                voucherAmount = amt,
                description = desc,
                categoryName = catName,
                accountName = accName.ifBlank { "Unassigned Account" },
                tags = col(row, "Tags", "Tag"),
                events = col(row, "Events", "Event"),
                place = col(row, "Place", "Location"),
                travelCurrencyRate = travelRateRaw.toDoubleOrNull(),
                travelCurrencySymbol = col(row, "Travel Currency Symbol"),
                travelCurrencyAmount = travelAmtRaw.toDoubleOrNull(),
                travelLocation = col(row, "Travel Location"),
                travelDate = col(row, "Travel Date"),
                mappedType = mappedType,
                isDuplicateCandidate = isDup,
                rawMap = row,
                toAccountName = col(row, "To Account", "Destination Account")
            )
        }

        if (unparsedDates > 0) {
            warnings.add("$unparsedDates row(s) had unrecognized date formats and will be skipped or require review.")
        }

        // Count transfer legs that can pair on same date & equal/opposite amount
        val transferRows = parsedActivities.filter { it.mappedType == TransactionType.TRANSFER }
        val pairedTransfers = countTransferPairs(transferRows)
        if (transferRows.isNotEmpty()) {
            warnings.add("Detected ${transferRows.size} transfer entries ($pairedTransfers matched pairs). Transfers will be preserved and excluded from income/expense totals.")
        }

        return ImportPreviewResult(
            fileName = fileName,
            detectedSheets = detected,
            activities = parsedActivities,
            accounts = parsedAccounts,
            categories = parsedCategories,
            warnings = warnings,
            errors = errors,
            duplicateCandidateCount = dupCount,
            pairedTransferCount = pairedTransfers
        )
    }

    suspend fun commitImport(
        db: AppDatabase,
        preview: ImportPreviewResult,
        skipDuplicates: Boolean,
        defaultCurrency: String = "PKR"
    ): ImportCommitReport = db.withTransaction {
        val batchId = db.importDao().insertBatch(
            ImportBatchEntity(
                fileName = preview.fileName,
                importedAt = System.currentTimeMillis(),
                totalSourceRows = preview.activities.size + preview.accounts.size + preview.categories.size
            )
        )

        // Preserve raw source rows separately for full auditability
        val rawRows = mutableListOf<RawImportRowEntity>()
        preview.accounts.forEach {
            rawRows.add(RawImportRowEntity(batchId = batchId, sheetName = "ACCOUNT", rowIndex = it.rowIndex, rawJson = mapToJson(it.rawMap)))
        }
        preview.categories.forEach {
            rawRows.add(RawImportRowEntity(batchId = batchId, sheetName = "CATEGORY", rowIndex = it.rowIndex, rawJson = mapToJson(it.rawMap)))
        }
        preview.activities.forEach {
            rawRows.add(RawImportRowEntity(batchId = batchId, sheetName = "ACTIVITIES", rowIndex = it.rowIndex, rawJson = mapToJson(it.rawMap)))
        }
        // Chunk insert to stay within SQLite bind parameter limits
        rawRows.chunked(200).forEach { db.importDao().insertRawRows(it) }

        // 1. Import accounts
        val accountMap = mutableMapOf<String, Long>()
        db.accountDao().getAll().forEach { accountMap[it.name.trim().lowercase()] = it.id }

        var importedAccounts = 0
        preview.accounts.forEach { accRow ->
            val key = accRow.title.trim().lowercase()
            if (!accountMap.containsKey(key)) {
                val inferredType = inferAccountType(accRow.title)
                val id = db.accountDao().insert(
                    AccountEntity(
                        name = accRow.title.trim(),
                        type = inferredType,
                        openingBalance = accRow.openingBalance,
                        currentBalance = accRow.openingBalance,
                        currency = defaultCurrency,
                        sourceClosingBalance = accRow.closingBalance,
                        sourceTitle = accRow.title,
                        importBatchId = batchId
                    )
                )
                accountMap[key] = id
                importedAccounts++
            }
        }

        // 2. Import categories
        val categoryMap = mutableMapOf<Pair<String, String>, Long>()
        db.categoryDao().getAll().forEach { categoryMap[it.name.trim().lowercase() to it.type] = it.id }

        var importedCategories = 0
        preview.categories.forEach { catRow ->
            val key = catRow.title.trim().lowercase() to catRow.categoryType
            if (!categoryMap.containsKey(key)) {
                val id = db.categoryDao().insert(
                    CategoryEntity(
                        name = catRow.title.trim(),
                        type = catRow.categoryType,
                        iconKey = inferCategoryIcon(catRow.title, catRow.categoryType),
                        colorHex = if (catRow.categoryType == CategoryType.INCOME) "#15803D" else "#7C3AED",
                        sourceTitle = catRow.title,
                        importBatchId = batchId
                    )
                )
                categoryMap[key] = id
                importedCategories++
            }
        }

        // Build signature index of EXISTING DB transactions so re-imports prevent duplicates safely
        val accIdToName = db.accountDao().getAll().associate { it.id to it.name.trim().lowercase() }
        val catIdToName = db.categoryDao().getAll().associate { it.id to it.name.trim().lowercase() }
        val existingSignatures = mutableSetOf<String>()
        db.transactionDao().getAll().forEach { tx ->
            val dayKey = Formatters.formatDate(tx.dateMillis, "yyyy-MM-dd")
            val accN = accIdToName[tx.accountId].orEmpty()
            val catN = tx.categoryId?.let { catIdToName[it] }.orEmpty()
            val descKey = tx.description.trim().lowercase()
            val signedAmt = tx.signedSourceAmount ?: if (tx.type == TransactionType.EXPENSE) -tx.amount else tx.amount
            existingSignatures.add("$dayKey|${String.format(Locale.US, "%.2f", signedAmt)}|$accN|$descKey|$catN")
            existingSignatures.add("$dayKey|${String.format(Locale.US, "%.2f", abs(signedAmt))}|$accN|$descKey|$catN")
            if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null) {
                val destN = accIdToName[tx.toAccountId].orEmpty()
                val absFmt = String.format(Locale.US, "%.2f", abs(tx.amount))
                existingSignatures.add("$dayKey|$absFmt|$destN|$descKey|$catN")
                existingSignatures.add("$dayKey|-$absFmt|$destN|$descKey|$catN")
                existingSignatures.add("$dayKey|-$absFmt|$accN|$descKey|$catN")
            }
        }

        // 3. Import activities while preserving signed amounts and pairing transfers
        val usedTransferIndices = mutableSetOf<Int>()
        val activities = preview.activities
        var importedActivities = 0
        var skipped = 0
        var failed = 0
        var pairedTransfers = 0
        var dbDuplicateCount = preview.duplicateCandidateCount

        val txInserts = mutableListOf<TransactionEntity>()

        for (i in activities.indices) {
            if (i in usedTransferIndices) continue
            val row = activities[i]
            val dateMillis = row.dateMillis
            if (dateMillis == null || !row.voucherAmount.isFinite() || abs(row.voucherAmount) < 0.0001) {
                failed++
                continue
            }
            val dayKey = Formatters.formatDate(dateMillis, "yyyy-MM-dd")
            val rowSig = "$dayKey|${String.format(Locale.US, "%.2f", row.voucherAmount)}|${row.accountName.trim().lowercase()}|${row.description.trim().lowercase()}|${row.categoryName.trim().lowercase()}"
            val absSig = "$dayKey|${String.format(Locale.US, "%.2f", abs(row.voucherAmount))}|${row.accountName.trim().lowercase()}|${row.description.trim().lowercase()}|${row.categoryName.trim().lowercase()}"
            val isExistingDup = rowSig in existingSignatures || absSig in existingSignatures
            if (isExistingDup && !row.isDuplicateCandidate) dbDuplicateCount++

            if (skipDuplicates && (row.isDuplicateCandidate || isExistingDup)) {
                skipped++
                continue
            }

            // Ensure account exists
            val accKey = row.accountName.trim().lowercase()
            val accountId = accountMap[accKey] ?: run {
                val newId = db.accountDao().insert(
                    AccountEntity(
                        name = row.accountName.trim(),
                        type = inferAccountType(row.accountName),
                        openingBalance = 0.0,
                        currentBalance = 0.0,
                        currency = defaultCurrency,
                        sourceTitle = row.accountName,
                        importBatchId = batchId
                    )
                )
                accountMap[accKey] = newId
                importedAccounts++
                newId
            }

            // Handle paired transfers (or single row with explicit To Account) so they become ONE double-entry transfer
            if (row.mappedType == TransactionType.TRANSFER) {
                if (row.toAccountName.isNotBlank() && !row.toAccountName.equals(row.accountName, ignoreCase = true)) {
                    val destKey = row.toAccountName.trim().lowercase()
                    val destId = accountMap[destKey] ?: run {
                        val newId = db.accountDao().insert(
                            AccountEntity(
                                name = row.toAccountName.trim(),
                                type = inferAccountType(row.toAccountName),
                                openingBalance = 0.0,
                                currentBalance = 0.0,
                                currency = defaultCurrency,
                                sourceTitle = row.toAccountName,
                                importBatchId = batchId
                            )
                        )
                        accountMap[destKey] = newId
                        importedAccounts++
                        newId
                    }
                    val absAmt = FinanceRepository.roundMoney(abs(row.voucherAmount))
                    txInserts.add(
                        TransactionEntity(
                            type = TransactionType.TRANSFER,
                            amount = absAmt,
                            signedSourceAmount = row.voucherAmount,
                            dateMillis = dateMillis,
                            accountId = accountId,
                            toAccountId = destId,
                            transferGroupId = "hk-${UUID.randomUUID()}",
                            description = row.description.ifBlank { "Transfer" },
                            tags = row.tags,
                            event = row.events,
                            place = row.place,
                            sourceVoucherType = row.voucherType,
                            importBatchId = batchId
                        )
                    )
                    adjustAccountRounded(db, accountId, -absAmt)
                    adjustAccountRounded(db, destId, absAmt)
                    pairedTransfers++
                    importedActivities++
                    continue
                }

                val matchIdx = (i + 1 until activities.size).firstOrNull { j ->
                    val cand = activities[j]
                    val candDay = cand.dateMillis?.let { Formatters.formatDate(it, "yyyy-MM-dd") }
                    j !in usedTransferIndices &&
                        cand.mappedType == TransactionType.TRANSFER &&
                        candDay == dayKey &&
                        abs(cand.voucherAmount) > 0.0001 &&
                        abs(abs(cand.voucherAmount) - abs(row.voucherAmount)) < 0.01 &&
                        cand.accountName.trim().lowercase() != accKey &&
                        (row.voucherAmount * cand.voucherAmount < 0.0)
                }

                if (matchIdx != null) {
                    usedTransferIndices.add(matchIdx)
                    val pair = activities[matchIdx]
                    val pairAccKey = pair.accountName.trim().lowercase()
                    val pairAccId = accountMap[pairAccKey] ?: run {
                        val newId = db.accountDao().insert(
                            AccountEntity(
                                name = pair.accountName.trim(),
                                type = inferAccountType(pair.accountName),
                                openingBalance = 0.0,
                                currentBalance = 0.0,
                                currency = defaultCurrency,
                                sourceTitle = pair.accountName,
                                importBatchId = batchId
                            )
                        )
                        accountMap[pairAccKey] = newId
                        importedAccounts++
                        newId
                    }

                    val fromId = if (row.voucherAmount < 0) accountId else pairAccId
                    val toId = if (row.voucherAmount < 0) pairAccId else accountId
                    val absAmt = FinanceRepository.roundMoney(abs(row.voucherAmount))

                    txInserts.add(
                        TransactionEntity(
                            type = TransactionType.TRANSFER,
                            amount = absAmt,
                            signedSourceAmount = row.voucherAmount,
                            dateMillis = dateMillis,
                            accountId = fromId,
                            toAccountId = toId,
                            transferGroupId = "hk-${UUID.randomUUID()}",
                            description = row.description.ifBlank { "Transfer" },
                            tags = row.tags,
                            event = row.events,
                            place = row.place,
                            sourceVoucherType = row.voucherType,
                            importBatchId = batchId
                        )
                    )
                    adjustAccountRounded(db, fromId, -absAmt)
                    adjustAccountRounded(db, toId, absAmt)
                    pairedTransfers++
                    importedActivities += 2
                    continue
                } else {
                    // Single unpaired transfer leg — record safely as Adjustment so balance reflects source sign without distorting income/expense
                    val signedAmt = FinanceRepository.roundMoney(row.voucherAmount)
                    txInserts.add(
                        TransactionEntity(
                            type = TransactionType.ADJUSTMENT,
                            amount = abs(signedAmt),
                            signedSourceAmount = signedAmt,
                            dateMillis = dateMillis,
                            accountId = accountId,
                            description = row.description.ifBlank { "Transfer (${row.voucherType})" },
                            notes = "Single transfer leg preserved from Hysab Kytab",
                            tags = row.tags,
                            event = row.events,
                            place = row.place,
                            sourceVoucherType = row.voucherType,
                            importBatchId = batchId
                        )
                    )
                    adjustAccountRounded(db, accountId, signedAmt)
                    importedActivities++
                    continue
                }
            }

            // Ensure category exists for Income/Expense/Refund
            val catId: Long? = if (row.categoryName.isNotBlank()) {
                val catType = if (row.mappedType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                val cKey = row.categoryName.trim().lowercase() to catType
                categoryMap[cKey] ?: run {
                    val newId = db.categoryDao().insert(
                        CategoryEntity(
                            name = row.categoryName.trim(),
                            type = catType,
                            iconKey = inferCategoryIcon(row.categoryName, catType),
                            colorHex = if (catType == CategoryType.INCOME) "#15803D" else "#7C3AED",
                            sourceTitle = row.categoryName,
                            importBatchId = batchId
                        )
                    )
                    categoryMap[cKey] = newId
                    importedCategories++
                    newId
                }
            } else null

            val absAmt = FinanceRepository.roundMoney(abs(row.voucherAmount))
            val tx = TransactionEntity(
                type = row.mappedType,
                amount = absAmt,
                signedSourceAmount = FinanceRepository.roundMoney(row.voucherAmount),
                dateMillis = dateMillis,
                accountId = accountId,
                categoryId = catId,
                description = row.description.ifBlank { row.categoryName.ifBlank { row.voucherType } },
                tags = row.tags,
                event = row.events,
                place = row.place,
                travelCurrencyRate = row.travelCurrencyRate,
                travelCurrencySymbol = row.travelCurrencySymbol,
                travelCurrencyAmount = row.travelCurrencyAmount,
                travelLocation = row.travelLocation,
                travelDate = row.travelDate,
                sourceVoucherType = row.voucherType,
                importBatchId = batchId
            )
            txInserts.add(tx)
            when (row.mappedType) {
                TransactionType.INCOME, TransactionType.REFUND -> adjustAccountRounded(db, accountId, absAmt)
                TransactionType.EXPENSE -> adjustAccountRounded(db, accountId, -absAmt)
                else -> adjustAccountRounded(db, accountId, FinanceRepository.roundMoney(row.voucherAmount))
            }
            existingSignatures.add(rowSig)
            existingSignatures.add(absSig)
            importedActivities++
        }

        txInserts.chunked(200).forEach { db.transactionDao().insertAll(it) }

        // 4. Reconcile closing balances against source ACCOUNT sheet
        val diffs = mutableListOf<String>()
        preview.accounts.forEach { accRow ->
            val accId = accountMap[accRow.title.trim().lowercase()] ?: return@forEach
            val acc = db.accountDao().getById(accId) ?: return@forEach
            val diff = FinanceRepository.roundMoney(acc.currentBalance - accRow.closingBalance)
            if (abs(diff) > 0.5) {
                diffs.add("${acc.name}: Calculated ${String.format(Locale.US, "%.2f", acc.currentBalance)} vs Source Closing ${String.format(Locale.US, "%.2f", accRow.closingBalance)} (Diff: ${String.format(Locale.US, "%.2f", diff)})")
            }
        }

        val auditJson = JSONObject().apply {
            put("fileName", preview.fileName)
            put("importedActivities", importedActivities)
            put("importedAccounts", importedAccounts)
            put("importedCategories", importedCategories)
            put("pairedTransfers", pairedTransfers)
            put("skipped", skipped)
            put("failed", failed)
            put("duplicates", dbDuplicateCount)
        }.toString()

        db.importDao().updateBatch(
            ImportBatchEntity(
                id = batchId,
                fileName = preview.fileName,
                importedAt = System.currentTimeMillis(),
                totalSourceRows = preview.activities.size + preview.accounts.size + preview.categories.size,
                importedCount = importedActivities,
                skippedCount = skipped,
                duplicateCandidates = dbDuplicateCount,
                failedCount = failed,
                reconciliationNotes = if (diffs.isEmpty()) "All account balances match source closing balances." else diffs.joinToString("\n"),
                rawAuditJson = auditJson,
                isRolledBack = false
            )
        )

        ImportCommitReport(
            batchId = batchId,
            fileName = preview.fileName,
            totalSourceRecords = preview.activities.size + preview.accounts.size + preview.categories.size,
            importedActivities = importedActivities,
            importedAccounts = importedAccounts,
            importedCategories = importedCategories,
            skippedRecords = skipped,
            duplicateCandidates = dbDuplicateCount,
            failedRecords = failed,
            pairedTransfers = pairedTransfers,
            reconciliationDiffs = diffs
        )
    }

    private suspend fun adjustAccountRounded(db: AppDatabase, accountId: Long, delta: Double) {
        val acc = db.accountDao().getById(accountId) ?: return
        db.accountDao().setBalance(accountId, FinanceRepository.roundMoney(acc.currentBalance + delta))
    }

    // ---- Helpers ----
    private fun classifyVoucherType(rawType: String, amount: Double): String {
        val t = rawType.trim().uppercase()
        return when {
            t.contains("TRANSFER") || t == "TR" || t == "CONTRA" -> TransactionType.TRANSFER
            t.contains("REFUND") -> TransactionType.REFUND
            t.contains("ADJUST") || t.contains("OPENING") -> TransactionType.ADJUSTMENT
            t.contains("INCOME") || t.contains("RECEIPT") || t.contains("DEPOSIT") || t.contains("CREDIT") -> TransactionType.INCOME
            t.contains("EXPENSE") || t.contains("PAYMENT") || t.contains("WITHDRAW") || t.contains("DEBIT") -> TransactionType.EXPENSE
            amount > 0 -> TransactionType.INCOME
            amount < 0 -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }
    }

    private fun countTransferPairs(rows: List<ParsedActivityRow>): Int {
        val used = mutableSetOf<Int>()
        var pairs = 0
        for (i in rows.indices) {
            if (i in used) continue
            val rowDay = rows[i].dateMillis?.let { Formatters.formatDate(it, "yyyy-MM-dd") }
            if (rows[i].toAccountName.isNotBlank() && !rows[i].toAccountName.equals(rows[i].accountName, ignoreCase = true)) {
                used.add(i)
                pairs++
                continue
            }
            val m = (i + 1 until rows.size).firstOrNull { j ->
                val candDay = rows[j].dateMillis?.let { Formatters.formatDate(it, "yyyy-MM-dd") }
                j !in used &&
                    candDay == rowDay &&
                    abs(rows[j].voucherAmount) > 0.0001 &&
                    abs(abs(rows[j].voucherAmount) - abs(rows[i].voucherAmount)) < 0.01 &&
                    rows[j].accountName.trim().lowercase() != rows[i].accountName.trim().lowercase() &&
                    rows[i].voucherAmount * rows[j].voucherAmount < 0.0
            }
            if (m != null) {
                used.add(i)
                used.add(m)
                pairs++
            }
        }
        return pairs
    }

    private fun inferAccountType(title: String): String {
        val t = title.lowercase()
        return when {
            t.contains("cash") || t.contains("wallet hand") -> AccountType.CASH
            t.contains("easypaisa") || t.contains("jazzcash") || t.contains("nayapay") || t.contains("sadapay") || t.contains("wallet") -> AccountType.MOBILE_WALLET
            t.contains("credit") || t.contains("card") && !t.contains("debit") -> AccountType.CREDIT_CARD
            t.contains("saving") || t.contains("reserve") || t.contains("vault") || t.contains("committee") -> AccountType.SAVINGS
            t.contains("lend") || t.contains("loan") || t.contains("receiv") -> AccountType.PERSONAL_LENDING
            t.contains("bank") || t.contains("hbl") || t.contains("ubl") || t.contains("mcb") || t.contains("meezan") || t.contains("alfalah") || t.contains("standard") || t.contains("allied") -> AccountType.BANK
            else -> AccountType.OTHER
        }
    }

    private fun inferCategoryIcon(title: String, type: String): String {
        if (type == CategoryType.INCOME) return "payments"
        val t = title.lowercase()
        return when {
            t.contains("food") || t.contains("grocer") -> "shopping_basket"
            t.contains("din") || t.contains("tea") || t.contains("restaur") -> "restaurant"
            t.contains("bill") || t.contains("electr") || t.contains("gas") || t.contains("util") || t.contains("internet") -> "bolt"
            t.contains("rent") || t.contains("home") || t.contains("house") -> "home"
            t.contains("fuel") || t.contains("petrol") || t.contains("car") || t.contains("uber") || t.contains("trans") -> "directions_car"
            t.contains("med") || t.contains("health") || t.contains("doctor") || t.contains("pharm") -> "local_hospital"
            t.contains("edu") || t.contains("school") || t.contains("fee") || t.contains("book") -> "school"
            t.contains("shop") || t.contains("cloth") -> "shopping_bag"
            t.contains("travel") || t.contains("flight") || t.contains("hotel") -> "flight"
            t.contains("charity") || t.contains("zakat") || t.contains("sadq") || t.contains("gift") -> "volunteer_activism"
            else -> "receipt_long"
        }
    }

    private fun findSheet(
        sheets: Map<String, List<Map<String, String>>>,
        candidates: List<String>
    ): List<Map<String, String>>? {
        for (c in candidates) {
            val found = sheets.entries.firstOrNull { it.key.trim().equals(c, ignoreCase = true) }
            if (found != null) return found.value
        }
        for (c in candidates) {
            val found = sheets.entries.firstOrNull { it.key.uppercase().contains(c) }
            if (found != null) return found.value
        }
        return null
    }

    private fun col(row: Map<String, String>, vararg names: String): String {
        for (n in names) {
            val match = row.entries.firstOrNull { it.key.trim().equals(n, ignoreCase = true) }
            if (match != null && match.value.isNotBlank()) return match.value.trim()
        }
        return ""
    }

    private fun parseDouble(raw: String): Double {
        if (raw.isBlank()) return 0.0
        val cleaned = raw
            .replace("Rs.", "", ignoreCase = true)
            .replace("PKR", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .replace("(", "-")
            .replace(")", "")
            .trim()
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    private fun decodeText(bytes: ByteArray): String {
        return if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        } else {
            String(bytes, Charsets.UTF_8)
        }
    }

    private fun mapToJson(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    // ---- Pure Offline XLSX (OOXML) ZIP+XML Reader ----
    private fun readXlsxWorkbook(stream: InputStream): Map<String, List<Map<String, String>>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name.replace("\\", "/")] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetRels = entries["xl/_rels/workbook.xml.rels"]?.let { parseWorkbookRels(it) } ?: emptyMap()
        val sheetMeta = entries["xl/workbook.xml"]?.let { parseWorkbookSheets(it) } ?: emptyList()

        val result = linkedMapOf<String, List<Map<String, String>>>()
        sheetMeta.forEach { (sheetName, rId) ->
            val target = sheetRels[rId] ?: return@forEach
            val path = if (target.startsWith("/")) target.drop(1) else if (target.startsWith("xl/")) target else "xl/$target"
            val sheetBytes = entries[path] ?: return@forEach
            val rows = parseWorksheetXml(sheetBytes, sharedStrings)
            if (rows.size >= 2) {
                val headers = rows.first()
                val mapped = rows.drop(1).map { cells ->
                    val m = linkedMapOf<String, String>()
                    headers.forEachIndexed { idx, h ->
                        if (h.isNotBlank()) m[h.trim()] = cells.getOrNull(idx)?.trim().orEmpty()
                    }
                    m
                }
                result[sheetName] = mapped
            }
        }
        return result
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inText = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        sb.clear()
                    } else if (inSi && parser.name == "t") {
                        inText = true
                    }
                }
                XmlPullParser.TEXT -> if (inText) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") inText = false
                    else if (parser.name == "si") {
                        list.add(sb.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = parser.getAttributeValue(null, "Id")
                val target = parser.getAttributeValue(null, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) map[id] = target
            }
            event = parser.next()
        }
        return map
    }

    private fun parseWorkbookSheets(bytes: ByteArray): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet"
                val rId = parser.getAttributeValue(null, "r:id")
                    ?: parser.getAttributeValue("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                    ?: ""
                if (rId.isNotBlank()) list.add(name to rId)
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableListOf<String>()
        var currentColIdx = -1
        var cellType = ""
        var inV = false
        var inT = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        currentRow = mutableListOf()
                        currentColIdx = -1
                    }
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        val colLetters = ref.takeWhile { it.isLetter() }
                        currentColIdx = if (colLetters.isNotEmpty()) colLettersToIndex(colLetters) else currentRow.size
                        valueBuf.clear()
                    }
                    "v" -> inV = true
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> if (inV || inT) valueBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "c" -> {
                        val raw = valueBuf.toString()
                        val decoded = when (cellType) {
                            "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            else -> raw
                        }
                        while (currentRow.size < currentColIdx) currentRow.add("")
                        if (currentColIdx >= 0) {
                            if (currentColIdx == currentRow.size) currentRow.add(decoded)
                            else currentRow[currentColIdx] = decoded
                        }
                    }
                    "row" -> {
                        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colLettersToIndex(letters: String): Int {
        var idx = 0
        for (ch in letters.uppercase()) {
            idx = idx * 26 + (ch - 'A' + 1)
        }
        return idx - 1
    }

    private fun readSpreadsheetMlXml(xmlText: String): Map<String, List<Map<String, String>>> {
        val result = linkedMapOf<String, List<Map<String, String>>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlText.toByteArray(Charsets.UTF_8)), "UTF-8")
        var currentSheet = "Sheet1"
        var rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        var inData = false
        val sb = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "Worksheet" -> {
                        currentSheet = parser.getAttributeValue(null, "ss:Name") ?: "Sheet1"
                        rows = mutableListOf()
                    }
                    "Row" -> row = mutableListOf()
                    "Data" -> { inData = true; sb.clear() }
                }
                XmlPullParser.TEXT -> if (inData) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "Data" -> { inData = false; row.add(sb.toString()) }
                    "Row" -> if (row.any { it.isNotBlank() }) rows.add(row)
                    "Worksheet" -> {
                        if (rows.size >= 2) {
                            val headers = rows.first()
                            result[currentSheet] = rows.drop(1).map { cells ->
                                val m = linkedMapOf<String, String>()
                                headers.forEachIndexed { idx, h -> m[h.trim()] = cells.getOrNull(idx)?.trim().orEmpty() }
                                m
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    // ---- RFC 4180 CSV Reader ----
    fun parseCsvToMaps(csv: String): List<Map<String, String>> {
        val allRows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < csv.length && csv[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else inQuotes = false
                    } else field.append(ch)
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(field.toString().trim())
                    field.clear()
                }
                ch == '\r' -> {}
                ch == '\n' -> {
                    currentRow.add(field.toString().trim())
                    field.clear()
                    if (currentRow.any { it.isNotBlank() }) allRows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotBlank() }) allRows.add(currentRow.toList())
        }
        if (allRows.size < 2) return emptyList()
        val headers = allRows.first()
        return allRows.drop(1).map { cells ->
            val m = linkedMapOf<String, String>()
            headers.forEachIndexed { idx, h -> m[h.trim()] = cells.getOrNull(idx)?.trim().orEmpty() }
            m
        }
    }
}
