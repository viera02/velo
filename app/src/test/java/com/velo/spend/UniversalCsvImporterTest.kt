package com.velo.spend

import com.velo.spend.data.util.UniversalCsvImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalCsvImporterTest {

    @Test
    fun parsesVeloCsvExportLosslessly() {
        val csv = """
            date,month,type,category,amount,currency,wallet,note,tags
            2026-12-15,2026-12,expense,"Food & Beverage",65000,VND,"VCB Main","Highlands Coffee",""
            2026-12-16,2026-12,income,"Salary",15000000,VND,"VCB Main","December salary","work"
        """.trimIndent()

        assertTrue(UniversalCsvImporter.looksLikeCsv(csv))
        val preview = UniversalCsvImporter.parse(csv, fallbackCurrency = "USD")
        assertEquals("velo", preview.detectedFormat)
        assertEquals("VND", preview.detectedCurrency)
        assertEquals(2, preview.rows.size)
        assertTrue(preview.hasWalletColumn)
        assertEquals(65_000L, preview.rows[0].amountMinor)
        assertEquals("expense", preview.rows[0].type)
        assertEquals("Highlands Coffee", preview.rows[0].note)
        assertEquals(15_000_000L, preview.rows[1].amountMinor)
        assertEquals("income", preview.rows[1].type)
    }

    @Test
    fun parsesYnabOutflowInflowCsv() {
        val csv = """
            Account,Flag,Date,Payee,Category,Memo,Outflow,Inflow
            Chase Checking,,12/18/2026,Starbucks,Food & Beverage,Morning latte,$6.50,$0.00
            Chase Checking,,12/15/2026,Acme Corp,Salary,Biweekly paycheck,$0.00,"$2,450.00"
        """.trimIndent()

        val preview = UniversalCsvImporter.parse(csv, fallbackCurrency = "USD")
        assertEquals("ynab", preview.detectedFormat)
        assertEquals("USD", preview.detectedCurrency)
        assertEquals(2, preview.rows.size)
        assertEquals("2026-12-18", preview.rows[0].dateIso)
        assertEquals("expense", preview.rows[0].type)
        assertEquals(650L, preview.rows[0].amountMinor)
        assertEquals("Starbucks · Morning latte", preview.rows[0].note)

        assertEquals("2026-12-15", preview.rows[1].dateIso)
        assertEquals("income", preview.rows[1].type)
        assertEquals(245_000L, preview.rows[1].amountMinor)
    }

    @Test
    fun parsesEuropeanSemicolonBankStatementCsv() {
        val csv = """
            Date;Description;Amount;Currency
            19/12/2026;Uber Eats;-14,50;EUR
            20/12/2026;Refund;(5,25);EUR
            21/12/2026;Salary transfer;2.800,00;EUR
        """.trimIndent()

        val preview = UniversalCsvImporter.parse(csv, fallbackCurrency = "USD")
        assertEquals("EUR", preview.detectedCurrency)
        assertEquals(3, preview.rows.size)
        assertEquals("2026-12-19", preview.rows[0].dateIso)
        assertEquals("expense", preview.rows[0].type)
        assertEquals(1_450L, preview.rows[0].amountMinor)
        assertEquals("Food & Beverage", preview.rows[0].categoryName)

        assertEquals("expense", preview.rows[1].type)
        assertEquals(525L, preview.rows[1].amountMinor)

        assertEquals("income", preview.rows[2].type)
        assertEquals(280_000L, preview.rows[2].amountMinor)
    }

    @Test
    fun rejectsJsonInLooksLikeCsv() {
        assertFalse(UniversalCsvImporter.looksLikeCsv("""{"format":"velo_full_backup_v2"}"""))
    }
}
