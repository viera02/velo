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

    @Test
    fun parsesInternationalUsdEurGbpSgdJpyAndCustomBankAlerts() {
        // US Chase card spend + available balance
        val chase = BankNotificationParser.parse(
            "com.chase.sig.android",
            "Chase",
            "You spent $12.50 at Starbucks. Available balance: $1,240.75"
        )
        assertNotNull(chase)
        assertEquals("Chase", chase!!.appLabel)
        assertEquals("USD", chase.detectedCurrency)
        assertEquals("expense", chase.detectedType)
        assertEquals(1_250L, chase.detectedAmount)
        assertEquals(124_075L, chase.reportedBalance)
        assertEquals("Starbucks", chase.title)
        assertEquals("Food & Beverage", chase.suggestedCategory)

        // European comma-decimal EUR alert (N26 / Revolut)
        val euro = BankNotificationParser.parse(
            "com.revolut.revolut",
            "Revolut",
            "You paid €19,95 at Uber Eats. Balance: €412,50"
        )
        assertNotNull(euro)
        assertEquals("EUR", euro!!.detectedCurrency)
        assertEquals(1_995L, euro.detectedAmount)
        assertEquals(41_250L, euro.reportedBalance)
        assertEquals("Uber Eats", euro.title)

        // UK Monzo incoming salary / direct deposit
        val monzo = BankNotificationParser.parse(
            "co.uk.getmondo",
            "Monzo",
            "Direct deposit received £2,450.00 from Acme Corp. New balance: £3,100.25"
        )
        assertNotNull(monzo)
        assertEquals("GBP", monzo!!.detectedCurrency)
        assertEquals("income", monzo.detectedType)
        assertEquals(245_000L, monzo.detectedAmount)
        assertEquals(310_025L, monzo.reportedBalance)
        assertEquals("Salary", monzo.suggestedCategory)

        // Singapore DBS S$ + Japan PayPay zero-decimal ¥
        val dbs = BankNotificationParser.parse(
            "com.dbs.sg.dbsmbanking",
            "DBS",
            "You paid S$6.40 at Ya Kun Kaya Toast. Available balance: S$980.00"
        )
        assertNotNull(dbs)
        assertEquals("SGD", dbs!!.detectedCurrency)
        assertEquals(640L, dbs.detectedAmount)
        assertEquals(98_000L, dbs.reportedBalance)

        val paypay = BankNotificationParser.parse(
            "jp.ne.paypay.android.app",
            "PayPay",
            "You paid ¥1,280 at 7-Eleven. Balance: ¥15,000"
        )
        assertNotNull(paypay)
        assertEquals("JPY", paypay!!.detectedCurrency)
        assertEquals(1_280L, paypay.detectedAmount)
        assertEquals(15_000L, paypay.reportedBalance)

        // Custom user-added bank app package
        val custom = BankNotificationParser.parse(
            pkg = "de.sparkasse.mybank",
            rawTitle = "Sparkasse",
            rawText = "Card purchase -€8.40 at Bakery",
            customFinancePackages = mapOf("de.sparkasse.mybank" to "Sparkasse")
        )
        assertNotNull(custom)
        assertEquals("Sparkasse", custom!!.appLabel)
        assertEquals("EUR", custom.detectedCurrency)
        assertEquals(840L, custom.detectedAmount)

        // English promo spam is rejected
        val enPromo = BankNotificationParser.parse(
            "com.revolut.revolut",
            "Revolut",
            "Invite a friend and earn up to $50 reward today!"
        )
        assertNull(enPromo)
    }
}
