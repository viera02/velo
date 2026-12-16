package com.velo.spend.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.velo.spend.VeloApp
import com.velo.spend.data.model.PendingNotificationEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private val knownFinancePackages = mapOf(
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
        "com.google.android.apps.walletnfcrel" to "Google Wallet"
    )

    // Unmistakable marketing / game spam blacklist
    private val hardPromoBlacklist = listOf(
        "chơi game", "điểm danh", "chốt đơn", "nhận tới", "nhận đến", "lên tới", "lên đến",
        "khuyến mãi", "khuyến mại", "giảm ngay", "voucher", "trúng thưởng", "mua sắm ngay",
        "mở ngay", "đăng ký ngay", "vay ngay", "tặng ngay", "hoàn tiền đến", "hoàn tiền tới",
        "x2 tiền hoàn", "siêu sale", "flash sale", "mời bạn", "quay thưởng", "vòng quay",
        "rinh quà", "săn deal", "deal hot", "👉", "🎁", "🔥", "💰", "✨"
    )

    // Softer promo keywords (only reject when notification has NO signed delta amount)
    private val softPromoBlacklist = listOf(
        "ưu đãi", "quà tặng", "nhận quà", "airpods", "iphone", "cơ hội",
        "miễn phí", "giáng sinh", "sinh nhật", "tích điểm", "🎉"
    )

    // Verified real transaction markers required to accept an unsigned financial alert
    private val settledTxMarkers = listOf(
        "số dư tk", "so du tk", "biến động số dư", "bien dong so du",
        "đã thanh toán thành công", "thanh toán thành công", "thanh toan thanh cong",
        "giao dịch thành công", "giao dich thanh cong",
        "chuyển tiền thành công", "chuyen tien thanh cong",
        "nhận tiền thành công", "nhan tien thanh cong",
        "bạn đã nhận được", "tài khoản vừa nhận", "tk vừa nhận",
        "số dư mới", "số dư:", "số dư hiện tại", "sd:", "ps:", "gd:"
    )

    // Use negative lookahead (?![A-Za-zÀ-ỹ]) instead of ASCII \b so Unicode đ / ₫ / VNĐ match reliably!
    private val signedAmountRegex = Regex(
        """([+-])\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val explicitTxAmountRegex = Regex(
        """(?:số tiền|so tien|thanh toán(?:\s+thành công)?|thanh toan(?:\s+thanh cong)?|nhận được|nhan duoc|chuyển(?:\s+tiền)?|chuyen(?:\s+tien)?|gd|ps)\s*[:.]?\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val balanceSegmentRegex = Regex(
        """(?:số dư(?:\s+(?:tk|hiện tại|mới|khả dụng))?|so du(?:\s+(?:tk|hien tai|moi|kha dung))?|sd)\s*[:.]?\s*[+-]?\s*\d[\d.,]*\s*(?:VND|VNĐ|₫|đ)?""",
        RegexOption.IGNORE_CASE
    )
    private val unsignedAmountRegex = Regex(
        """(\d{1,3}(?:[.,]\d{3})+|\d{4,})(?:[.,]\d{1,2})?\s*(?:VND|VNĐ|₫|đ)(?![A-Za-zÀ-ỹ])""",
        RegexOption.IGNORE_CASE
    )
    private val memoStripRegex = Regex("""(?:ND|Nội dung|Noi dung)\s*[:.].*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (text.isBlank()) return

        val combined = "$title $text"
        val lower = combined.lowercase()
        val headerWithoutMemo = memoStripRegex.replace(combined, "").lowercase()

        // 1. Reject unmistakable marketing / game spam (checked outside user transfer memo)
        if (hardPromoBlacklist.any { headerWithoutMemo.contains(it) }) return

        // 2. Identify financial app
        val appLabel = knownFinancePackages[pkg] ?: run {
            val looksFinancial = settledTxMarkers.any { lower.contains(it) }
            if (!looksFinancial) return
            pkg.substringAfterLast('.')
        }

        // 3. Require explicit signed transaction amount OR settled transaction phrasing
        val signedMatch = signedAmountRegex.find(combined)
        val hasSettledPhrase = settledTxMarkers.any { lower.contains(it) }
        if (signedMatch == null && !hasSettledPhrase) return

        // Soft promo words only block notifications without a signed balance delta
        if (signedMatch == null && softPromoBlacklist.any { headerWithoutMemo.contains(it) }) return

        // Prefer signed delta -> explicit tx-verb amount -> unsigned amount outside "Số dư" segments
        val (signGroup, rawDigits) = if (signedMatch != null) {
            signedMatch.groupValues[1] to signedMatch.groupValues[2]
        } else {
            val explicit = explicitTxAmountRegex.find(combined)
            if (explicit != null) {
                "" to explicit.groupValues[1]
            } else {
                val withoutBalances = balanceSegmentRegex.replace(combined, " ")
                val m = unsignedAmountRegex.find(withoutBalances) ?: return
                "" to m.groupValues[1]
            }
        }

        val amount = rawDigits.replace(".", "").replace(",", "").toLongOrNull() ?: return
        if (amount < 1_000L) return

        val detectedType = when {
            signGroup == "+" -> "income"
            signGroup == "-" -> "expense"
            listOf(
                "bạn đã nhận", "ban da nhan", "đã nhận được", "da nhan duoc",
                "nhận tiền thành công", "nhan tien thanh cong",
                "tài khoản vừa nhận", "tk vừa nhận", "hoàn tiền thành công",
                "cộng tiền", "credit", "incoming"
            ).any { headerWithoutMemo.contains(it) } -> "income"
            else -> "expense"
        }

        val cleanMerchant = extractCleanNote(text)
        val suggestedCategory = guessCategory("$lower ${cleanMerchant.lowercase()}", detectedType)

        val repo = (application as? VeloApp)?.repository ?: return
        scope.launch {
            repo.addOrMergePendingNotification(
                PendingNotificationEntity(
                    appPackage = pkg,
                    appLabel = appLabel,
                    rawTitle = cleanMerchant.ifBlank { title },
                    rawText = text,
                    detectedType = detectedType,
                    detectedAmount = amount,
                    suggestedCategory = suggestedCategory,
                    timestampMillis = System.currentTimeMillis()
                )
            )
        }
    }

    companion object {
        /** Extract clean merchant or payment description from verbose Vietnamese bank notifications. */
        fun extractCleanNote(rawText: String): String {
            // Pattern 1: VCB QR Pay receipt: "thanh toán thành công số tiền 49,000 VND cho GS25 THE METT, số hóa đơn..."
            Regex("""(?<![A-Za-zÀ-ỹ])(?:cho|tại|tai)\s+([A-Za-z0-9À-ỹ\s._\-&]+?)(?:,\s*số hóa đơn|,|\.|Ref|lúc|luc|$)""", RegexOption.IGNORE_CASE)
                .findAll(rawText)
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

            // Pattern 2: "ND: Highlands Coffee" / "Noi dung: ..."
            Regex("""(?:ND|Nội dung|Noi dung)\s*[:.]\s*([^.,\n]+)""", RegexOption.IGNORE_CASE)
                .find(rawText)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.length in 2..45 }
                ?.let { return it }

            return ""
        }

        fun guessCategory(text: String, type: String): String {
            if (type == "income") {
                return if (text.contains("lương") || text.contains("salary")) "Salary" else "Incoming transfer"
            }
            return when {
                listOf(
                    "coffee", "highlands", "phúc long", "phuc long", "starbucks", "katinat",
                    "grabfood", "shopeefood", "kfc", "lotteria", "jollibee", "cơm", "phở", "bún",
                    "trà sữa", "gs25", "circle k", "7-eleven", "familymart", "ministop", "bánh mì", "lunch", "dinner"
                ).any { text.contains(it) } -> "Food & Beverage"
                listOf("grab", "be ", "xanh sm", "petrol", "xăng", "gasoline", "parking").any { text.contains(it) } -> "Transportation"
                listOf("shopee", "lazada", "tiki", "uniqlo", "winmart", "coopmart", "aeon", "guardian", "hasaki").any { text.contains(it) } -> "Shopping"
                listOf("spotify", "netflix", "youtube", "google ai", "icloud", "chatgpt").any { text.contains(it) } -> "Subscriptions"
                listOf("viettel", "mobifone", "vinaphone", "vnpt", "fpt").any { text.contains(it) } -> "Phone Bill"
                listOf("evn", "điện", "nước", "water", "laundry").any { text.contains(it) } -> "Bills & Utilities"
                else -> "Other Expense"
            }
        }
    }
}
