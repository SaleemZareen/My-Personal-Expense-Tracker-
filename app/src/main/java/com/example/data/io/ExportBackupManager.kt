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

    private const val BACKUP_VERSION = 1

    suspend fun buildJsonBackup(db: AppDatabase, passphrase: String? = null): String {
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
                })
            }
        })
        payload.put("categories", JSONArray().apply {
            db.categoryDao().getAll().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("parentId", c.parentId ?: JSONObject.NULL)
                    put("type", c.type); put("iconKey", c.iconKey); put("colorHex", c.colorHex)
                    put("monthlyBudget", c.monthlyBudget); put("isArchived", c.isArchived)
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
                    put("categoryId", t.categoryId ?: JSONObject.NULL); put("description", t.description)
                    put("notes", t.notes); put("tags", t.tags); put("event", t.event); put("place", t.place)
                    put("transferGroupId", t.transferGroupId ?: JSONObject.NULL)
                    put("sourceVoucherType", t.sourceVoucherType)
                })
            }
        })
        payload.put("budgets", JSONArray().apply {
            db.budgetDao().getAll().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("name", b.name); put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("limitAmount", b.limitAmount); put("periodType", b.periodType)
                    put("startDateMillis", b.startDateMillis); put("endDateMillis", b.endDateMillis)
                    put("notes", b.notes); put("isActive", b.isActive)
                })
            }
        })
        payload.put("goals", JSONArray().apply {
            db.goalDao().getAllGoals().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
                    put("currentAmount", g.currentAmount); put("targetDateMillis", g.targetDateMillis)
                    put("description", g.description); put("colorHex", g.colorHex); put("isCompleted", g.isCompleted)
                })
            }
        })
        payload.put("contacts", JSONArray().apply {
            db.contactDao().getAll().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("phone", c.phone)
                    put("email", c.email); put("notes", c.notes)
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
                })
            }
        })

        val payloadString = payload.toString()
        val checksum = sha256(payloadString)
        root.put("checksum", checksum)

        if (!passphrase.isNullOrBlank()) {
            val encrypted = encryptAesGcm(payloadString, passphrase)
            root.put("encrypted", true)
            root.put("cipher", "AES-256-GCM+PBKDF2")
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
        val root = JSONObject(rawText)
        val isEncrypted = root.optBoolean("encrypted", false)
        val payloadString = if (isEncrypted) {
            require(!passphrase.isNullOrBlank()) { "Passphrase required to decrypt this backup." }
            decryptAesGcm(
                saltB64 = root.getString("salt"),
                ivB64 = root.getString("iv"),
                cipherB64 = root.getString("payload"),
                passphrase = passphrase
            )
        } else {
            root.getJSONObject("payload").toString()
        }

        val expectedChecksum = root.optString("checksum", "")
        val checksumValid = expectedChecksum.isEmpty() || sha256(payloadString) == expectedChecksum
        val payload = JSONObject(payloadString)

        return db.withTransaction {
            db.transactionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.goalDao().deleteAllMovements()
            db.goalDao().deleteAllGoals()
            db.debtDao().deleteAllRepayments()
            db.debtDao().deleteAllDebts()
            db.contactDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()

            val accArr = payload.optJSONArray("accounts") ?: JSONArray()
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
                        sourceClosingBalance = if (o.isNull("sourceClosingBalance")) null else o.optDouble("sourceClosingBalance")
                    )
                )
            }

            val catArr = payload.optJSONArray("categories") ?: JSONArray()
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
                        isArchived = o.optBoolean("isArchived", false)
                    )
                )
            }

            val txArr = payload.optJSONArray("transactions") ?: JSONArray()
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
                        description = o.optString("description", ""),
                        notes = o.optString("notes", ""),
                        tags = o.optString("tags", ""),
                        event = o.optString("event", ""),
                        place = o.optString("place", ""),
                        transferGroupId = if (o.isNull("transferGroupId")) null else o.optString("transferGroupId"),
                        sourceVoucherType = o.optString("sourceVoucherType", "")
                    )
                )
            }

            val budgetArr = payload.optJSONArray("budgets") ?: JSONArray()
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
                        isActive = o.optBoolean("isActive", true)
                    )
                )
            }

            val goalArr = payload.optJSONArray("goals") ?: JSONArray()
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
                        isCompleted = o.optBoolean("isCompleted", false)
                    )
                )
            }

            val contactArr = payload.optJSONArray("contacts") ?: JSONArray()
            for (i in 0 until contactArr.length()) {
                val o = contactArr.getJSONObject(i)
                db.contactDao().insert(
                    ContactEntity(
                        id = o.optLong("id", 0),
                        name = o.getString("name"),
                        phone = o.optString("phone", ""),
                        email = o.optString("email", ""),
                        notes = o.optString("notes", "")
                    )
                )
            }

            val debtArr = payload.optJSONArray("debts") ?: JSONArray()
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
                        isSettled = o.optBoolean("isSettled", false)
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
                    String.format("%.2f", signed),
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
            listOf("Voucher Type", "Voucher Date", "Voucher Amount", "Description", "Category Name", "Account Name", "Tags", "Events", "Place")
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
                    String.format("%.2f", signed),
                    tx.description,
                    tx.categoryId?.let { catMap[it]?.name }.orEmpty(),
                    accMap[tx.accountId]?.name.orEmpty(),
                    tx.tags,
                    tx.event,
                    tx.place
                )
            )
        }

        val accRows = mutableListOf(listOf("Title", "Opening Balance", "Balance Amount", "Closing Balance"))
        accounts.forEach { a ->
            accRows.add(listOf(a.name, String.format("%.2f", a.openingBalance), String.format("%.2f", a.currentBalance), String.format("%.2f", a.currentBalance)))
        }

        val catRows = mutableListOf(listOf("Title", "Balance Amount", "Category Type"))
        categories.forEach { c ->
            val sum = transactions.filter { it.categoryId == c.id }.sumOf { it.amount }
            catRows.add(listOf(c.name, String.format("%.2f", sum), c.type))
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

        summaryLines.forEach { (k, v) ->
            canvas.drawText(k, 40f, y, bodyPaint)
            val vW = titlePaint.measureText(v).coerceAtMost(200f)
            canvas.drawText(v, pageWidth - 40f - vW.coerceAtLeast(80f), y, Paint(bodyPaint).apply { isFakeBoldText = true })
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
            canvas.drawText(col3.take(20), 445f, y, Paint(bodyPaint).apply { isFakeBoldText = true })
            y += 17f
        }

        doc.finishPage(page)
        doc.writeTo(output)
        doc.close()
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
        val escaped = value.replace("\"", "\"\"")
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

    private fun encryptAesGcm(plainText: String, passphrase: String): Triple<String, String, String> {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val iv = ByteArray(12).apply { SecureRandom().nextBytes(this) }
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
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

    private fun decryptAesGcm(saltB64: String, ivB64: String, cipherB64: String, passphrase: String): String {
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(ivB64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(cipherB64, Base64.NO_WRAP)
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
        val secretKey = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }
}
