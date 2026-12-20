package com.velo.spend.data.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class CurrencySpec(
    val code: String,
    val symbol: String,
    val nameEn: String,
    val nameVi: String,
    val decimals: Int, // 0 for zero-decimal (VND/JPY/KRW/IDR), 2 for cent-based currencies
    val symbolAfter: Boolean,
    val defaultRateToVnd: Double, // VND per 1 major unit of this currency
    val quickPresetsMinor: List<Pair<Long, String>>
) {
    val scale: Long get() = if (decimals == 2) 100L else 1L
    val supportsTripleZero: Boolean get() = decimals == 0

    fun displayName(locale: Locale = Locale.getDefault()): String =
        if (locale.language.equals("vi", ignoreCase = true)) nameVi else nameEn
}

/**
 * Central offline currency registry for Velo.
 *
 * All monetary amounts are stored as integer minor units ([Long]):
 * - Zero-decimal currencies (VND, JPY, KRW, IDR): 1 minor unit = 1 major unit (100% lossless for existing VND data).
 * - Two-decimal currencies (USD, EUR, GBP, SGD, AUD, CAD, THB, CNY): 100 minor units = 1.00 major unit.
 *
 * Wallet FX rates are persisted in [com.velo.spend.data.model.WalletEntity.exchangeRateToVnd] as
 * "VND per 1 major unit of wallet currency", enabling exact cross-conversion to any chosen base currency
 * without requiring a destructive database migration.
 */
object CurrencyRegistry {

    val all: List<CurrencySpec> = listOf(
        CurrencySpec(
            code = "VND",
            symbol = "₫",
            nameEn = "Vietnamese Dong",
            nameVi = "Đồng Việt Nam",
            decimals = 0,
            symbolAfter = true,
            defaultRateToVnd = 1.0,
            quickPresetsMinor = listOf(
                35_000L to "35k",
                50_000L to "50k",
                100_000L to "100k",
                200_000L to "200k",
                500_000L to "500k",
                1_000_000L to "1M"
            )
        ),
        CurrencySpec(
            code = "USD",
            symbol = "$",
            nameEn = "US Dollar",
            nameVi = "Đô la Mỹ",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 25_400.0,
            quickPresetsMinor = listOf(
                500L to "$5",
                1_000L to "$10",
                2_000L to "$20",
                5_000L to "$50",
                10_000L to "$100",
                20_000L to "$200"
            )
        ),
        CurrencySpec(
            code = "EUR",
            symbol = "€",
            nameEn = "Euro",
            nameVi = "Euro",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 27_500.0,
            quickPresetsMinor = listOf(
                500L to "€5",
                1_000L to "€10",
                2_000L to "€20",
                5_000L to "€50",
                10_000L to "€100",
                20_000L to "€200"
            )
        ),
        CurrencySpec(
            code = "GBP",
            symbol = "£",
            nameEn = "British Pound",
            nameVi = "Bảng Anh",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 32_200.0,
            quickPresetsMinor = listOf(
                500L to "£5",
                1_000L to "£10",
                2_000L to "£20",
                5_000L to "£50",
                10_000L to "£100",
                20_000L to "£200"
            )
        ),
        CurrencySpec(
            code = "JPY",
            symbol = "¥",
            nameEn = "Japanese Yen",
            nameVi = "Yên Nhật",
            decimals = 0,
            symbolAfter = false,
            defaultRateToVnd = 168.0,
            quickPresetsMinor = listOf(
                500L to "¥500",
                1_000L to "¥1k",
                2_000L to "¥2k",
                5_000L to "¥5k",
                10_000L to "¥10k",
                20_000L to "¥20k"
            )
        ),
        CurrencySpec(
            code = "KRW",
            symbol = "₩",
            nameEn = "South Korean Won",
            nameVi = "Won Hàn Quốc",
            decimals = 0,
            symbolAfter = false,
            defaultRateToVnd = 18.5,
            quickPresetsMinor = listOf(
                5_000L to "₩5k",
                10_000L to "₩10k",
                20_000L to "₩20k",
                50_000L to "₩50k",
                100_000L to "₩100k",
                200_000L to "₩200k"
            )
        ),
        CurrencySpec(
            code = "SGD",
            symbol = "S$",
            nameEn = "Singapore Dollar",
            nameVi = "Đô la Singapore",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 19_000.0,
            quickPresetsMinor = listOf(
                500L to "S$5",
                1_000L to "S$10",
                2_000L to "S$20",
                5_000L to "S$50",
                10_000L to "S$100",
                20_000L to "S$200"
            )
        ),
        CurrencySpec(
            code = "AUD",
            symbol = "A$",
            nameEn = "Australian Dollar",
            nameVi = "Đô la Úc",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 16_500.0,
            quickPresetsMinor = listOf(
                500L to "A$5",
                1_000L to "A$10",
                2_000L to "A$20",
                5_000L to "A$50",
                10_000L to "A$100",
                20_000L to "A$200"
            )
        ),
        CurrencySpec(
            code = "CAD",
            symbol = "C$",
            nameEn = "Canadian Dollar",
            nameVi = "Đô la Canada",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 18_200.0,
            quickPresetsMinor = listOf(
                500L to "C$5",
                1_000L to "C$10",
                2_000L to "C$20",
                5_000L to "C$50",
                10_000L to "C$100",
                20_000L to "C$200"
            )
        ),
        CurrencySpec(
            code = "THB",
            symbol = "฿",
            nameEn = "Thai Baht",
            nameVi = "Baht Thái",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 740.0,
            quickPresetsMinor = listOf(
                5_000L to "฿50",
                10_000L to "฿100",
                20_000L to "฿200",
                50_000L to "฿500",
                100_000L to "฿1k",
                200_000L to "฿2k"
            )
        ),
        CurrencySpec(
            code = "CNY",
            symbol = "¥",
            nameEn = "Chinese Yuan",
            nameVi = "Nhân dân tệ",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 3_520.0,
            quickPresetsMinor = listOf(
                2_000L to "¥20",
                5_000L to "¥50",
                10_000L to "¥100",
                20_000L to "¥200",
                50_000L to "¥500",
                100_000L to "¥1k"
            )
        ),
        CurrencySpec(
            code = "IDR",
            symbol = "Rp",
            nameEn = "Indonesian Rupiah",
            nameVi = "Rupiah Indonesia",
            decimals = 0,
            symbolAfter = false,
            defaultRateToVnd = 1.6,
            quickPresetsMinor = listOf(
                25_000L to "25k",
                50_000L to "50k",
                100_000L to "100k",
                200_000L to "200k",
                500_000L to "500k",
                1_000_000L to "1M"
            )
        ),
        CurrencySpec(
            code = "MYR",
            symbol = "RM",
            nameEn = "Malaysian Ringgit",
            nameVi = "Ringgit Malaysia",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 5_750.0,
            quickPresetsMinor = listOf(
                1_000L to "RM10",
                2_000L to "RM20",
                5_000L to "RM50",
                10_000L to "RM100",
                20_000L to "RM200",
                50_000L to "RM500"
            )
        ),
        CurrencySpec(
            code = "PHP",
            symbol = "₱",
            nameEn = "Philippine Peso",
            nameVi = "Peso Philippines",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 440.0,
            quickPresetsMinor = listOf(
                10_000L to "₱100",
                20_000L to "₱200",
                50_000L to "₱500",
                100_000L to "₱1k",
                200_000L to "₱2k",
                500_000L to "₱5k"
            )
        ),
        CurrencySpec(
            code = "INR",
            symbol = "₹",
            nameEn = "Indian Rupee",
            nameVi = "Rupee Ấn Độ",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 300.0,
            quickPresetsMinor = listOf(
                10_000L to "₹100",
                20_000L to "₹200",
                50_000L to "₹500",
                100_000L to "₹1k",
                200_000L to "₹2k",
                500_000L to "₹5k"
            )
        ),
        CurrencySpec(
            code = "CHF",
            symbol = "CHF ",
            nameEn = "Swiss Franc",
            nameVi = "Franc Thụy Sĩ",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 28_900.0,
            quickPresetsMinor = listOf(
                500L to "5",
                1_000L to "10",
                2_000L to "20",
                5_000L to "50",
                10_000L to "100",
                20_000L to "200"
            )
        ),
        CurrencySpec(
            code = "NZD",
            symbol = "NZ$",
            nameEn = "New Zealand Dollar",
            nameVi = "Đô la New Zealand",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 15_100.0,
            quickPresetsMinor = listOf(
                500L to "NZ$5",
                1_000L to "NZ$10",
                2_000L to "NZ$20",
                5_000L to "NZ$50",
                10_000L to "NZ$100",
                20_000L to "NZ$200"
            )
        ),
        CurrencySpec(
            code = "HKD",
            symbol = "HK$",
            nameEn = "Hong Kong Dollar",
            nameVi = "Đô la Hồng Kông",
            decimals = 2,
            symbolAfter = false,
            defaultRateToVnd = 3_270.0,
            quickPresetsMinor = listOf(
                2_000L to "HK$20",
                5_000L to "HK$50",
                10_000L to "HK$100",
                20_000L to "HK$200",
                50_000L to "HK$500",
                100_000L to "HK$1k"
            )
        ),
        CurrencySpec(
            code = "TWD",
            symbol = "NT$",
            nameEn = "New Taiwan Dollar",
            nameVi = "Đô la Đài Loan",
            decimals = 0,
            symbolAfter = false,
            defaultRateToVnd = 785.0,
            quickPresetsMinor = listOf(
                100L to "NT$100",
                200L to "NT$200",
                500L to "NT$500",
                1_000L to "NT$1k",
                2_000L to "NT$2k",
                5_000L to "NT$5k"
            )
        )
    )

    private val byCode: Map<String, CurrencySpec> = all.associateBy { it.code }

    val codes: List<String> = all.map { it.code }

    fun get(code: String): CurrencySpec =
        byCode[code.trim().uppercase(Locale.US)] ?: CurrencySpec(
            code = code.trim().uppercase(Locale.US).ifBlank { "VND" },
            symbol = code.trim().uppercase(Locale.US).ifBlank { "₫" },
            nameEn = code,
            nameVi = code,
            decimals = 0,
            symbolAfter = true,
            defaultRateToVnd = 1.0,
            quickPresetsMinor = all.first().quickPresetsMinor
        )

    fun decimalsOf(code: String): Int = get(code).decimals

    fun scaleOf(code: String): Long = get(code).scale

    fun defaultRateToVnd(code: String): Double = get(code).defaultRateToVnd

    fun defaultRateBetween(fromCurrency: String, toCurrency: String): Double {
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) return 1.0
        val toVnd = defaultRateToVnd(toCurrency).takeIf { it > 0.0 } ?: 1.0
        return defaultRateToVnd(fromCurrency) / toVnd
    }

    /** Expresses a wallet's stored [rateToVnd] in terms of [baseCurrency] (1 wallet unit = ? base units). */
    fun rateInBase(walletCurrency: String, walletRateToVnd: Double, baseCurrency: String): Double {
        if (walletCurrency.equals(baseCurrency, ignoreCase = true)) return 1.0
        val effectiveVnd = walletRateToVnd.takeIf { it > 0.0 } ?: defaultRateToVnd(walletCurrency)
        val baseVnd = defaultRateToVnd(baseCurrency).takeIf { it > 0.0 } ?: 1.0
        return effectiveVnd / baseVnd
    }

    /** Converts a user-entered rate ("1 wallet unit = [rateToBase] base units") into VND per 1 wallet unit. */
    fun rateToVndFromBase(walletCurrency: String, rateToBase: Double, baseCurrency: String): Double {
        if (walletCurrency.equals("VND", ignoreCase = true)) return 1.0
        if (walletCurrency.equals(baseCurrency, ignoreCase = true)) return defaultRateToVnd(walletCurrency)
        val clean = rateToBase.takeIf { it > 0.0 && it.isFinite() }
            ?: return defaultRateToVnd(walletCurrency)
        return clean * defaultRateToVnd(baseCurrency)
    }

    /**
     * Converts [amountMinor] from [fromCurrency] (using [fromRateToVnd]) into minor units of [toCurrency]
     * (using [toRateToVnd], defaulting to [defaultRateToVnd]).
     * Returns [amountMinor] unchanged when both currencies match to avoid any rounding drift.
     */
    fun convertMinor(
        amountMinor: Long,
        fromCurrency: String,
        fromRateToVnd: Double,
        toCurrency: String,
        toRateToVnd: Double = defaultRateToVnd(toCurrency)
    ): Long {
        if (amountMinor == 0L) return 0L
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) return amountMinor
        val fromSpec = get(fromCurrency)
        val toSpec = get(toCurrency)
        val effectiveFromVnd = fromRateToVnd.takeIf { it > 0.0 && it.isFinite() } ?: fromSpec.defaultRateToVnd
        val effectiveToVnd = toRateToVnd.takeIf { it > 0.0 && it.isFinite() } ?: toSpec.defaultRateToVnd
        val majorFrom = amountMinor.toDouble() / fromSpec.scale.toDouble()
        val majorTo = (majorFrom * effectiveFromVnd) / effectiveToVnd
        val minorTo = majorTo * toSpec.scale.toDouble()
        return if (minorTo.isFinite()) minorTo.roundToLong() else amountMinor
    }

    /** Formats a human-readable exchange rate without trailing noise zeros (e.g. 25400, 1.08, 0.0066). */
    fun formatRateForInput(rate: Double): String {
        if (!rate.isFinite() || rate <= 0.0) return "1"
        val rounded = when {
            rate >= 100.0 -> String.format(Locale.US, "%.2f", rate)
            rate >= 1.0 -> String.format(Locale.US, "%.4f", rate)
            else -> String.format(Locale.US, "%.6f", rate)
        }
        return rounded.trimEnd('0').trimEnd('.')
    }

    /** Suggests the most natural default currency from a device locale. */
    fun suggestedCurrencyForLocale(locale: Locale): String {
        val country = locale.country.uppercase(Locale.US)
        val lang = locale.language.lowercase(Locale.US)
        return when {
            country == "VN" || (country.isEmpty() && lang == "vi") -> "VND"
            country == "JP" || (country.isEmpty() && lang == "ja") -> "JPY"
            country == "KR" || (country.isEmpty() && lang == "ko") -> "KRW"
            country == "GB" -> "GBP"
            country == "SG" -> "SGD"
            country == "AU" -> "AUD"
            country == "CA" -> "CAD"
            country == "NZ" -> "NZD"
            country == "HK" -> "HKD"
            country == "TW" -> "TWD"
            country == "MY" -> "MYR"
            country == "PH" -> "PHP"
            country == "IN" -> "INR"
            country == "CH" -> "CHF"
            country == "TH" || (country.isEmpty() && lang == "th") -> "THB"
            country == "CN" || (country.isEmpty() && lang == "zh") -> "CNY"
            country == "ID" || (country.isEmpty() && lang == "id") -> "IDR"
            country in setOf(
                "DE", "FR", "IT", "ES", "NL", "BE", "AT", "PT", "IE", "FI", "GR",
                "LU", "SK", "SI", "EE", "LV", "LT", "CY", "MT", "HR"
            ) -> "EUR"
            country == "US" -> "USD"
            else -> "USD"
        }
    }

    /** Default goal contribution suggestion in minor units for the active currency. */
    fun defaultContributionMinor(currency: String): Long {
        val spec = get(currency)
        return when (spec.code) {
            "VND" -> 500_000L
            "IDR" -> 500_000L
            "KRW" -> 50_000L
            "JPY" -> 5_000L
            "TWD" -> 1_000L
            "THB" -> 50_000L // 500.00 THB
            "CNY" -> 50_000L // 500.00 CNY
            "PHP" -> 100_000L // 1,000.00 PHP
            "INR" -> 100_000L // 1,000.00 INR
            "MYR" -> 10_000L // 100.00 MYR
            "HKD" -> 50_000L // 500.00 HKD
            else -> if (spec.decimals == 2) 5_000L else 100L // 50.00
        }
    }

    /** Parses a user-entered major-unit money string (e.g. "12.50" or "500000") into minor units. */
    fun parseInputToMinor(raw: String, currency: String): Long? {
        val trimmed = raw.trim().replace(",", "")
        if (trimmed.isEmpty() || trimmed == "-" || trimmed == "." || trimmed == "-.") return null
        val spec = get(currency)
        if (spec.decimals == 0) {
            return trimmed.substringBefore('.').toLongOrNull()
        }
        val negative = trimmed.startsWith("-")
        val unsigned = if (negative) trimmed.substring(1) else trimmed
        val parts = unsigned.split('.')
        if (parts.size > 2) return null
        val wholePart = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val fracRaw = parts.getOrElse(1) { "" }
        if (fracRaw.any { !it.isDigit() }) return null
        val fracPadded = fracRaw.take(2).padEnd(2, '0')
        val fracVal = fracPadded.toLongOrNull() ?: return null
        val magnitude = wholePart * 100L + fracVal
        return if (negative) -magnitude else magnitude
    }

    /** Formats minor units back into an editable raw input string (without thousands commas). */
    fun formatMinorForInput(minor: Long, currency: String): String {
        val spec = get(currency)
        if (spec.decimals == 0) return minor.toString()
        val neg = minor < 0L
        val absVal = abs(minor)
        val whole = absVal / 100L
        val frac = absVal % 100L
        val sign = if (neg) "-" else ""
        return if (frac == 0L) {
            "$sign$whole"
        } else {
            "$sign$whole.${frac.toString().padStart(2, '0')}"
        }
    }
}
