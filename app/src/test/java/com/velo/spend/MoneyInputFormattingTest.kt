package com.velo.spend

import androidx.compose.ui.text.AnnotatedString
import com.velo.spend.ui.components.ThousandsSeparatorVisualTransformation
import com.velo.spend.ui.components.formatRawIntegerWithCommas
import com.velo.spend.ui.components.sanitizeMoneyInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyInputFormattingTest {

    @Test
    fun formatRawIntegerWithCommas_formatsExpectedGroups() {
        assertEquals("", formatRawIntegerWithCommas(""))
        assertEquals("-", formatRawIntegerWithCommas("-"))
        assertEquals("0", formatRawIntegerWithCommas("0"))
        assertEquals("500", formatRawIntegerWithCommas("500"))
        assertEquals("1,000", formatRawIntegerWithCommas("1000"))
        assertEquals("50,000", formatRawIntegerWithCommas("50000"))
        assertEquals("500,000", formatRawIntegerWithCommas("500000"))
        assertEquals("5,000,000", formatRawIntegerWithCommas("5000000"))
        assertEquals("123,456,789,012", formatRawIntegerWithCommas("123456789012"))
        assertEquals("-1,234,567", formatRawIntegerWithCommas("-1234567"))
    }

    @Test
    fun sanitizeMoneyInput_stripsNonDigitsAndLeadingZeros() {
        assertEquals("5000000", sanitizeMoneyInput("5,000,000 ₫"))
        assertEquals("50", sanitizeMoneyInput("0050"))
        assertEquals("0", sanitizeMoneyInput("0000"))
        assertEquals("", sanitizeMoneyInput("abc"))
        assertEquals("123456789012", sanitizeMoneyInput("123456789012345", maxDigits = 12))
        assertEquals("1500", sanitizeMoneyInput("-1,500", allowNegative = false))
        assertEquals("-1500", sanitizeMoneyInput("-1,500", allowNegative = true))
        assertEquals("-", sanitizeMoneyInput("-", allowNegative = true))
    }

    @Test
    fun thousandsSeparatorVisualTransformation_offsetMappingInvariantsHold() {
        val samples = listOf(
            "",
            "-",
            "0",
            "12",
            "123",
            "1234",
            "12345",
            "123456",
            "1234567",
            "12345678",
            "123456789",
            "123456789012",
            "-500",
            "-1234",
            "-1234567"
        )
        for (raw in samples) {
            val transformed = ThousandsSeparatorVisualTransformation.filter(AnnotatedString(raw))
            val out = transformed.text.text
            assertEquals(formatRawIntegerWithCommas(raw), out)
            val mapping = transformed.offsetMapping

            var prevTransformed = -1
            for (o in 0..raw.length) {
                val t = mapping.originalToTransformed(o)
                assertTrue("o=$o -> t=$t out of bounds for '$raw' -> '$out'", t in 0..out.length)
                assertTrue("originalToTransformed not monotonic at o=$o for '$raw'", t >= prevTransformed)
                prevTransformed = t
                val roundtrip = mapping.transformedToOriginal(t)
                assertEquals("Roundtrip failed at o=$o (t=$t) for '$raw' -> '$out'", o, roundtrip)
            }

            var prevOriginal = -1
            for (t in 0..out.length) {
                val o = mapping.transformedToOriginal(t)
                assertTrue("t=$t -> o=$o out of bounds for '$raw' -> '$out'", o in 0..raw.length)
                assertTrue("transformedToOriginal not monotonic at t=$t for '$raw'", o >= prevOriginal)
                prevOriginal = o
            }
        }
    }
}
