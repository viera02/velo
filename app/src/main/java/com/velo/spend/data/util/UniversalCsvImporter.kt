package com.velo.spend.data.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class ParsedCsvRow(
    val dateIso: String,
    val type: String, // "expense" | "income" | "transfer"
    val amountMinor: Long,
    val currency: String,
    val categoryName: String,
    val walletName: String,
    val note: String,
    val tags: String
)

data class CsvImportPreview(
    val rows: List<ParsedCsvRow>,
    val detectedFormat: String, // "velo" | "ynab" | "spendee" | "generic"
    val detectedCurrency: String,
    val minDateIso: String,
    val maxDateIso: String,
    val hasWalletColumn: Boolean,
    val skippedRows: Int
)

/**
 * Pure-Kotlin universal CSV parser supporting Velo CSV exports, YNAB, Spendee,
 * Wallet by BudgetBakers, and generic bank statements.
 */
object UniversalCsvImporter {

    private val isoDateRegex = Regex("""^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})""")
    private val slashDateRegex = Regex("""^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})""")

    fun looksLikeCsv(rawText: String): Boolean {
        val trimmed = rawText.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty() || trimmed.startsWith("{") || trimmed.startsWith("[")) return false
        val firstLine = trimmed.lineSequence().firstOrNull { it.isNotBlank() } ?: return false
        val sepCount = maxOf(firstLine.count { it == ',' }, firstLine.count { it == ';' }, firstLine.count { it == '\t' })
        return sepCount >= 2
    }

    fun parse(rawCsv: String, fallbackCurrency: String = "USD"): CsvImportPreview {
        val cleaned = rawCsv.trimStart('\uFEFF')
        val lines = splitLogicalCsvLines(cleaned)
        if (lines.size < 2) {
            return CsvImportPreview(emptyList(), "generic", fallbackCurrency, "", "", false, 0)
        }

        val delimiter = detectDelimiter(lines.first())
        val headersRaw = parseCsvLine(lines.first(), delimiter)
        val headers = headersRaw.map { it.trim().lowercase(Locale.US) }

        val isVeloFormat = headers.size >= 6 &&
            headers[0] == "date" &&
            headers[1] == "month" &&
            headers[2] == "type" &&
            headers[3] == "category" &&
            headers[4] == "amount"

        val dateCol = findCol(headers, "date", "transaction date", "posting date", "time", "ngày", "fecha", "日付")
        val typeCol = findCol(headers, "type", "transaction type", "loại", "tipo")
        val categoryCol = findCol(headers, "category", "category name", "sub-category", "subcategory", "danh mục", "categoría", "カテゴリ")
        val amountCol = findCol(headers, "amount", "value", "total", "số tiền", "monto", "金額")
        val outflowCol = findCol(headers, "outflow", "debit", "withdrawal", "expense", "spent")
        val inflowCol = findCol(headers, "inflow", "credit", "deposit", "income", "received")
        val currencyCol = findCol(headers, "currency", "ccy", "tiền tệ", "moneda")
        val walletCol = findCol(headers, "wallet", "account", "account name", "bank", "ví", "cuenta")
        val payeeCol = findCol(headers, "payee", "merchant", "counterparty", "name")
        val noteCol = findCol(headers, "note", "memo", "description", "details", "ghi chú", "nota", "メモ")
        val tagsCol = findCol(headers, "tags", "labels", "tag")

        if (dateCol < 0 || (amountCol < 0 && outflowCol < 0 && inflowCol < 0)) {
            return CsvImportPreview(emptyList(), "generic", fallbackCurrency, "", "", false, lines.size - 1)
        }

        val detectedFormat = when {
            isVeloFormat -> "velo"
            outflowCol >= 0 && inflowCol >= 0 && payeeCol >= 0 -> "ynab"
            headers.contains("category name") -> "spendee"
            else -> "generic"
        }

        val dataRows = lines.drop(1).map { parseCsvLine(it, delimiter) }

        // Disambiguate DD/MM/YYYY vs MM/DD/YYYY across all rows
        var dmyVotes = 0
        var mdyVotes = 0
        for (cols in dataRows) {
            val rawDate = cols.getOrNull(dateCol)?.trim().orEmpty()
            val m = slashDateRegex.find(rawDate) ?: continue
            val p1 = m.groupValues[1].toIntOrNull() ?: continue
            val p2 = m.groupValues[2].toIntOrNull() ?: continue
            if (p1 > 12 && p2 in 1..12) dmyVotes++
            else if (p2 > 12 && p1 in 1..12) mdyVotes++
        }
        val preferDayFirst = dmyVotes >= mdyVotes

        val parsedRows = ArrayList<ParsedCsvRow>(dataRows.size)
        var skipped = 0
        val currencyCounts = LinkedHashMap<String, Int>()

        for (cols in dataRows) {
            if (cols.all { it.isBlank() }) continue
            val rawDate = cols.getOrNull(dateCol)?.trim().orEmpty()
            val date = parseFlexibleDate(rawDate, preferDayFirst)
            if (date == null) {
                skipped++
                continue
            }

            val rowCurrencyRaw = cols.getOrNull(currencyCol)?.trim().orEmpty()
            val rawAmountStr = cols.getOrNull(amountCol)?.trim().orEmpty()
            val rawOutflowStr = cols.getOrNull(outflowCol)?.trim().orEmpty()
            val rawInflowStr = cols.getOrNull(inflowCol)?.trim().orEmpty()

            val detectedRowCurrency = resolveCurrency(
                explicitCode = rowCurrencyRaw,
                amountSamples = listOf(rawAmountStr, rawOutflowStr, rawInflowStr),
                fallback = fallbackCurrency
            )

            var rowType = cols.getOrNull(typeCol)?.trim()?.lowercase(Locale.US).orEmpty()
            var amountMinor: Long? = null

            if (isVeloFormat) {
                // Velo CSV stores raw integer minor units directly
                amountMinor = rawAmountStr.replace(",", "").toLongOrNull()?.let(::abs)
            } else if (outflowCol >= 0 && inflowCol >= 0) {
                val outVal = parseSignedMajorToMinor(rawOutflowStr, detectedRowCurrency)?.let(::abs) ?: 0L
                val inVal = parseSignedMajorToMinor(rawInflowStr, detectedRowCurrency)?.let(::abs) ?: 0L
                when {
                    outVal > 0L -> {
                        amountMinor = outVal
                        if (rowType.isBlank()) rowType = "expense"
                    }
                    inVal > 0L -> {
                        amountMinor = inVal
                        if (rowType.isBlank()) rowType = "income"
                    }
                }
            } else if (amountCol >= 0) {
                val signed = parseSignedMajorToMinor(rawAmountStr, detectedRowCurrency)
                if (signed != null && signed != 0L) {
                    amountMinor = abs(signed)
                    if (rowType.isBlank()) {
                        rowType = if (signed < 0L) "expense" else "income"
                    }
                }
            }

            if (amountMinor == null || amountMinor <= 0L) {
                skipped++
                continue
            }

            val normalizedType = when {
                rowType.contains("transfer") -> "transfer"
                rowType.contains("in") || rowType.contains("credit") || rowType.contains("deposit") || rowType == "thu" -> "income"
                rowType.contains("out") || rowType.contains("exp") || rowType.contains("debit") || rowType == "chi" -> "expense"
                else -> "expense"
            }
            // Imports default transfers without a destination column to expense/income cleanly
            val safeType = if (normalizedType == "transfer") "expense" else normalizedType

            val rawCategory = cols.getOrNull(categoryCol)?.trim().orEmpty()
            val payee = cols.getOrNull(payeeCol)?.trim().orEmpty()
            val memo = cols.getOrNull(noteCol)?.trim().orEmpty()
            val combinedNote = when {
                payee.isNotBlank() && memo.isNotBlank() && !memo.contains(payee, ignoreCase = true) -> "$payee · $memo"
                memo.isNotBlank() -> memo
                payee.isNotBlank() -> payee
                else -> ""
            }
            val finalCategory = rawCategory.ifBlank {
                BankNotificationParser.guessCategory(combinedNote, safeType)
            }
            val walletName = cols.getOrNull(walletCol)?.trim().orEmpty()
            val tags = cols.getOrNull(tagsCol)?.trim().orEmpty()

            currencyCounts[detectedRowCurrency] = (currencyCounts[detectedRowCurrency] ?: 0) + 1
            parsedRows.add(
                ParsedCsvRow(
                    dateIso = date.toString(),
                    type = safeType,
                    amountMinor = amountMinor,
                    currency = detectedRowCurrency,
                    categoryName = finalCategory,
                    walletName = walletName,
                    note = combinedNote,
                    tags = tags
                )
            )
        }

        val dominantCurrency = currencyCounts.maxByOrNull { it.value }?.key ?: fallbackCurrency
        val minDate = parsedRows.minOfOrNull { it.dateIso }.orEmpty()
        val maxDate = parsedRows.maxOfOrNull { it.dateIso }.orEmpty()

        return CsvImportPreview(
            rows = parsedRows,
            detectedFormat = detectedFormat,
            detectedCurrency = dominantCurrency,
            minDateIso = minDate,
            maxDateIso = maxDate,
            hasWalletColumn = walletCol >= 0 && parsedRows.any { it.walletName.isNotBlank() },
            skippedRows = skipped
        )
    }

    private fun findCol(headers: List<String>, vararg aliases: String): Int {
        for (alias in aliases) {
            val exact = headers.indexOfFirst { it == alias }
            if (exact >= 0) return exact
        }
        for (alias in aliases) {
            val partial = headers.indexOfFirst { it.contains(alias) }
            if (partial >= 0) return partial
        }
        return -1
    }

    private fun detectDelimiter(headerLine: String): Char {
        val commas = headerLine.count { it == ',' }
        val semis = headerLine.count { it == ';' }
        val tabs = headerLine.count { it == '\t' }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    /** Splits CSV text into logical rows while keeping quoted multi-line fields intact. */
    private fun splitLogicalCsvLines(raw: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < raw.length && raw[i + 1] == '"') {
                        cur.append("\"\"")
                        i += 2
                        continue
                    } else {
                        inQuotes = !inQuotes
                        cur.append(ch)
                    }
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') i++
                    if (cur.isNotEmpty()) {
                        out.add(cur.toString())
                        cur.clear()
                    }
                }
                else -> cur.append(ch)
            }
            i++
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    private fun resolveCurrency(
        explicitCode: String,
        amountSamples: List<String>,
        fallback: String
    ): String {
        val upper = explicitCode.uppercase(Locale.US)
        if (upper.length == 3 && CurrencyRegistry.codes.contains(upper)) return upper
        for (sample in amountSamples) {
            if (sample.isBlank()) continue
            val detected = BankNotificationParser.detectCurrencyInText(sample, "")
            if (detected.isNotEmpty()) return detected
        }
        return fallback
    }

    private fun parseSignedMajorToMinor(raw: String, currency: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val isAccountingNegative = trimmed.startsWith("(") && trimmed.endsWith(")")
        val hasMinus = trimmed.contains('-') || isAccountingNegative
        val numericOnly = trimmed
            .replace("(", "")
            .replace(")", "")
            .replace(Regex("""[^0-9.,]"""), "")
            .trim()
        if (numericOnly.isEmpty()) return null
        val magnitude = BankNotificationParser.parseNumberToMinor(numericOnly, currency) ?: return null
        return if (hasMinus) -magnitude else magnitude
    }

    private fun parseFlexibleDate(raw: String, preferDayFirst: Boolean): LocalDate? {
        val clean = raw.trim().substringBefore('T').substringBefore(' ')
        if (clean.isEmpty()) return null

        isoDateRegex.find(clean)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
        }

        slashDateRegex.find(clean)?.let { m ->
            val p1 = m.groupValues[1].toIntOrNull() ?: return@let
            val p2 = m.groupValues[2].toIntOrNull() ?: return@let
            val rawY = m.groupValues[3].toIntOrNull() ?: return@let
            val y = if (rawY < 100) 2000 + rawY else rawY
            val (mo, d) = when {
                p1 > 12 -> p2 to p1
                p2 > 12 -> p1 to p2
                preferDayFirst -> p2 to p1
                else -> p1 to p2
            }
            return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
        }

        val namedPatterns = listOf("d MMM yyyy", "dd MMM yyyy", "MMM d, yyyy", "MMM dd, yyyy", "yyyy MMM d")
        for (pat in namedPatterns) {
            runCatching { LocalDate.parse(raw.trim(), DateTimeFormatter.ofPattern(pat, Locale.US)) }
                .getOrNull()?.let { return it }
        }
        return null
    }
}
