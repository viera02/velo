package com.velo.spend.data.util

import java.text.Normalizer
import java.util.Locale

data class ParsedBankNotification(
    val appPackage: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val detectedType: String,
    val detectedAmount: Long,
    val suggestedCategory: String,
    val reportedBalance: Long? = null,
    val transferTargetHint: String? = null,
    val detectedCurrency: String = "VND"
)

enum class ParseSkipReason {
    EMPTY,
    DISABLED_APP,
    UNKNOWN_APP,
    PROMO,
    UNSETTLED,
    NO_AMOUNT,
    TOO_SMALL
}

sealed interface BankParseResult {
    data class Captured(val parsed: ParsedBankNotification) : BankParseResult
    data class Skipped(val reason: ParseSkipReason, val appLabel: String) : BankParseResult
}

/**
 * Pure-Kotlin parser for Vietnamese and international bank / e-wallet notifications.
 * Normalizes decomposed Unicode (NFD) to NFC so diacritics match reliably across all banks.
 */
object BankNotificationParser {

    val knownFinancePackages: Map<String, String> = linkedMapOf(
        // Vietnam banks & e-wallets
        "com.VCB" to "Vietcombank",
        "vn.com.techcombank.bb.app" to "Techcombank",
        "com.mbmobile" to "MB Bank",
        "com.vnpay.bidv" to "BIDV",
        "mobile.acb.com.vn" to "ACB",
        "com.tpb.mb.gprsandroid" to "TPBank",
        "com.vnpay.vpbankonline" to "VPBank",
        "com.vietinbank.ipay" to "VietinBank",
        "com.mservice.momotransfer" to "MoMo",
        "vn.com.vng.zalopay" to "ZaloPay",
        "com.beeasy.toppay" to "ShopeePay",
        "vn.timo.timo" to "Timo",
        "xyz.be.cake" to "Cake",
        "com.sacombank.ewallet" to "Sacombank",
        // Global digital wallets & neobanks
        "com.google.android.apps.walletnfcrel" to "Google Wallet",
        "com.samsung.android.spay" to "Samsung Wallet",
        "com.revolut.revolut" to "Revolut",
        "com.transferwise.android" to "Wise",
        "co.uk.getmondo" to "Monzo",
        "com.starlingbank.android" to "Starling Bank",
        "de.number26.android" to "N26",
        "com.paypal.android.p2pmobile" to "PayPal",
        "com.venmo" to "Venmo",
        "com.squareup.cash" to "Cash App",
        // US & global major banks
        "com.chase.sig.android" to "Chase",
        "com.infonow.bofa" to "Bank of America",
        "com.wf.wellsfargomobile" to "Wells Fargo",
        "com.citi.citimobile" to "Citi",
        "com.konylabs.capitalone" to "Capital One",
        "com.americanexpress.android.acctsvcs.us" to "Amex",
        // APAC banks & wallets
        "com.dbs.sg.dbsmbanking" to "DBS",
        "com.ocbc.mobile" to "OCBC",
        "com.uob.mighty.app" to "UOB",
        "com.grabtaxi.passenger" to "GrabPay",
        "my.com.tngdigital.ewallet" to "Touch 'n Go",
        "com.globe.gcash.android" to "GCash",
        "jp.ne.paypay.android.app" to "PayPay",
        "com.kakaopay.app" to "KakaoPay",
        "com.gojek.gopay" to "GoPay"
    )

    private val cardOverlayPackages = setOf(
        "com.google.android.apps.walletnfcrel",
        "com.samsung.android.spay",
        "com.mservice.momotransfer",
        "vn.com.vng.zalopay",
        "com.beeasy.toppay"
    )

    fun isCardOverlayPackage(pkg: String): Boolean = pkg in cardOverlayPackages

    // Unmistakable marketing / game spam blacklist (VN + EN)
    private val hardPromoBlacklist = listOf(
        "chơi game", "điểm danh", "chốt đơn", "nhận tới", "nhận đến", "lên tới", "lên đến",
        "khuyến mãi", "khuyến mại", "giảm ngay", "voucher", "trúng thưởng", "mua sắm ngay",
        "mở ngay", "đăng ký ngay", "vay ngay", "tặng ngay", "hoàn tiền đến", "hoàn tiền tới",
        "x2 tiền hoàn", "siêu sale", "flash sale", "mời bạn", "quay thưởng", "vòng quay",
        "rinh quà", "săn deal", "deal hot", "👉", "🎁", "🔥", "💰", "✨",
        "earn up to", "win up to", "cashback up to", "get up to", "limited time offer",
        "apply now", "invite a friend", "refer a friend", "claim your reward",
        "exclusive offer", "pre-approved", "0% apr", "promo code", "save up to"
    )

    // Softer promo keywords (only reject when notification has NO signed delta amount)
    private val softPromoBlacklist = listOf(
        "ưu đãi", "quà tặng", "nhận quà", "airpods", "iphone", "cơ hội",
        "miễn phí", "giáng sinh", "sinh nhật", "tích điểm", "🎉",
        "special offer", "bonus points", "sweepstakes", "giveaway"
    )

    // Verified real transaction markers required to accept an unsigned financial alert
    private val settledTxMarkers = listOf(
        "số dư tk", "so du tk", "biến động số dư", "bien dong so du",
        "đã thanh toán thành công", "thanh toán thành công", "thanh toan thanh cong",
        "đã thanh toán", "da thanh toan",
        "giao dịch thành công", "giao dich thanh cong",
        "chuyển tiền thành công", "chuyen tien thanh cong",
        "nhận tiền thành công", "nhan tien thanh cong",
        "bạn đã nhận được", "tài khoản vừa nhận", "tk vừa nhận",
        "số dư mới", "số dư:", "số dư hiện tại", "sd:", "ps:", "gd:",
        // International / English settled phrases
        "paid ", "spent ", "you spent", "you paid", "purchase at", "payment at",
        "card purchase", "purchase of", "payment of", "charged ", "was charged",
        "debited", "credited", "direct deposit", "you received", "received ",
        "sent you", "paid you", "sent ", "transaction of", "transaction at",
        "available balance", "new balance", "remaining balance", "balance:",
        "withdrawal of", "atm withdrawal", "contactless", "tap to pay", "apple pay", "google pay",
        "payment received", "money received", "transfer to ", "transfer from ", "paynow", "fast transfer"
    )

    private val incomeMarkers = listOf(
        "bạn đã nhận", "ban da nhan", "đã nhận được", "da nhan duoc",
        "nhận tiền thành công", "nhan tien thanh cong",
        "tài khoản vừa nhận", "tk vừa nhận", "hoàn tiền thành công",
        "cộng tiền", "credit", "credited", "incoming", "refund",
        "you received", "received ", "direct deposit", "deposited",
        "sent you", "paid you", "payment received", "money received",
        "payroll", "salary", "cashback credited"
    )

    // --- Vietnamese VND regexes (preserved verbatim for 100% backward compatibility) ---
    private val signedVndAmountRegex = Regex(
        """([+-])\s*(?:₫\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val prefixVndAmountRegex = Regex(
        """([+-])?\s*(?:₫|VND|VNĐ)\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?(?![0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val explicitVndTxAmountRegex = Regex(
        """(?:số tiền|so tien|thanh toán(?:\s+thành công)?|thanh toan(?:\s+thanh cong)?|nhận được|nhan duoc|chuyển(?:\s+tiền)?|chuyen(?:\s+tien)?|gd|ps)\s*[:.]?\s*(?:₫\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val balanceSegmentRegex = Regex(
        """(?:số dư(?:\s+(?:tk|hiện tại|mới|khả dụng|cuối))?|so du(?:\s+(?:tk|hien tai|moi|kha dung|cuoi))?|sd|(?:available|new|remaining|current|updated)\s+balance|balance)\s*[:.]?\s*[+-]?\s*(?:(?:US\$|S\$|A\$|C\$|NZ\$|HK\$|NT\$|RM|Rp|CHF|USD|EUR|GBP|SGD|AUD|CAD|JPY|KRW|THB|CNY|IDR|MYR|PHP|INR|NZD|HKD|TWD|VND|VNĐ|[$€£¥₩฿₱₹₫])\s*)?\d[\d.,]*(?:\s*(?:VND|VNĐ|₫|đ|USD|EUR|GBP|SGD|AUD|CAD|JPY|KRW|THB|CNY|IDR|MYR|PHP|INR|CHF|NZD|HKD|TWD|€|£|¥|₩|฿|₱|₹))?""",
        RegexOption.IGNORE_CASE
    )
    // Extracts actual remaining post-tx VND balance (excluding "Số dư TK <acct> -amount")
    private val reportedVndBalanceRegex = Regex(
        """(?<![A-Za-zÀ-ỹ])(?:số dư(?:\s+(?:mới|hiện tại|khả dụng|cuối))?|so du(?:\s+(?:moi|hien tai|kha dung|cuoi))?|sd)\s*[:.]?\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val unsignedVndAmountRegex = Regex(
        """(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )

    // --- International currency regexes ---
    private const val INTL_PREFIX_TOKENS =
        """US\$|S\$|A\$|C\$|NZ\$|HK\$|NT\$|RM|Rp|CHF|USD|EUR|GBP|SGD|AUD|CAD|JPY|KRW|THB|CNY|IDR|MYR|PHP|INR|NZD|HKD|TWD|\$|€|£|¥|₩|฿|₱|₹"""
    private const val INTL_SUFFIX_TOKENS =
        """USD|EUR|GBP|SGD|AUD|CAD|JPY|KRW|THB|CNY|IDR|MYR|PHP|INR|CHF|NZD|HKD|TWD|€|£|¥|₩|฿|₱|₹"""
    private const val NUMBER_CORE = """\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?"""

    private val intlPrefixAmountRegex = Regex(
        """(?<![A-Za-z0-9])([+-])?\s*($INTL_PREFIX_TOKENS)\s*($NUMBER_CORE)(?![0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val intlSuffixAmountRegex = Regex(
        """(?<![A-Za-z0-9])([+-])?\s*($NUMBER_CORE)\s*($INTL_SUFFIX_TOKENS)(?![A-Za-zÀ-ỹ0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val reportedIntlBalancePrefixRegex = Regex(
        """(?<![A-Za-z])(?:available\s+balance|new\s+balance|remaining\s+balance|current\s+balance|balance|bal)\s*[:.]?\s*($INTL_PREFIX_TOKENS)\s*($NUMBER_CORE)(?![0-9])""",
        RegexOption.IGNORE_CASE
    )
    private val reportedIntlBalanceSuffixRegex = Regex(
        """(?<![A-Za-z])(?:available\s+balance|new\s+balance|remaining\s+balance|current\s+balance|balance|bal)\s*[:.]?\s*($NUMBER_CORE)\s*($INTL_SUFFIX_TOKENS)(?![A-Za-z0-9])""",
        RegexOption.IGNORE_CASE
    )

    private val memoStripRegex = Regex(
        """(?<![A-Za-zÀ-ỹ])(?:ND|Nội dung|Noi dung|Memo|Reference|Ref)\s*[:.].*$""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val knownEcomBrands = mapOf(
        "MOMO" to "MoMo",
        "ZALOPAY" to "ZaloPay",
        "SHOPEEPAY" to "ShopeePay",
        "AIRPAY" to "ShopeePay",
        "VNPAY" to "VNPay",
        "GRAB" to "Grab",
        "SHOPEE" to "Shopee",
        "LAZADA" to "Lazada",
        "TIKI" to "Tiki",
        "TIKTOK" to "TikTok",
        "APPSTORE" to "App Store",
        "GOOGLE" to "Google"
    )

    private val transferWalletKeywords = listOf(
        "momo" to listOf("momo cash-in", "momo.cashin", "nap tien momo", "nạp tiền momo", "vi momo", "ví momo", "nap momo"),
        "zalopay" to listOf("zalopay cash-in", "nap tien zalopay", "nạp tiền zalopay", "vi zalopay", "ví zalopay"),
        "shopeepay" to listOf("shopeepay cash-in", "nap shopeepay", "nạp shopeepay", "vi shopeepay", "ví shopeepay"),
        "mb" to listOf("chuyen tien den mb", "chuyển tiền đến mb", "toi mb bank", "tới mb bank", "sang mb"),
        "vcb" to listOf("chuyen tien den vcb", "chuyển tiền đến vcb", "sang vcb", "vietcombank"),
        "tcb" to listOf("chuyen tien den techcombank", "chuyển tiền đến techcombank", "sang techcombank", "sang tcb"),
        "tpb" to listOf("chuyen tien den tpbank", "chuyển tiền đến tpbank", "sang tpbank"),
        "revolut" to listOf("top up revolut", "transfer to revolut", "revolut top-up"),
        "wise" to listOf("transfer to wise", "wise transfer", "top up wise"),
        "paypal" to listOf("paypal transfer", "transfer to paypal"),
        "grabpay" to listOf("grabpay top-up", "top up grabpay", "grab wallet")
    )

    fun normalize(input: String): String {
        return if (Normalizer.isNormalized(input, Normalizer.Form.NFC)) {
            input
        } else {
            Normalizer.normalize(input, Normalizer.Form.NFC)
        }
    }

    fun mapTokenToCurrencyCode(rawToken: String): String? {
        return when (rawToken.trim().uppercase(Locale.US)) {
            "VND", "VNĐ", "₫", "Đ" -> "VND"
            "$", "US$", "USD" -> "USD"
            "€", "EUR" -> "EUR"
            "£", "GBP" -> "GBP"
            "S$", "SGD" -> "SGD"
            "A$", "AUD" -> "AUD"
            "C$", "CAD" -> "CAD"
            "NZ$", "NZD" -> "NZD"
            "HK$", "HKD" -> "HKD"
            "NT$", "TWD" -> "TWD"
            "¥", "JPY" -> "JPY"
            "CNY" -> "CNY"
            "₩", "KRW" -> "KRW"
            "฿", "THB" -> "THB"
            "RP", "IDR" -> "IDR"
            "RM", "MYR" -> "MYR"
            "₱", "PHP" -> "PHP"
            "₹", "INR" -> "INR"
            "CHF" -> "CHF"
            else -> null
        }
    }

    /**
     * Converts a raw numeric string from a notification (e.g. "12.50", "1,234.56", "12,50", "1.234,56", "1,200")
     * into exact integer minor units for [currencyCode].
     */
    fun parseNumberToMinor(rawNumber: String, currencyCode: String): Long? {
        val clean = rawNumber.trim().replace(" ", "")
        if (clean.isEmpty()) return null
        val decimals = CurrencyRegistry.decimalsOf(currencyCode)
        val lastDot = clean.lastIndexOf('.')
        val lastComma = clean.lastIndexOf(',')

        if (decimals == 0) {
            // Strip fractional tail if clearly 1-2 decimal digits after separator (e.g. "65,000.00")
            val sepIdx = maxOf(lastDot, lastComma)
            val wholePart = if (sepIdx > 0 && clean.length - sepIdx - 1 in 1..2) {
                val sepChar = clean[sepIdx]
                val countSep = clean.count { it == sepChar }
                if (countSep == 1) clean.substring(0, sepIdx) else clean
            } else {
                clean
            }
            return wholePart.replace(".", "").replace(",", "").toLongOrNull()
        }

        // Two-decimal currency: decide whether the last separator is a decimal point or thousands separator
        val normalized = when {
            lastDot > lastComma && lastDot >= 0 -> {
                val fracLen = clean.length - lastDot - 1
                if (fracLen in 1..2) {
                    clean.substring(0, lastDot).replace(",", "").replace(".", "") + "." + clean.substring(lastDot + 1)
                } else {
                    clean.replace(",", "").replace(".", "")
                }
            }
            lastComma > lastDot && lastComma >= 0 -> {
                val fracLen = clean.length - lastComma - 1
                if (fracLen in 1..2 && clean.count { it == ',' } == 1) {
                    clean.substring(0, lastComma).replace(".", "") + "." + clean.substring(lastComma + 1)
                } else {
                    clean.replace(",", "").replace(".", "")
                }
            }
            else -> clean
        }

        val parts = normalized.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val frac = if (parts.size > 1) {
            parts[1].take(2).padEnd(2, '0').toLongOrNull() ?: return null
        } else 0L
        return whole * 100L + frac
    }

    /** Detects the currency mentioned in a stored alert text, falling back to [fallbackCurrency]. */
    fun detectCurrencyInText(rawText: String, fallbackCurrency: String = "VND"): String {
        val text = normalize(rawText)
        if (signedVndAmountRegex.containsMatchIn(text) ||
            prefixVndAmountRegex.containsMatchIn(text) ||
            unsignedVndAmountRegex.containsMatchIn(text)
        ) {
            return "VND"
        }
        intlPrefixAmountRegex.find(text)?.let { m ->
            mapTokenToCurrencyCode(m.groupValues[2])?.let { return it }
        }
        intlSuffixAmountRegex.find(text)?.let { m ->
            mapTokenToCurrencyCode(m.groupValues[3])?.let { return it }
        }
        return fallbackCurrency
    }

    fun parse(
        pkg: String,
        rawTitle: String,
        rawText: String,
        customFinancePackages: Map<String, String> = emptyMap()
    ): ParsedBankNotification? {
        return (parseWithOutcome(pkg, rawTitle, rawText, customFinancePackages = customFinancePackages) as? BankParseResult.Captured)?.parsed
    }

    fun parseWithOutcome(
        pkg: String,
        rawTitle: String,
        rawText: String,
        disabledPackages: Set<String> = emptySet(),
        customFinancePackages: Map<String, String> = emptyMap()
    ): BankParseResult {
        val title = normalize(rawTitle.trim())
        val text = normalize(rawText.trim())
        val knownLabel = customFinancePackages[pkg] ?: knownFinancePackages[pkg]

        if (text.isBlank() && title.isBlank()) {
            return BankParseResult.Skipped(ParseSkipReason.EMPTY, knownLabel ?: pkg.substringAfterLast('.'))
        }

        if (pkg in disabledPackages) {
            return BankParseResult.Skipped(ParseSkipReason.DISABLED_APP, knownLabel ?: pkg.substringAfterLast('.'))
        }

        val combined = "$title $text".trim()
        val lower = combined.lowercase()
        val headerWithoutMemo = memoStripRegex.replace(combined, "").lowercase()

        // 1. Identify financial app (known built-in, user-added custom app, or heuristic financial wording)
        val appLabel = knownLabel ?: run {
            val looksFinancial = settledTxMarkers.any { lower.contains(it) }
            if (!looksFinancial) {
                return BankParseResult.Skipped(ParseSkipReason.UNKNOWN_APP, pkg.substringAfterLast('.'))
            }
            pkg.substringAfterLast('.')
        }

        // 2. Reject unmistakable marketing / game spam or pending hold / declined alerts (outside user memo)
        if (hardPromoBlacklist.any { headerWithoutMemo.contains(it) }) {
            return BankParseResult.Skipped(ParseSkipReason.PROMO, appLabel)
        }
        val isHoldOrFailed = listOf(
            "on hold", "only be charged", "pending authorization", "pre-authorization",
            "declined", "payment failed", "transaction failed", "insufficient funds"
        ).any { headerWithoutMemo.contains(it) }
        if (isHoldOrFailed) {
            return BankParseResult.Skipped(ParseSkipReason.UNSETTLED, appLabel)
        }

        // 3. Try VND extraction first (100% preserves Vietnamese bank alert parsing), then international currencies
        val vndSigned = signedVndAmountRegex.find(combined)
        val vndPrefix = if (vndSigned == null) prefixVndAmountRegex.find(combined) else null
        val isTapWallet = pkg == "com.google.android.apps.walletnfcrel" || pkg == "com.samsung.android.spay"
        val isBlockedWalletStatus = headerWithoutMemo.contains("on hold") ||
            headerWithoutMemo.contains("declined") ||
            headerWithoutMemo.contains("failed") ||
            headerWithoutMemo.contains("reversed")

        val withoutBalances = balanceSegmentRegex.replace(combined, " ")

        // International signed/prefix/suffix matches outside balance segments
        val intlPrefixMatch = intlPrefixAmountRegex.find(withoutBalances)
        val intlSuffixMatch = if (intlPrefixMatch == null) intlSuffixAmountRegex.find(withoutBalances) else null
        val hasIntlSigned = (intlPrefixMatch?.groupValues?.getOrNull(1)?.isNotEmpty() == true) ||
            (intlSuffixMatch?.groupValues?.getOrNull(1)?.isNotEmpty() == true)

        val isWalletTap = isTapWallet && !isBlockedWalletStatus &&
            (vndPrefix != null || unsignedVndAmountRegex.containsMatchIn(combined) || intlPrefixMatch != null || intlSuffixMatch != null)

        val hasSettledPhrase = settledTxMarkers.any { lower.contains(it) } || isWalletTap
        val hasAnySigned = vndSigned != null || hasIntlSigned

        if (!hasAnySigned && !hasSettledPhrase) {
            return BankParseResult.Skipped(ParseSkipReason.UNSETTLED, appLabel)
        }

        // Soft promo words only block notifications without a signed balance delta
        if (!hasAnySigned && softPromoBlacklist.any { headerWithoutMemo.contains(it) }) {
            return BankParseResult.Skipped(ParseSkipReason.PROMO, appLabel)
        }

        // Resolve (sign, amountMinor, currencyCode)
        var signGroup = ""
        var detectedCurrency = "VND"
        var amountMinor: Long? = null

        if (vndSigned != null) {
            signGroup = vndSigned.groupValues[1]
            amountMinor = vndSigned.groupValues[2].replace(".", "").replace(",", "").toLongOrNull()
            detectedCurrency = "VND"
        } else {
            val explicitVnd = explicitVndTxAmountRegex.find(combined)
            if (explicitVnd != null) {
                amountMinor = explicitVnd.groupValues[1].replace(".", "").replace(",", "").toLongOrNull()
                detectedCurrency = "VND"
            } else {
                val pVnd = prefixVndAmountRegex.find(withoutBalances)
                if (pVnd != null) {
                    signGroup = pVnd.groupValues[1]
                    amountMinor = pVnd.groupValues[2].replace(".", "").replace(",", "").toLongOrNull()
                    detectedCurrency = "VND"
                } else {
                    val uVnd = unsignedVndAmountRegex.find(withoutBalances)
                    if (uVnd != null) {
                        amountMinor = uVnd.groupValues[1].replace(".", "").replace(",", "").toLongOrNull()
                        detectedCurrency = "VND"
                    } else if (intlPrefixMatch != null) {
                        signGroup = intlPrefixMatch.groupValues[1]
                        val cur = mapTokenToCurrencyCode(intlPrefixMatch.groupValues[2]) ?: "USD"
                        detectedCurrency = cur
                        amountMinor = parseNumberToMinor(intlPrefixMatch.groupValues[3], cur)
                    } else if (intlSuffixMatch != null) {
                        signGroup = intlSuffixMatch.groupValues[1]
                        val cur = mapTokenToCurrencyCode(intlSuffixMatch.groupValues[3]) ?: "USD"
                        detectedCurrency = cur
                        amountMinor = parseNumberToMinor(intlSuffixMatch.groupValues[2], cur)
                    }
                }
            }
        }

        val amount = amountMinor ?: return BankParseResult.Skipped(ParseSkipReason.NO_AMOUNT, appLabel)
        val minThreshold = when (detectedCurrency) {
            "VND", "IDR" -> 1_000L
            "KRW" -> 100L
            "JPY", "TWD" -> 10L
            else -> 1L // 0.01 in cent-based currencies
        }
        if (amount < minThreshold) {
            return BankParseResult.Skipped(ParseSkipReason.TOO_SMALL, appLabel)
        }

        val detectedType = when {
            signGroup == "+" -> "income"
            signGroup == "-" -> "expense"
            incomeMarkers.any { headerWithoutMemo.contains(it) } -> "income"
            else -> "expense"
        }

        val cleanMerchant = extractCleanNote(text).ifBlank { extractCleanNote(title) }
        val finalTitle = cleanMerchant.ifBlank { title }
        val suggestedCategory = guessCategory("$lower ${cleanMerchant.lowercase()}", detectedType)
        val reportedBalance = extractReportedBalance(text, detectedCurrency)
        val transferHint = detectTransferTargetHint(text, finalTitle, appLabel)

        return BankParseResult.Captured(
            ParsedBankNotification(
                appPackage = pkg,
                appLabel = appLabel,
                title = finalTitle,
                text = text,
                detectedType = detectedType,
                detectedAmount = amount,
                suggestedCategory = suggestedCategory,
                reportedBalance = reportedBalance,
                transferTargetHint = transferHint,
                detectedCurrency = detectedCurrency
            )
        )
    }

    /** Extracts the post-transaction remaining account balance in minor units, if present. */
    fun extractReportedBalance(rawText: String, fallbackCurrency: String = "VND"): Long? {
        val text = normalize(rawText)
        val vndMatches = reportedVndBalanceRegex.findAll(text).toList()
        if (vndMatches.isNotEmpty()) {
            val digits = vndMatches.last().groupValues.getOrNull(1).orEmpty()
            return digits.replace(".", "").replace(",", "").toLongOrNull()
        }
        val intlPrefix = reportedIntlBalancePrefixRegex.findAll(text).toList()
        if (intlPrefix.isNotEmpty()) {
            val last = intlPrefix.last()
            val cur = mapTokenToCurrencyCode(last.groupValues[1]) ?: fallbackCurrency
            return parseNumberToMinor(last.groupValues[2], cur)
        }
        val intlSuffix = reportedIntlBalanceSuffixRegex.findAll(text).toList()
        if (intlSuffix.isNotEmpty()) {
            val last = intlSuffix.last()
            val cur = mapTokenToCurrencyCode(last.groupValues[2]) ?: fallbackCurrency
            return parseNumberToMinor(last.groupValues[1], cur)
        }
        return null
    }

    /** Detects when an alert looks like an e-wallet top-up or inter-bank transfer and returns a target wallet keyword. */
    fun detectTransferTargetHint(rawText: String, cleanTitle: String = "", sourceAppLabel: String = ""): String? {
        val combined = normalize("$cleanTitle $rawText").lowercase()
        val srcLow = sourceAppLabel.lowercase()
        for ((targetKey, phrases) in transferWalletKeywords) {
            if (targetKey == "vcb" && (srcLow.contains("vietcombank") || srcLow.contains("vcb"))) continue
            if (targetKey == "mb" && srcLow.contains("mb")) continue
            if (targetKey == "momo" && srcLow.contains("momo")) continue
            if (targetKey == "zalopay" && srcLow.contains("zalo")) continue
            if (targetKey == "shopeepay" && srcLow.contains("shopee")) continue
            if (targetKey == "revolut" && srcLow.contains("revolut")) continue
            if (targetKey == "wise" && srcLow.contains("wise")) continue
            if (targetKey == "paypal" && srcLow.contains("paypal")) continue
            if (targetKey == "grabpay" && srcLow.contains("grab")) continue
            if (phrases.any { combined.contains(it) }) return targetKey
        }
        if (combined.contains("cashin") || combined.contains("cash-in") || combined.contains("nạp ví") || combined.contains("nap vi")) {
            return when {
                combined.contains("momo") -> "momo"
                combined.contains("zalo") -> "zalopay"
                combined.contains("shopee") -> "shopeepay"
                else -> "wallet"
            }
        }
        return null
    }

    /** Extract clean merchant or payment description from Vietnamese and international bank notifications. */
    fun extractCleanNote(rawText: String): String {
        val text = normalize(rawText)

        // Pattern 1: VCB / MoMo QR Pay receipt: "thanh toán thành công số tiền 49,000 VND cho GS25 THE METT, số hóa đơn..."
        Regex("""(?<![A-Za-zÀ-ỹ])(?:cho|tại|tai)\s+([A-Za-z0-9À-ỹ\s._\-&]+?)(?:,\s*số hóa đơn|,|\.|Ref|lúc|luc|$)""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim() }
            .firstOrNull { candidate ->
                val low = candidate.lowercase()
                candidate.length in 2..40 &&
                    !candidate.all(Char::isDigit) &&
                    !candidate.startsWith("VN0") &&
                    !low.startsWith("khoan") &&
                    !low.startsWith("khoản") &&
                    !low.startsWith("tk ")
            }
            ?.let { return it }

        // Pattern 2: Google Wallet / Revolut / Chase / Monzo: "Spent $6.50 at Starbucks" / "Paid £4.80 at Pret A Manger"
        Regex("""(?:\bat\s+)([A-Za-z0-9À-ỹ\s._\-&']{2,40})(?:\s+(?:with|on|using|via)\b|\.|\n|,|$)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length in 2..40 && !it.all(Char::isDigit) }
            ?.let { return it }

        // Pattern 3: "ND: Highlands Coffee" / "Memo: ..."
        Regex("""(?<![A-Za-zÀ-ỹ])(?:ND|Nội dung|Noi dung|Memo)\s*[:.]\s*([^.,|\n]+)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length in 2..45 }
            ?.let { return it }

        // Pattern 4: VCB Ecom ref: "Ref Ecom.EW26121799476806.MOMO.0392537965.CashIn.175d4ba62cee"
        Regex("""Ref\s+Ecom\.[^.\s]+\.([A-Za-z0-9_-]+)(?:\.[^.\s]+\.([A-Za-z]+))?""", RegexOption.IGNORE_CASE)
            .find(text)?.let { match ->
                val rawBrand = match.groupValues.getOrNull(1).orEmpty().trim()
                val rawAction = match.groupValues.getOrNull(2).orEmpty().trim()
                if (rawBrand.isNotBlank()) {
                    val brand = knownEcomBrands[rawBrand.uppercase()] ?: rawBrand
                    val action = when (rawAction.lowercase()) {
                        "cashin" -> "Cash-in"
                        "cashout" -> "Cash-out"
                        "payment", "pay" -> "Payment"
                        else -> rawAction.takeIf { it.length in 2..20 && it.all(Char::isLetter) }
                    }
                    return if (!action.isNullOrBlank()) "$brand $action" else brand
                }
            }

        // Pattern 5: VCB transfer ref memo: "Ref MBVCB.123456.7890.An trua.CT tu ..."
        Regex("""Ref\s+(?:MBVCB|VCB)\.\d+\.\d+\.([^.\n]+)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length in 2..45 && !it.all(Char::isDigit) }
            ?.let { return it }

        // Pattern 6: English P2P / transfer: "You paid Alice Smith" / "You received $45.00 from Bob" / "Transfer to Wise"
        Regex("""(?:received\s+[^.\n]{1,20}?\s+from|transfer\s+(?:to|from)|sent\s+[^.\n]{1,20}?\s+to)\s+([A-Za-z0-9À-ỹ\s._\-&']{2,36})(?:\.|\n|,|$)""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.length in 2..36 && !it.all(Char::isDigit) }
            ?.let { return it }

        return ""
    }

    fun guessCategory(text: String, type: String): String {
        val lower = normalize(text).lowercase()
        if (type == "income") {
            return if (lower.contains("lương") || lower.contains("salary") || lower.contains("payroll") || lower.contains("direct deposit")) {
                "Salary"
            } else {
                "Incoming transfer"
            }
        }
        return when {
            listOf(
                "coffee", "highlands", "phúc long", "phuc long", "starbucks", "katinat", "blue bottle", "pret",
                "grabfood", "shopeefood", "ubereats", "uber eats", "doordash", "deliveroo", "foodpanda",
                "kfc", "mcdonald", "subway", "chipotle", "lotteria", "jollibee", "cơm", "phở", "bún",
                "trà sữa", "gs25", "circle k", "7-eleven", "familymart", "ministop", "lawson", "bánh mì",
                "lunch", "dinner", "breakfast", "cafe", "bakery", "restaurant", "pizza", "sushi", "ramen",
                "trader joe", "whole foods", "tesco", "sainsbury", "ya kun", "fairprice"
            ).any { lower.contains(it) } -> "Food & Beverage"
            listOf(
                "grab", "uber", "lyft", "be ", "xanh sm", "petrol", "xăng", "gasoline", "shell", "chevron",
                "bp ", "parking", "metro", "subway fare", "transit", "tfl", "suica", "pasmo", "ez-link", "train"
            ).any { lower.contains(it) } -> "Transportation"
            listOf(
                "shopee", "lazada", "tiki", "amazon", "walmart", "target", "costco", "ikea", "apple store",
                "uniqlo", "zara", "h&m", "winmart", "coopmart", "aeon", "guardian", "hasaki", "best buy"
            ).any { lower.contains(it) } -> "Shopping"
            listOf(
                "spotify", "netflix", "youtube", "disney+", "hulu", "google ai", "icloud", "chatgpt", "openai", "claude", "adobe"
            ).any { lower.contains(it) } -> "Subscriptions"
            listOf(
                "viettel", "mobifone", "vinaphone", "vnpt", "fpt", "verizon", "t-mobile", "at&t", "vodafone", "singtel", "starhub"
            ).any { lower.contains(it) } -> "Phone Bill"
            listOf("evn", "điện", "nước", "water", "electric", "utility", "laundry", "con edison", "sp group").any { lower.contains(it) } -> "Bills & Utilities"
            else -> "Other Expense"
        }
    }
}
