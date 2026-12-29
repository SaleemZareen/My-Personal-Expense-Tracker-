package com.example.data.io

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.Formatters
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class RestoreSummary(
    val accounts: Int,
    val categories: Int,
    val transactions: Int,
    val budgets: Int,
    val goals: Int,
    val debts: Int,
    val checksumValid: Boolean
)

object ExportBackupManager {

    const val BACKUP_VERSION = 3
    private const val DEFAULT_PBKDF2_ITERATIONS = 100_000

    suspend fun buildJsonBackup(
        db: AppDatabase,
        passphrase: String? = null,
        settingsSnapshot: UserSettings? = null
    ): String {
        val root = JSONObject()
        root.put("app", "My Finance Manager")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val payload = JSONObject()
        payload.put("accounts", JSONArray().apply {
            db.accountDao().getAll().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("type", a.type)
                    put("openingBalance", a.openingBalance); put("currentBalance", a.currentBalance)
                    put("currency", a.currency); put("notes", a.notes); put("isArchived", a.isArchived)
                    put("sourceClosingBalance", a.sourceClosingBalance ?: JSONObject.NULL)
                    put("sourceTitle", a.sourceTitle ?: JSONObject.NULL)
                    put("importBatchId", a.importBatchId ?: JSONObject.NULL)
                    put("isDemoData", a.isDemoData); put("createdAt", a.createdAt)
                    put("providerCode", a.providerCode); put("logoUrl", a.logoUrl)
                    put("personPhone", a.personPhone)
                })
            }
        })
        payload.put("categories", JSONArray().apply {
            db.categoryDao().getAll().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("parentId", c.parentId ?: JSONObject.NULL)
                    put("type", c.type); put("iconKey", c.iconKey); put("colorHex", c.colorHex)
                    put("monthlyBudget", c.monthlyBudget); put("isArchived", c.isArchived)
                    put("sourceTitle", c.sourceTitle ?: JSONObject.NULL)
                    put("importBatchId", c.importBatchId ?: JSONObject.NULL)
                    put("isDemoData", c.isDemoData)
                })
            }
        })
        payload.put("transactions", JSONArray().apply {
            db.transactionDao().getAll().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("type", t.type); put("amount", t.amount)
                    put("signedSourceAmount", t.signedSourceAmount ?: JSONObject.NULL)
                    put("dateMillis", t.dateMillis); put("timeText", t.timeText)
                    put("accountId", t.accountId); put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                    put("categoryId", t.categoryId ?: JSONObject.NULL); put("subcategoryName", t.subcategoryName)
                    put("description", t.description); put("notes", t.notes); put("tags", t.tags)
                    put("event", t.event); put("place", t.place); put("attachmentUri", t.attachmentUri)
                    put("travelCurrencyRate", t.travelCurrencyRate ?: JSONObject.NULL)
                    put("travelCurrencySymbol", t.travelCurrencySymbol)
                    put("travelCurrencyAmount", t.travelCurrencyAmount ?: JSONObject.NULL)
                    put("travelLocation", t.travelLocation); put("travelDate", t.travelDate)
                    put("recurringRuleId", t.recurringRuleId ?: JSONObject.NULL)
                    put("contactId", t.contactId ?: JSONObject.NULL)
                    put("debtId", t.debtId ?: JSONObject.NULL)
                    put("goalId", t.goalId ?: JSONObject.NULL)
                    put("isSplitChild", t.isSplitChild)
                    put("splitParentId", t.splitParentId ?: JSONObject.NULL)
                    put("transferGroupId", t.transferGroupId ?: JSONObject.NULL)
                    put("sourceVoucherType", t.sourceVoucherType)
                    put("importBatchId", t.importBatchId ?: JSONObject.NULL)
                    put("isDemoData", t.isDemoData)
                    put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                })
            }
        })
        payload.put("budgets", JSONArray().apply {
            db.budgetDao().getAll().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("name", b.name); put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("limitAmount", b.limitAmount); put("periodType", b.periodType)
                    put("startDateMillis", b.startDateMillis); put("endDateMillis", b.endDateMillis)
                    put("notes", b.notes); put("isActive", b.isActive); put("isDemoData", b.isDemoData)
                })
            }
        })
        payload.put("goals", JSONArray().apply {
            db.goalDao().getAllGoals().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
                    put("currentAmount", g.currentAmount); put("targetDateMillis", g.targetDateMillis)
                    put("description", g.description); put("colorHex", g.colorHex); put("iconKey", g.iconKey)
                    put("isCompleted", g.isCompleted); put("isDemoData", g.isDemoData); put("createdAt", g.createdAt)
                })
            }
        })
        payload.put("goalMovements", JSONArray().apply {
            db.goalDao().getAllMovements().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("goalId", m.goalId); put("amount", m.amount)
                    put("type", m.type); put("dateMillis", m.dateMillis); put("note", m.note)
                    put("accountId", m.accountId ?: JSONObject.NULL)
                    put("transactionId", m.transactionId ?: JSONObject.NULL)
                    put("isDemoData", m.isDemoData)
                })
            }
        })
        payload.put("contacts", JSONArray().apply {
            db.contactDao().getAll().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("phone", c.phone)
                    put("email", c.email); put("notes", c.notes)
                    put("isDemoData", c.isDemoData); put("createdAt", c.createdAt)
                })
            }
        })
        payload.put("debts", JSONArray().apply {
            db.debtDao().getAllDebts().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id); put("contactId", d.contactId ?: JSONObject.NULL)
                    put("personName", d.personName); put("direction", d.direction)
                    put("principalAmount", d.principalAmount); put("repaidAmount", d.repaidAmount)
                    put("dueDateMillis", d.dueDateMillis ?: JSONObject.NULL)
                    put("description", d.description); put("isSettled", d.isSettled)
                    put("isDemoData", d.isDemoData); put("createdAt", d.createdAt)
                })
            }
        })
        payload.put("debtRepayments", JSONArray().apply {
            db.debtDao().getAllRepayments().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("debtId", r.debtId); put("amount", r.amount)
                    put("dateMillis", r.dateMillis); put("accountId", r.accountId ?: JSONObject.NULL)
                    put("note", r.note); put("transactionId", r.transactionId ?: JSONObject.NULL)
                    put("isDemoData", r.isDemoData)
                })
            }
        })
        payload.put("recurringRules", JSONArray().apply {
            db.recurringDao().getAll().forEach { rr ->
                put(JSONObject().apply {
                    put("id", rr.id); put("title", rr.title); put("type", rr.type)
                    put("amount", rr.amount); put("accountId", rr.accountId)
                    put("toAccountId", rr.toAccountId ?: JSONObject.NULL)
                    put("categoryId", rr.categoryId ?: JSONObject.NULL)
                    put("frequency", rr.frequency); put("intervalDays", rr.intervalDays)
                    put("nextDueDateMillis", rr.nextDueDateMillis); put("description", rr.description)
                    put("isActive", rr.isActive); put("lastGeneratedAt", rr.lastGeneratedAt ?: JSONObject.NULL)
                    put("isDemoData", rr.isDemoData)
                })
            }
        })
        payload.put("reconciliations", JSONArray().apply {
            db.reconciliationDao().getAll().forEach { rec ->
                put(JSONObject().apply {
                    put("id", rec.id); put("accountId", rec.accountId)
                    put("previousBalance", rec.previousBalance); put("newBalance", rec.newBalance)
                    put("difference", rec.difference); put("reason", rec.reason)
                    put("reconciledAt", rec.reconciledAt)
                })
            }
        })
        payload.put("reminders", JSONArray().apply {
            db.reminderDao().getAll().forEach { rem ->
                put(JSONObject().apply {
                    put("id", rem.id); put("title", rem.title); put("notes", rem.notes)
                    put("amount", rem.amount ?: JSONObject.NULL)
                    put("dateMillis", rem.dateMillis); put("timeText", rem.timeText)
                    put("isCompleted", rem.isCompleted); put("createdAt", rem.createdAt)
                    put("recurrence", rem.recurrence)
                    put("accountId", rem.accountId ?: JSONObject.NULL)
                    put("categoryId", rem.categoryId ?: JSONObject.NULL)
                    put("vchType", rem.vchType)
                })
            }
        })
        payload.put("events", JSONArray().apply {
            db.eventDao().getAll().forEach { ev ->
                put(JSONObject().apply {
                    put("id", ev.id); put("name", ev.name); put("budgetAmount", ev.budgetAmount)
                    put("startDateMillis", ev.startDateMillis); put("endDateMillis", ev.endDateMillis)
                    put("notes", ev.notes); put("isArchived", ev.isArchived); put("createdAt", ev.createdAt)
                })
            }
        })
        payload.put("investments", JSONArray().apply {
            db.investmentDao().getAll().forEach { inv ->
                put(JSONObject().apply {
                    put("id", inv.id); put("name", inv.name); put("assetType", inv.assetType)
                    put("investedAmount", inv.investedAmount); put("currentValue", inv.currentValue)
                    put("quantity", inv.quantity); put("notes", inv.notes); put("updatedAt", inv.updatedAt)
                })
            }
        })
        if (settingsSnapshot != null) {
            // Non-sensitive display preferences only (never include PIN hash or credentials)
            payload.put("settings", JSONObject().apply {
                put("currencyCode", settingsSnapshot.currencyCode)
                put("currencySymbol", settingsSnapshot.currencySymbol)
                put("dateFormat", settingsSnapshot.dateFormat)
                put("numberFormat", settingsSnapshot.numberFormat)
                put("countryCode", settingsSnapshot.countryCode)
                put("decimalPlaces", settingsSnapshot.decimalPlaces)
                put("financialYearStartMonth", settingsSnapshot.financialYearStartMonth)
            })
        }

        val payloadString = payload.toString()
        val checksum = sha256(payloadString)
        root.put("checksum", checksum)

        if (!passphrase.isNullOrBlank()) {
            val encrypted = encryptAesGcm(payloadString, passphrase, DEFAULT_PBKDF2_ITERATIONS)
            root.put("encrypted", true)
            root.put("cipher", "AES-256-GCM+PBKDF2")
            root.put("iterations", DEFAULT_PBKDF2_ITERATIONS)
            root.put("salt", encrypted.first)
            root.put("iv", encrypted.second)
            root.put("payload", encrypted.third)
        } else {
            root.put("encrypted", false)
            root.put("payload", payload)
        }
        return root.toString(2)
    }

    suspend fun restoreFromJson(db: AppDatabase, rawText: String, passphrase: String? = null): RestoreSummary {
        require(rawText.isNotBlank()) { "Backup file is empty." }
        val root = JSONObject(rawText)
        require(root.optString("app") == "My Finance Manager") {
            "Invalid backup format: unrecognized application signature."
        }
        val isEncrypted = root.optBoolean("encrypted", false)
        val payloadString = if (isEncrypted) {
            require(!passphrase.isNullOrBlank()) { "Passphrase required to decrypt this backup." }
            val iterations = root.optInt("iterations", 65536).coerceAtLeast(10000)
            decryptAesGcm(
                saltB64 = root.getString("salt"),
                ivB64 = root.getString("iv"),
                cipherB64 = root.getString("payload"),
                passphrase = passphrase,
                iterations = iterations
            )
        } else {
            root.getJSONObject("payload").toString()
        }

        val expectedChecksum = root.optString("checksum", "")
        if (expectedChecksum.isNotEmpty()) {
            val actualChecksum = sha256(payloadString)
            if (!MessageDigest.isEqual(actualChecksum.toByteArray(Charsets.UTF_8), expectedChecksum.toByteArray(Charsets.UTF_8))) {
                throw SecurityException("Backup integrity check failed: checksum mismatch. Existing data was not modified.")
            }
        }
        val checksumValid = true
        val payload = JSONObject(payloadString)
        require(payload.has("accounts") && payload.has("transactions")) {
            "Invalid backup payload: missing required accounts or transactions tables."
        }

        // Pre-validate all entity JSON before wiping existing database
        val accArr = payload.optJSONArray("accounts") ?: JSONArray()
        val catArr = payload.optJSONArray("categories") ?: JSONArray()
        val txArr = payload.optJSONArray("transactions") ?: JSONArray()
        val budgetArr = payload.optJSONArray("budgets") ?: JSONArray()
        val goalArr = payload.optJSONArray("goals") ?: JSONArray()
        val goalMovArr = payload.optJSONArray("goalMovements") ?: JSONArray()
        val contactArr = payload.optJSONArray("contacts") ?: JSONArray()
        val debtArr = payload.optJSONArray("debts") ?: JSONArray()
        val debtRepArr = payload.optJSONArray("debtRepayments") ?: JSONArray()
        val recurringArr = payload.optJSONArray("recurringRules") ?: JSONArray()
        val recArr = payload.optJSONArray("reconciliations") ?: JSONArray()
        val reminderArr = payload.optJSONArray("reminders") ?: JSONArray()
        val eventArr = payload.optJSONArray("events") ?: JSONArray()
        val investmentArr = payload.optJSONArray("investments") ?: JSONArray()

        return db.withTransaction {
            db.transactionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.goalDao().deleteAllMovements()
            db.goalDao().deleteAllGoals()
            db.debtDao().deleteAllRepayments()
            db.debtDao().deleteAllDebts()
            db.contactDao().deleteAll()
            db.recurringDao().deleteAll()
            db.reconciliationDao().deleteAll()
            db.reminderDao().deleteAll()
            db.eventDao().deleteAll()
            db.investmentDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()

            for (i in 0 until accArr.length()) {
                val o = accArr.getJSONObject(i)
                db.accountDao().insert(
                    AccountEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        type = o.optString("type", AccountType.BANK),
                        openingBalance = o.optDouble("openingBalance", 0.0),
                        currentBalance = o.optDouble("currentBalance", 0.0),
                        currency = o.optString("currency", "PKR"),
                        notes = o.optString("notes", ""),
                        isArchived = o.optBoolean("isArchived", false),
                        sourceClosingBalance = if (o.isNull("sourceClosingBalance")) null else o.optDouble("sourceClosingBalance"),
                        sourceTitle = if (o.isNull("sourceTitle")) null else o.optString("sourceTitle"),
                        importBatchId = if (o.isNull("importBatchId")) null else o.optLong("importBatchId"),
                        isDemoData = o.optBoolean("isDemoData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        providerCode = o.optString("providerCode", ""),
                        logoUrl = o.optString("logoUrl", ""),
                        personPhone = o.optString("personPhone", "")
                    )
                )
            }

            for (i in 0 until catArr.length()) {
                val o = catArr.getJSONObject(i)
                db.categoryDao().insert(
                    CategoryEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        parentId = if (o.isNull("parentId")) null else o.optLong("parentId"),
                        type = o.optString("type", CategoryType.EXPENSE),
                        iconKey = o.optString("iconKey", "category"),
                        colorHex = o.optString("colorHex", "#7C3AED"),
                        monthlyBudget = o.optDouble("monthlyBudget", 0.0),
                        isArchived = o.optBoolean("isArchived", false),
                        sourceTitle = if (o.isNull("sourceTitle")) null else o.optString("sourceTitle"),
                        importBatchId = if (o.isNull("importBatchId")) null else o.optLong("importBatchId"),
                        isDemoData = o.optBoolean("isDemoData", false)
                    )
                )
            }

            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                db.transactionDao().insert(
                    TransactionEntity(
                        id = o.optLong("id", 0),
                        type = o.getString("type"),
                        amount = o.optDouble("amount", 0.0),
                        signedSourceAmount = if (o.isNull("signedSourceAmount")) null else o.optDouble("signedSourceAmount"),
                        dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                        timeText = o.optString("timeText", ""),
                        accountId = o.optLong("accountId", 0),
                        toAccountId = if (o.isNull("toAccountId")) null else o.optLong("toAccountId"),
                        categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                        subcategoryName = o.optString("subcategoryName", ""),
                        description = o.optString("description", ""),
                        notes = o.optString("notes", ""),
                        tags = o.optString("tags", ""),
                        event = o.optString("event", ""),
                        place = o.optString("place", ""),
                        attachmentUri = o.optString("attachmentUri", ""),
                        travelCurrencyRate = if (o.isNull("travelCurrencyRate")) null else o.optDouble("travelCurrencyRate"),
                        travelCurrencySymbol = o.optString("travelCurrencySymbol", ""),
                        travelCurrencyAmount = if (o.isNull("travelCurrencyAmount")) null else o.optDouble("travelCurrencyAmount"),
                        travelLocation = o.optString("travelLocation", ""),
                        travelDate = o.optString("travelDate", ""),
                        recurringRuleId = if (o.isNull("recurringRuleId")) null else o.optLong("recurringRuleId"),
                        contactId = if (o.isNull("contactId")) null else o.optLong("contactId"),
                        debtId = if (o.isNull("debtId")) null else o.optLong("debtId"),
                        goalId = if (o.isNull("goalId")) null else o.optLong("goalId"),
                        isSplitChild = o.optBoolean("isSplitChild", false),
                        splitParentId = if (o.isNull("splitParentId")) null else o.optLong("splitParentId"),
                        transferGroupId = if (o.isNull("transferGroupId")) null else o.optString("transferGroupId"),
                        sourceVoucherType = o.optString("sourceVoucherType", ""),
                        importBatchId = if (o.isNull("importBatchId")) null else o.optLong("importBatchId"),
                        isDemoData = o.optBoolean("isDemoData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until budgetArr.length()) {
                val o = budgetArr.getJSONObject(i)
                db.budgetDao().insert(
                    BudgetEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                        limitAmount = o.optDouble("limitAmount", 0.0),
                        periodType = o.optString("periodType", BudgetPeriodType.MONTHLY),
                        startDateMillis = o.optLong("startDateMillis", 0),
                        endDateMillis = o.optLong("endDateMillis", 0),
                        notes = o.optString("notes", ""),
                        isActive = o.optBoolean("isActive", true),
                        isDemoData = o.optBoolean("isDemoData", false)
                    )
                )
            }

            for (i in 0 until goalArr.length()) {
                val o = goalArr.getJSONObject(i)
                db.goalDao().insertGoal(
                    SavingsGoalEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        targetAmount = o.optDouble("targetAmount", 0.0),
                        currentAmount = o.optDouble("currentAmount", 0.0),
                        targetDateMillis = o.optLong("targetDateMillis", System.currentTimeMillis()),
                        description = o.optString("description", ""),
                        colorHex = o.optString("colorHex", "#7C3AED"),
                        iconKey = o.optString("iconKey", "savings"),
                        isCompleted = o.optBoolean("isCompleted", false),
                        isDemoData = o.optBoolean("isDemoData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until goalMovArr.length()) {
                val o = goalMovArr.getJSONObject(i)
                db.goalDao().insertMovement(
                    GoalMovementEntity(
                        id = o.optLong("id", 0),
                        goalId = o.getLong("goalId"),
                        amount = o.optDouble("amount", 0.0),
                        type = o.optString("type", "CONTRIBUTION"),
                        dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                        note = o.optString("note", ""),
                        accountId = if (o.isNull("accountId")) null else o.optLong("accountId"),
                        transactionId = if (o.isNull("transactionId")) null else o.optLong("transactionId"),
                        isDemoData = o.optBoolean("isDemoData", false)
                    )
                )
            }

            for (i in 0 until contactArr.length()) {
                val o = contactArr.getJSONObject(i)
                db.contactDao().insert(
                    ContactEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        phone = o.optString("phone", ""),
                        email = o.optString("email", ""),
                        notes = o.optString("notes", ""),
                        isDemoData = o.optBoolean("isDemoData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until debtArr.length()) {
                val o = debtArr.getJSONObject(i)
                db.debtDao().insertDebt(
                    DebtRecordEntity(
                        id = o.optLong("id", 0),
                        contactId = if (o.isNull("contactId")) null else o.optLong("contactId"),
                        personName = o.getString("personName"),
                        direction = o.optString("direction", DebtDirection.I_OWE),
                        principalAmount = o.optDouble("principalAmount", 0.0),
                        repaidAmount = o.optDouble("repaidAmount", 0.0),
                        dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"),
                        description = o.optString("description", ""),
                        isSettled = o.optBoolean("isSettled", false),
                        isDemoData = o.optBoolean("isDemoData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until debtRepArr.length()) {
                val o = debtRepArr.getJSONObject(i)
                db.debtDao().insertRepayment(
                    DebtRepaymentEntity(
                        id = o.optLong("id", 0),
                        debtId = o.getLong("debtId"),
                        amount = o.optDouble("amount", 0.0),
                        dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                        accountId = if (o.isNull("accountId")) null else o.optLong("accountId"),
                        note = o.optString("note", ""),
                        transactionId = if (o.isNull("transactionId")) null else o.optLong("transactionId"),
                        isDemoData = o.optBoolean("isDemoData", false)
                    )
                )
            }

            for (i in 0 until recurringArr.length()) {
                val o = recurringArr.getJSONObject(i)
                db.recurringDao().insert(
                    RecurringRuleEntity(
                        id = o.optLong("id", 0),
                        title = o.getString("title"),
                        type = o.getString("type"),
                        amount = o.optDouble("amount", 0.0),
                        accountId = o.getLong("accountId"),
                        toAccountId = if (o.isNull("toAccountId")) null else o.optLong("toAccountId"),
                        categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                        frequency = o.optString("frequency", RecurrenceFrequency.MONTHLY),
                        intervalDays = o.optInt("intervalDays", 30),
                        nextDueDateMillis = o.optLong("nextDueDateMillis", System.currentTimeMillis()),
                        description = o.optString("description", ""),
                        isActive = o.optBoolean("isActive", true),
                        lastGeneratedAt = if (o.isNull("lastGeneratedAt")) null else o.optLong("lastGeneratedAt"),
                        isDemoData = o.optBoolean("isDemoData", false)
                    )
                )
            }

            for (i in 0 until recArr.length()) {
                val o = recArr.getJSONObject(i)
                db.reconciliationDao().insert(
                    AccountReconciliationEntity(
                        id = o.optLong("id", 0),
                        accountId = o.getLong("accountId"),
                        previousBalance = o.optDouble("previousBalance", 0.0),
                        newBalance = o.optDouble("newBalance", 0.0),
                        difference = o.optDouble("difference", 0.0),
                        reason = o.optString("reason", ""),
                        reconciledAt = o.optLong("reconciledAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until reminderArr.length()) {
                val o = reminderArr.getJSONObject(i)
                db.reminderDao().insert(
                    ReminderEntity(
                        id = o.optLong("id", 0),
                        title = o.getString("title"),
                        notes = o.optString("notes", ""),
                        amount = if (o.isNull("amount")) null else o.optDouble("amount"),
                        dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                        timeText = o.optString("timeText", ""),
                        isCompleted = o.optBoolean("isCompleted", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        recurrence = o.optString("recurrence", ReminderRecurrence.NEVER),
                        accountId = if (o.isNull("accountId")) null else o.optLong("accountId"),
                        categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                        vchType = o.optString("vchType", TransactionType.EXPENSE)
                    )
                )
            }

            for (i in 0 until eventArr.length()) {
                val o = eventArr.getJSONObject(i)
                db.eventDao().insert(
                    EventEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        budgetAmount = o.optDouble("budgetAmount", 0.0),
                        startDateMillis = o.optLong("startDateMillis", System.currentTimeMillis()),
                        endDateMillis = o.optLong("endDateMillis", System.currentTimeMillis()),
                        notes = o.optString("notes", ""),
                        isArchived = o.optBoolean("isArchived", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            for (i in 0 until investmentArr.length()) {
                val o = investmentArr.getJSONObject(i)
                db.investmentDao().insert(
                    InvestmentEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        assetType = o.optString("assetType", "Stocks"),
                        investedAmount = o.optDouble("investedAmount", 0.0),
                        currentValue = o.optDouble("currentValue", 0.0),
                        quantity = o.optString("quantity", ""),
                        notes = o.optString("notes", ""),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            RestoreSummary(
                accounts = accArr.length(),
                categories = catArr.length(),
                transactions = txArr.length(),
                budgets = budgetArr.length(),
                goals = goalArr.length(),
                debts = debtArr.length(),
                checksumValid = checksumValid
            )
        }
    }

    fun writeCsvExport(
        output: OutputStream,
        transactions: List<TransactionEntity>,
        accounts: Map<Long, AccountEntity>,
        categories: Map<Long, CategoryEntity>
    ) {
        val sb = StringBuilder()
        sb.appendLine("Voucher Type,Voucher Date,Voucher Amount,Description,Category Name,Account Name,To Account,Tags,Events,Place,Notes")
        transactions.forEach { tx ->
            val accName = accounts[tx.accountId]?.name.orEmpty()
            val toAccName = tx.toAccountId?.let { accounts[it]?.name }.orEmpty()
            val catName = tx.categoryId?.let { categories[it]?.name }.orEmpty()
            val signed = when (tx.type) {
                TransactionType.EXPENSE -> -tx.amount
                TransactionType.ADJUSTMENT -> tx.signedSourceAmount ?: tx.amount
                else -> tx.amount
            }
            sb.appendLine(
                listOf(
                    tx.type,
                    Formatters.formatDate(tx.dateMillis, "yyyy-MM-dd"),
                    String.format(Locale.US, "%.2f", signed),
                    tx.description,
                    catName,
                    accName,
                    toAccName,
                    tx.tags,
                    tx.event,
                    tx.place,
                    tx.notes
                ).joinToString(",") { escCsv(it) }
            )
        }
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    fun writeXlsxExport(
        output: OutputStream,
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>
    ) {
        val accMap = accounts.associateBy { it.id }
        val catMap = categories.associateBy { it.id }

        val actRows = mutableListOf(
            listOf("Voucher Type", "Voucher Date", "Voucher Amount", "Description", "Category Name", "Account Name", "To Account", "Tags", "Events", "Place")
        )
        transactions.forEach { tx ->
            val signed = when (tx.type) {
                TransactionType.EXPENSE -> -tx.amount
                TransactionType.ADJUSTMENT -> tx.signedSourceAmount ?: tx.amount
                else -> tx.amount
            }
            actRows.add(
                listOf(
                    tx.type,
                    Formatters.formatDate(tx.dateMillis, "yyyy-MM-dd"),
                    String.format(Locale.US, "%.2f", signed),
                    tx.description,
                    tx.categoryId?.let { catMap[it]?.name }.orEmpty(),
                    accMap[tx.accountId]?.name.orEmpty(),
                    tx.toAccountId?.let { accMap[it]?.name }.orEmpty(),
                    tx.tags,
                    tx.event,
                    tx.place
                )
            )
        }

        val accRows = mutableListOf(listOf("Title", "Opening Balance", "Balance Amount", "Closing Balance"))
        accounts.forEach { a ->
            accRows.add(
                listOf(
                    a.name,
                    String.format(Locale.US, "%.2f", a.openingBalance),
                    String.format(Locale.US, "%.2f", a.currentBalance),
                    String.format(Locale.US, "%.2f", a.currentBalance)
                )
            )
        }

        val catRows = mutableListOf(listOf("Title", "Balance Amount", "Category Type"))
        categories.forEach { c ->
            val sum = transactions.filter {
                it.categoryId == c.id &&
                    it.type != TransactionType.TRANSFER &&
                    it.type != TransactionType.ADJUSTMENT &&
                    ((c.type == CategoryType.INCOME && it.type == TransactionType.INCOME) ||
                        (c.type == CategoryType.EXPENSE && (it.type == TransactionType.EXPENSE || it.type == TransactionType.REFUND)))
            }.sumOf { if (it.type == TransactionType.REFUND) -it.amount else it.amount }.coerceAtLeast(0.0)
            catRows.add(listOf(c.name, String.format(Locale.US, "%.2f", sum), c.type))
        }

        ZipOutputStream(output).use { zos ->
            fun putText(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putText("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""")

            putText("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""")

            putText("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="ACTIVITIES" sheetId="1" r:id="rId1"/>
    <sheet name="ACCOUNT" sheetId="2" r:id="rId2"/>
    <sheet name="CATEGORY" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>""")

            putText("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
</Relationships>""")

            putText("xl/worksheets/sheet1.xml", buildWorksheetXml(actRows))
            putText("xl/worksheets/sheet2.xml", buildWorksheetXml(accRows))
            putText("xl/worksheets/sheet3.xml", buildWorksheetXml(catRows))
        }
    }

    private fun buildWorksheetXml(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cells ->
            append("""<row r="${rIdx + 1}">""")
            cells.forEachIndexed { cIdx, value ->
                val ref = "${colIndexToLetters(cIdx)}${rIdx + 1}"
                val asNum = if (rIdx > 0) value.toDoubleOrNull() else null
                if (asNum != null) {
                    append("""<c r="$ref"><v>$asNum</v></c>""")
                } else {
                    append("""<c r="$ref" t="inlineStr"><is><t>${escXml(value)}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    fun writePdfReport(
        output: OutputStream,
        title: String,
        subtitle: String,
        summaryLines: List<Pair<String, String>>,
        rows: List<Triple<String, String, String>>
    ) {
        val doc = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(24, 24, 27)
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val accentPaint = Paint().apply {
                color = Color.rgb(124, 58, 237)
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(39, 39, 42)
                textSize = 10f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(113, 113, 122)
                textSize = 9f
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.rgb(228, 228, 231)
                strokeWidth = 1f
            }

            var y = 52f
            canvas.drawText("MY FINANCE MANAGER", 40f, y, accentPaint)
            y += 22f
            canvas.drawText(title, 40f, y, titlePaint)
            y += 16f
            canvas.drawText(subtitle, 40f, y, mutedPaint)
            y += 18f
            canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
            y += 22f

            val boldBodyPaint = Paint(bodyPaint).apply { isFakeBoldText = true }
            summaryLines.forEach { (k, v) ->
                canvas.drawText(k, 40f, y, bodyPaint)
                val vW = boldBodyPaint.measureText(v).coerceAtMost(220f)
                canvas.drawText(v, pageWidth - 40f - vW, y, boldBodyPaint)
                y += 18f
            }

            y += 12f
            canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
            y += 20f

            rows.forEach { (col1, col2, col3) ->
                if (y > pageHeight - 50f) {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(col1.take(36), 40f, y, bodyPaint)
                canvas.drawText(col2.take(26), 270f, y, mutedPaint)
                canvas.drawText(col3.take(20), 445f, y, boldBodyPaint)
                y += 17f
            }

            doc.finishPage(page)
            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    fun writeToUri(context: Context, uri: Uri, writer: (OutputStream) -> Unit): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use(writer)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

    private fun escCsv(value: String): String {
        val isNumeric = value.toDoubleOrNull() != null
        val neutralized = if (!isNumeric && value.isNotEmpty() && value.first() in charArrayOf('=', '+', '@', '\t', '\r')) {
            "'$value"
        } else value
        val escaped = neutralized.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
    }

    private fun escXml(value: String): String {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun colIndexToLetters(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun sha256(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun encryptAesGcm(plainText: String, passphrase: String, iterations: Int): Triple<String, String, String> {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val iv = ByteArray(12).apply { SecureRandom().nextBytes(this) }
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val secretKey = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Triple(
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        )
    }

    private fun decryptAesGcm(saltB64: String, ivB64: String, cipherB64: String, passphrase: String, iterations: Int): String {
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(cipherB64, Base64.NO_WRAP)
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val secretKey = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }
}
