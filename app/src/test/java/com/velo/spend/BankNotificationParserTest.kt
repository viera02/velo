package com.velo.spend

import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.BankParseResult
import com.velo.spend.data.util.ParseSkipReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class BankNotificationParserTest {

    @Test
    fun parsesVcbMomoCashInWithNfdUnicode() {
        val text = "Số dư TK VCB 9392537965 -99,000 VND lu\u0301c 17-12-2026 17:26:49. So\u0302\u0301 dư 896,735 VND. Ref Ecom.EW26121799476806.MOMO.0392537965.CashIn.175d4ba62cee"
        val parsed = BankNotificationParser.parse("com.VCB", "Thông báo VCB", text)
        assertNotNull(parsed)
        assertEquals("Vietcombank", parsed!!.appLabel)
        assertEquals("expense", parsed.detectedType)
        assertEquals(99_000L, parsed.detectedAmount)
        assertEquals("MoMo Cash-in", parsed.title)
    }

    @Test
    fun parsesSecondVcbMomoCashInAmount() {
        val text = "Số dư TK VCB 9392537965 -40,053 VND lu\u0301c 17-12-2026 14:47:59. So\u0302\u0301 dư 995,735 VND. Ref Ecom.EW26121798578791.MOMO.0392537965.CashIn.65e42589b26c"
        val parsed = BankNotificationParser.parse("com.VCB", "Thông báo VCB", text)
        assertNotNull(parsed)
        assertEquals(40_053L, parsed!!.detectedAmount)
        assertEquals("expense", parsed.detectedType)
        assertEquals("MoMo Cash-in", parsed.title)
    }

    @Test
    fun parsesUnsignedNfdSettledNotification() {
        val nfdText = Normalizer.normalize(
            "Quý khách đã thanh toán thành công số tiền 49,000 VND cho GS25 THE METT, số hóa đơn 12345.",
            Normalizer.Form.NFD
        )
        val parsed = BankNotificationParser.parse("com.VCB", "Thông báo VCB", nfdText)
        assertNotNull(parsed)
        assertEquals(49_000L, parsed!!.detectedAmount)
        assertEquals("GS25 THE METT", parsed.title)
        assertEquals("Food & Beverage", parsed.suggestedCategory)
    }

    @Test
    fun ignoresPromotionalSpamFromBank() {
        val promo = "Khuyến mãi giảm ngay 50,000 VND khi thanh toán qua QR hôm nay!"
        assertNull(BankNotificationParser.parse("com.VCB", "Ưu đãi", promo))
    }

    @Test
    fun ignoresNonFinanceHoldNotifications() {
        val hold = "You'll only be charged the final amount once the service is complete."
        assertNull(BankNotificationParser.parse("com.grabtaxi.passenger", "₫99000.00 is currently on hold", hold))
    }

    @Test
    fun parsesIncomingSignedTransfer() {
        val text = "Số dư TK VCB 9392537965 +15,000,000 VND lúc 25-11-2026. Số dư 20,000,000 VND. ND: Luong thang 11"
        val parsed = BankNotificationParser.parse("com.VCB", "Biến động số dư", text)
        assertNotNull(parsed)
        assertEquals("income", parsed!!.detectedType)
        assertEquals(15_000_000L, parsed.detectedAmount)
        assertEquals("Luong thang 11", parsed.title)
        assertEquals(20_000_000L, parsed.reportedBalance)
    }

    @Test
    fun extractsReportedBalanceAndTransferTargetHintFromVcbMomoAlert() {
        val text = "Số dư TK VCB 9392537965 -99,000 VND lúc 17-12-2026 17:26:49. Số dư 896,735 VND. Ref Ecom.EW26121799476806.MOMO.0392537965.CashIn.175d4ba62cee"
        val parsed = BankNotificationParser.parse("com.VCB", "Thông báo VCB", text)
        assertNotNull(parsed)
        assertEquals(896_735L, parsed!!.reportedBalance)
        assertEquals("momo", parsed.transferTargetHint)
    }

    @Test
    fun parsesGoogleWalletTapAndExtractsMerchant() {
        val parsed = BankNotificationParser.parse(
            "com.google.android.apps.walletnfcrel",
            "GS25 THE METT",
            "₫49,000 at GS25 THE METT with Visa •••• 1234"
        )
        assertNotNull(parsed)
        assertEquals("Google Wallet", parsed!!.appLabel)
        assertEquals(49_000L, parsed.detectedAmount)
        assertEquals("expense", parsed.detectedType)
        assertEquals("GS25 THE METT", parsed.title)
        assertEquals("Food & Beverage", parsed.suggestedCategory)
    }

    @Test
    fun reportsSkipReasonsForDisabledAppAndPromo() {
        val disabled = BankNotificationParser.parseWithOutcome(
            pkg = "com.VCB",
            rawTitle = "VCB",
            rawText = "Số dư TK VCB 9392537965 -50,000 VND lúc 12:00. Số dư 1,000,000 VND.",
            disabledPackages = setOf("com.VCB")
        )
        assertTrue(disabled is BankParseResult.Skipped)
        assertEquals(ParseSkipReason.DISABLED_APP, (disabled as BankParseResult.Skipped).reason)

        val promo = BankNotificationParser.parseWithOutcome(
            pkg = "com.mservice.momotransfer",
            rawTitle = "MoMo",
            rawText = "Khuyến mãi giảm ngay 50,000 VND khi thanh toán QR hôm nay!"
        )
        assertTrue(promo is BankParseResult.Skipped)
        assertEquals(ParseSkipReason.PROMO, (promo as BankParseResult.Skipped).reason)
    }
}
