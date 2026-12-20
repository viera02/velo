package com.velo.spend

import androidx.compose.ui.text.AnnotatedString
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.PaydayCycle
import com.velo.spend.ui.components.ThousandsSeparatorVisualTransformation
import com.velo.spend.ui.components.evalSimpleMathToMinor
import com.velo.spend.ui.components.formatCompactMoney
import com.velo.spend.ui.components.formatMoney
import com.velo.spend.ui.components.formatRawIntegerWithCommas
import com.velo.spend.ui.components.sanitizeMoneyInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CurrencyFormattingTest {

    @Test
    fun currencyRegistry_has19SupportedCurrenciesWithExpectedDecimals() {
        assertEquals(19, CurrencyRegistry.all.size)
        assertEquals(0, CurrencyRegistry.decimalsOf("VND"))
        assertEquals(0, CurrencyRegistry.decimalsOf("JPY"))
        assertEquals(0, CurrencyRegistry.decimalsOf("KRW"))
        assertEquals(0, CurrencyRegistry.decimalsOf("IDR"))
        assertEquals(0, CurrencyRegistry.decimalsOf("TWD"))
        assertEquals(2, CurrencyRegistry.decimalsOf("USD"))
        assertEquals(2, CurrencyRegistry.decimalsOf("EUR"))
        assertEquals(2, CurrencyRegistry.decimalsOf("GBP"))
        assertEquals(2, CurrencyRegistry.decimalsOf("SGD"))
        assertEquals(2, CurrencyRegistry.decimalsOf("MYR"))
        assertEquals(2, CurrencyRegistry.decimalsOf("PHP"))
        assertEquals(2, CurrencyRegistry.decimalsOf("INR"))
        assertEquals(2, CurrencyRegistry.decimalsOf("CHF"))
        assertEquals(2, CurrencyRegistry.decimalsOf("NZD"))
        assertEquals(2, CurrencyRegistry.decimalsOf("HKD"))

        assertEquals("VND", CurrencyRegistry.suggestedCurrencyForLocale(Locale("vi", "VN")))
        assertEquals("USD", CurrencyRegistry.suggestedCurrencyForLocale(Locale.US))
        assertEquals("GBP", CurrencyRegistry.suggestedCurrencyForLocale(Locale.UK))
        assertEquals("EUR", CurrencyRegistry.suggestedCurrencyForLocale(Locale.GERMANY))
        assertEquals("JPY", CurrencyRegistry.suggestedCurrencyForLocale(Locale.JAPAN))
        assertEquals("MYR", CurrencyRegistry.suggestedCurrencyForLocale(Locale("ms", "MY")))
        assertEquals("INR", CurrencyRegistry.suggestedCurrencyForLocale(Locale("en", "IN")))
    }

    @Test
    fun formatMoney_handlesZeroAndTwoDecimalCurrenciesAndSigns() {
        assertEquals("500,000 ₫", formatMoney(500_000L, "VND"))
        assertEquals("-454 ₫", formatMoney(-454L, "VND"))
        assertEquals("+1,000 ₫", formatMoney(1_000L, "VND", showSign = true))
        assertEquals("$12.50", formatMoney(1_250L, "USD"))
        assertEquals("-$1,234.05", formatMoney(-123_405L, "USD"))
        assertEquals("+$0.99", formatMoney(99L, "USD", showSign = true))
        assertEquals("€100.00", formatMoney(10_000L, "EUR"))
        assertEquals("¥5,000", formatMoney(5_000L, "JPY"))
        assertEquals("••••••", formatMoney(5_000L, "USD", hide = true))
    }

    @Test
    fun formatCompactMoney_preservesVndStyleAndFormatsForeignCurrencies() {
        assertEquals("16.2M", formatCompactMoney(16_239_788L, "VND"))
        assertEquals("450k", formatCompactMoney(450_000L, "VND"))
        assertEquals("454", formatCompactMoney(454L, "VND"))
        assertEquals("-1.2M", formatCompactMoney(-1_200_000L, "VND"))

        assertEquals("$12.50", formatCompactMoney(1_250L, "USD"))
        assertEquals("$12", formatCompactMoney(1_200L, "USD"))
        assertEquals("$1.5k", formatCompactMoney(150_000L, "USD"))
        assertEquals("-$2.5M", formatCompactMoney(-250_000_000L, "USD"))
        assertEquals("¥50k", formatCompactMoney(50_000L, "JPY"))
    }

    @Test
    fun parseAndFormatMinorInput_roundTripsCleanly() {
        assertEquals(1250L, CurrencyRegistry.parseInputToMinor("12.50", "USD"))
        assertEquals(1250L, CurrencyRegistry.parseInputToMinor("12.5", "USD"))
        assertEquals(1200L, CurrencyRegistry.parseInputToMinor("12", "USD"))
        assertEquals(50L, CurrencyRegistry.parseInputToMinor(".5", "USD"))
        assertEquals(-1250L, CurrencyRegistry.parseInputToMinor("-12.50", "USD"))
        assertNull(CurrencyRegistry.parseInputToMinor("", "USD"))
        assertNull(CurrencyRegistry.parseInputToMinor(".", "USD"))

        assertEquals("12.50", CurrencyRegistry.formatMinorForInput(1250L, "USD"))
        assertEquals("12", CurrencyRegistry.formatMinorForInput(1200L, "USD"))
        assertEquals("500000", CurrencyRegistry.formatMinorForInput(500_000L, "VND"))
    }

    @Test
    fun convertMinor_isExactForSameCurrencyAndAccurateAcrossCurrencies() {
        // Same currency: zero rounding error
        assertEquals(16_239_788L, CurrencyRegistry.convertMinor(16_239_788L, "VND", 1.0, "VND"))
        assertEquals(12345L, CurrencyRegistry.convertMinor(12345L, "USD", 25_400.0, "USD"))

        // $100.50 USD @ 25,400 VND/USD -> 2,552,700 VND
        assertEquals(2_552_700L, CurrencyRegistry.convertMinor(10_050L, "USD", 25_400.0, "VND"))

        // Custom wallet FX rate: $10.00 @ 26,000 VND/USD -> 260,000 VND
        assertEquals(260_000L, CurrencyRegistry.convertMinor(1_000L, "USD", 26_000.0, "VND"))

        // Cross-currency via base rate: €50.00 @ 1.08 USD/EUR -> $54.00 (5400 cents)
        val eurRateToVnd = CurrencyRegistry.rateToVndFromBase("EUR", 1.08, "USD")
        assertEquals(5_400L, CurrencyRegistry.convertMinor(5_000L, "EUR", eurRateToVnd, "USD"))
    }

    @Test
    fun evalSimpleMathToMinor_handlesDecimalsAndZeroDecimals() {
        assertEquals(75_000L, evalSimpleMathToMinor("50000+25000", decimals = 0))
        assertEquals(1_575L, evalSimpleMathToMinor("12.50+3.25", decimals = 2))
        assertEquals(2_500L, evalSimpleMathToMinor("12.5×2", decimals = 2))
    }

    @Test
    fun decimalSanitizeAndOffsetMapping_invariantsHold() {
        assertEquals("1234.56", sanitizeMoneyInput("1,234.567", allowDecimal = true))
        assertEquals("0.5", sanitizeMoneyInput(".5", allowDecimal = true))
        assertEquals("-1234.5", sanitizeMoneyInput("-1,234.5", allowNegative = true, allowDecimal = true))
        assertEquals("1,234.56", formatRawIntegerWithCommas("1234.56"))
        assertEquals("-1,234,567.8", formatRawIntegerWithCommas("-1234567.8"))

        val samples = listOf("0.5", "1234.", "1234.5", "1234.56", "1234567.89", "-1234.56", "-1234567.05")
        for (raw in samples) {
            val transformed = ThousandsSeparatorVisualTransformation.filter(AnnotatedString(raw))
            val out = transformed.text.text
            assertEquals(formatRawIntegerWithCommas(raw), out)
            val mapping = transformed.offsetMapping

            var prevT = -1
            for (o in 0..raw.length) {
                val t = mapping.originalToTransformed(o)
                assertTrue("o=$o -> t=$t out of bounds for '$raw'", t in 0..out.length)
                assertTrue("Not monotonic at o=$o for '$raw'", t >= prevT)
                prevT = t
                assertEquals("Roundtrip failed at o=$o for '$raw'", o, mapping.transformedToOriginal(t))
            }
            var prevO = -1
            for (t in 0..out.length) {
                val o = mapping.transformedToOriginal(t)
                assertTrue("t=$t -> o=$o out of bounds for '$raw'", o in 0..raw.length)
                assertTrue("Not monotonic at t=$t for '$raw'", o >= prevO)
                prevO = o
            }
        }
    }

    @Test
    fun paydayCycle_formatsLocalizedTitles() {
        val enTitle = PaydayCycle.formatCycleTitle("2026-12", enabled = true, paydayDay = 25, shiftBusinessDay = true, locale = Locale.US)
        assertEquals("Nov 25 – Dec 24", enTitle)
        val viTitle = PaydayCycle.formatCycleTitle("2026-12", enabled = true, paydayDay = 25, shiftBusinessDay = true, locale = Locale.forLanguageTag("vi"))
        assertTrue("Expected Vietnamese cycle title, got '$viTitle'", viTitle.contains("25") && viTitle.contains("24"))
    }
}
