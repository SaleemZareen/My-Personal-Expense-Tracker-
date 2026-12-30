package com.example

import com.example.data.io.HysabKytabParser
import com.example.data.local.TransactionType
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HysabKytabAndFormatterTest {

    @Test
    fun pakistaniNumberFormattingUsesThreeDigitGrouping() {
        assertEquals("Rs. 125,000", Formatters.formatAmount(125000.0, "Rs.", "PK", showDecimals = false))
        assertEquals("Rs. 516,949", Formatters.formatAmount(516949.0, "Rs.", "PK", showDecimals = false))
        assertEquals("Rs. 1,250,000.50", Formatters.formatAmount(1250000.5, "Rs.", "PK", showDecimals = true))
        assertEquals("-Rs. 45,000", Formatters.formatAmount(-45000.0, "Rs.", "PK", showDecimals = false))
        assertEquals("Rs. 125,000", Formatters.formatAmount(125000.0, "Rs.", "INTL", showDecimals = false))
    }

    @Test
    fun hysabKytabCsvDetectsTransfersAndDuplicates() {
        val csv = """
            Voucher Type,Voucher Date,Voucher Amount,Description,Category Name,Account Name,Tags,Events,Place
            Expense,2026-02-10,-4500,Grocery Run,Groceries,Cash,"food,home",Monthly,Imtiaz
            Expense,2026-02-10,-4500,Grocery Run,Groceries,Cash,"food,home",Monthly,Imtiaz
            Income,2026-02-01,185000,Salary,Salary,Meezan Bank,salary,,Office
            Transfer,2026-02-05,-25000,Move to Savings,,Meezan Bank,,,
            Transfer,2026-02-05,25000,Move to Savings,,Emergency Vault,,,
        """.trimIndent()

        val preview = HysabKytabParser.parseBytes(csv.toByteArray(Charsets.UTF_8), "test_export.csv")
        assertTrue(preview.errors.isEmpty())
        assertEquals(5, preview.activities.size)
        assertEquals(1, preview.duplicateCandidateCount)
        assertEquals(1, preview.pairedTransferCount)
        assertEquals(TransactionType.EXPENSE, preview.activities[0].mappedType)
        assertEquals(TransactionType.INCOME, preview.activities[2].mappedType)
        assertEquals(TransactionType.TRANSFER, preview.activities[3].mappedType)
        assertNotNull(preview.activities[0].dateMillis)
    }
}
