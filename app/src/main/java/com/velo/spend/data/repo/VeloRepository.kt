package com.velo.spend.data.repo

import android.content.Context
import android.content.Intent
import com.velo.spend.data.db.VeloDao
import com.velo.spend.data.model.BudgetEntity
import com.velo.spend.data.model.CategoryEntity
import com.velo.spend.data.model.DebtEntity
import com.velo.spend.data.model.PendingNotificationEntity
import com.velo.spend.data.model.RecurringEntity
import com.velo.spend.data.model.SavingsGoalEntity
import com.velo.spend.data.model.TransactionEntity
import com.velo.spend.data.model.WalletEntity
import com.velo.spend.data.prefs.VeloPrefs
import com.velo.spend.data.util.BalanceSyncHelper
import com.velo.spend.data.util.BankNotificationParser
import com.velo.spend.data.util.CurrencyRegistry
import com.velo.spend.data.util.LocaleHelper
import com.velo.spend.data.util.MerchantMemoryIndex
import com.velo.spend.widget.VeloWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class SnapshotRestoreResult(
    val wallets: Int,
    val categories: Int,
    val transactions: Int,
    val budgets: Int,
    val recurring: Int,
    val debts: Int,
    val goals: Int
)

enum class CaptureInsertResult {
    INSERTED,
    MERGED,
    DUPLICATE_IGNORED
}

class VeloRepository(
    private val context: Context,
    private val dao: VeloDao,
    val prefs: VeloPrefs
) {
    val walletsFlow = dao.observeWallets()
    val categoriesFlow = dao.observeCategories()
    val transactionsFlow = dao.observeAllTransactions()
    val budgetsFlow = dao.observeBudgets()
    val recurringFlow = dao.observeRecurring()
    val debtsFlow = dao.observeDebts()
    val goalsFlow = dao.observeGoals()
    val pendingNotificationsFlow = dao.observePendingNotifications()
    private val notificationMutex = Mutex()

    suspend fun ensureSeeded(
        initialBankBalance: Long = 0L,
        initialCashBalance: Long = 0L
    ) = withContext(Dispatchers.IO) {
        val settings = prefs.getSettingsOnce()
        if (settings.seeded) return@withContext

        if (dao.countCategories() == 0) {
            dao.insertCategories(defaultCategories())
        }

        if (dao.getWalletsOnce().isEmpty()) {
            val cur = settings.defaultCurrency
            val rate = CurrencyRegistry.defaultRateToVnd(cur)
            dao.insertWallet(
                WalletEntity(
                    name = "Main Bank",
                    type = "Bank",
                    role = "spending",
                    currency = cur,
                    initialBalance = initialBankBalance.coerceAtLeast(0L),
                    exchangeRateToVnd = rate,
                    colorHex = 0xFF38BDF8,
                    iconKey = "bank"
                )
            )
            dao.insertWallet(
                WalletEntity(
                    name = "Cash",
                    type = "Cash",
                    role = "spending",
                    currency = cur,
                    initialBalance = initialCashBalance.coerceAtLeast(0L),
                    exchangeRateToVnd = rate,
                    colorHex = 0xFF10B981,
                    iconKey = "wallet"
                )
            )
        }

        prefs.markSeeded()
        notifyWidgetUpdate()
    }

    suspend fun importFromMoneyLoverJson(
        jsonString: String,
        defaultWalletId: Long,
        replaceExisting: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("transactions") ?: return@withContext 0
        val existingWallets = dao.getWalletsOnce()
        val walletsByLower = existingWallets.associateBy { it.name.lowercase() }
        val existingKeys = if (replaceExisting) {
            dao.clearAllTransactions()
            emptySet()
        } else {
            dao.getAllTransactionsOnce().map {
                "${it.dateIso}|${it.type}|${it.amount}|${it.categoryName}|${it.note}"
            }.toHashSet()
        }
        val list = ArrayList<TransactionEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val dateIso = obj.optString("date", LocalDate.now().toString())
            val monthIso = obj.optString("month", dateIso.take(7))
            val type = obj.optString("type", "expense")
            val category = obj.optString("category", "Other Expense")
            val amount = obj.optLong("amount", 0L)
            val currency = obj.optString("currency", "VND")
            val note = obj.optString("note", "")
            val tags = obj.optString("tags", "")
            val walletName = obj.optString("wallet", "").trim()
            val toWalletName = obj.optString("toWallet", "").trim()
            val resolvedWalletId = walletsByLower[walletName.lowercase()]?.id ?: defaultWalletId
            val resolvedToWalletId = if (type == "transfer") {
                walletsByLower[toWalletName.lowercase()]?.id
                    ?: existingWallets.firstOrNull { it.id != resolvedWalletId }?.id
            } else null
            if (type == "transfer" && (resolvedToWalletId == null || resolvedToWalletId == resolvedWalletId)) {
                continue
            }
            val dedupKey = "$dateIso|$type|$amount|$category|$note"
            if (!replaceExisting && dedupKey in existingKeys) continue
            list.add(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    currency = currency,
                    categoryName = category,
                    walletId = resolvedWalletId,
                    toWalletId = resolvedToWalletId,
                    dateIso = dateIso,
                    monthIso = monthIso,
                    timestampMillis = runCatching {
                        LocalDate.parse(dateIso).toEpochDay() * 86_400_000L + (arr.length() - i)
                    }.getOrDefault(System.currentTimeMillis()),
                    note = note,
                    tags = tags,
                    source = obj.optString("source", "money_lover")
                )
            )
        }
        if (list.isNotEmpty()) {
            dao.insertTransactions(list)
        }
        notifyWidgetUpdate()
        list.size
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val walletsList = dao.getWalletsOnce()
        val walletsById = walletsList.associateBy { it.id }
        val categoriesList = dao.getCategoriesOnce()
        val txs = dao.getAllTransactionsOnce()
        val budgetsList = dao.getBudgetsOnce()
        val recurringList = dao.getRecurringOnce()
        val debtsList = dao.getDebtsOnce()
        val goalsList = dao.getGoalsOnce()
        val settings = prefs.getSettingsOnce()

        val walletsArr = JSONArray().apply {
            for (w in walletsList) {
                put(JSONObject().apply {
                    put("name", w.name)
                    put("type", w.type)
                    put("role", w.role)
                    put("currency", w.currency)
                    put("initialBalance", w.initialBalance)
                    put("exchangeRateToVnd", w.exchangeRateToVnd)
                    put("colorHex", w.colorHex)
                    put("iconKey", w.iconKey)
                    put("includeInTotal", w.includeInTotal)
                    put("maturityDateIso", w.maturityDateIso)
                    put("interestRatePct", w.interestRatePct)
                    put("note", w.note)
                    put("createdAt", w.createdAt)
                })
            }
        }
        val catsArr = JSONArray().apply {
            for (c in categoriesList) {
                put(JSONObject().apply {
                    put("name", c.name)
                    put("type", c.type)
                    put("iconKey", c.iconKey)
                    put("colorHex", c.colorHex)
                    put("isDefault", c.isDefault)
                })
            }
        }
        val txArr = JSONArray().apply {
            for (tx in txs) {
                put(JSONObject().apply {
                    put("date", tx.dateIso)
                    put("month", tx.monthIso)
                    put("type", tx.type)
                    put("category", tx.categoryName)
                    put("amount", tx.amount)
                    put("currency", tx.currency)
                    put("wallet", walletsById[tx.walletId]?.name ?: "Cash")
                    tx.toWalletId?.let { toId ->
                        walletsById[toId]?.name?.let { put("toWallet", it) }
                    }
                    put("timestampMillis", tx.timestampMillis)
                    put("note", tx.note)
                    put("tags", tx.tags)
                    tx.receiptUri?.let { put("receiptUri", it) }
                    put("source", tx.source)
                })
            }
        }
        val budgetsArr = JSONArray().apply {
            for (b in budgetsList) {
                put(JSONObject().apply {
                    put("name", b.name)
                    if (b.categoryName != null) put("categoryName", b.categoryName)
                    put("limitAmount", b.limitAmount)
                    put("period", b.period)
                    put("alertThresholdPct", b.alertThresholdPct)
                    put("active", b.active)
                    if (b.excludedCategories.isNotBlank()) put("excludedCategories", b.excludedCategories)
                })
            }
        }
        val recurringArr = JSONArray().apply {
            for (r in recurringList) {
                put(JSONObject().apply {
                    put("title", r.title)
                    put("type", r.type)
                    put("amount", r.amount)
                    put("categoryName", r.categoryName)
                    put("wallet", walletsById[r.walletId]?.name ?: "Cash")
                    put("frequency", r.frequency)
                    put("nextDueDateIso", r.nextDueDateIso)
                    put("autoLog", r.autoLog)
                    put("note", r.note)
                    put("active", r.active)
                    put("isVariable", r.isVariable)
                })
            }
        }
        val debtsArr = JSONArray().apply {
            for (d in debtsList) {
                put(JSONObject().apply {
                    put("personName", d.personName)
                    put("direction", d.direction)
                    put("totalAmount", d.totalAmount)
                    put("paidAmount", d.paidAmount)
                    put("dueDateIso", d.dueDateIso)
                    put("note", d.note)
                    put("settled", d.settled)
                    put("createdAt", d.createdAt)
                })
            }
        }
        val goalsArr = JSONArray().apply {
            for (g in goalsList) {
                put(JSONObject().apply {
                    put("name", g.name)
                    put("targetAmount", g.targetAmount)
                    put("savedAmount", g.savedAmount)
                    put("targetDateIso", g.targetDateIso)
                    put("iconKey", g.iconKey)
                    put("colorHex", g.colorHex)
                    put("note", g.note)
                    val linkedNames = g.linkedWalletIdSet().mapNotNull { walletsById[it]?.name }
                    if (linkedNames.isNotEmpty()) {
                        put("linkedWallets", JSONArray(linkedNames))
                    }
                })
            }
        }
        val settingsObj = JSONObject().apply {
            put("themeKey", settings.themeKey)
            put("appIconKey", settings.appIconKey)
            put("defaultCurrency", settings.defaultCurrency)
            put("languageTag", settings.languageTag)
            put("hideBalances", settings.hideBalances)
            put("showSpendableHero", settings.showSpendableHero)
            put("paydayCycleEnabled", settings.paydayCycleEnabled)
            put("paydayDay", settings.paydayDay)
            put("paydayShiftBusinessDay", settings.paydayShiftBusinessDay)
            put("paydayHolidayRegion", settings.paydayHolidayRegion)
            put("remindersEnabled", settings.remindersEnabled)
            if (settings.customBankApps.isNotEmpty()) {
                val customObj = JSONObject()
                settings.customBankApps.forEach { (pkg, lbl) -> customObj.put(pkg, lbl) }
                put("customBankApps", customObj)
            }
        }

        prefs.setLastBackupMillis(System.currentTimeMillis())

        JSONObject().apply {
            put("format", "velo_full_backup_v2")
            put("source", "Velo Spend Tracker")
            put("exported_at", LocalDate.now().toString())
            put("total_transactions", txs.size)
            put("wallets", walletsArr)
            put("categories", catsArr)
            put("transactions", txArr)
            put("budgets", budgetsArr)
            put("recurring", recurringArr)
            put("debts", debtsArr)
            put("savings_goals", goalsArr)
            put("settings", settingsObj)
        }.toString(2)
    }

    suspend fun writeFullBackupTempFile(): File = withContext(Dispatchers.IO) {
        val json = exportToJson()
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, "velo_snapshot_${LocalDate.now()}.json")
        file.writeText(json, Charsets.UTF_8)
        file
    }

    fun isFullSnapshotJson(jsonString: String): Boolean {
        return runCatching {
            val root = JSONObject(jsonString)
            root.optString("format") == "velo_full_backup_v2" && root.has("wallets")
        }.getOrDefault(false)
    }

    suspend fun restoreFullSnapshotJson(jsonString: String): SnapshotRestoreResult = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonString)
        val walletsArr = root.optJSONArray("wallets") ?: error("Missing wallets in snapshot")
        if (walletsArr.length() == 0) error("Snapshot contains no accounts")

        // Clear and restore all tables cleanly
        dao.clearAllTransactions()
        dao.clearAllRecurring()
        dao.clearAllBudgets()
        dao.clearAllDebts()
        dao.clearAllGoals()
        dao.clearAllCategories()
        dao.clearAllWallets()

        val walletIdByName = LinkedHashMap<String, Long>()
        var firstWalletId = 1L
        for (i in 0 until walletsArr.length()) {
            val o = walletsArr.getJSONObject(i)
            val w = WalletEntity(
                name = o.optString("name", "Account ${i + 1}"),
                type = o.optString("type", "Bank"),
                role = o.optString("role", "spending"),
                currency = o.optString("currency", "VND"),
                initialBalance = o.optLong("initialBalance", 0L),
                exchangeRateToVnd = o.optDouble("exchangeRateToVnd", 1.0),
                colorHex = o.optLong("colorHex", 0xFF38BDF8),
                iconKey = o.optString("iconKey", "bank"),
                includeInTotal = o.optBoolean("includeInTotal", true),
                maturityDateIso = o.optString("maturityDateIso", ""),
                interestRatePct = o.optDouble("interestRatePct", 0.0),
                note = o.optString("note", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
            val newId = dao.insertWallet(w)
            if (i == 0) firstWalletId = newId
            walletIdByName[w.name.lowercase()] = newId
        }

        val catsArr = root.optJSONArray("categories")
        var catCount = 0
        if (catsArr != null && catsArr.length() > 0) {
            val catList = ArrayList<CategoryEntity>(catsArr.length())
            for (i in 0 until catsArr.length()) {
                val o = catsArr.getJSONObject(i)
                catList.add(
                    CategoryEntity(
                        name = o.optString("name", "Other Expense"),
                        type = o.optString("type", "expense"),
                        iconKey = o.optString("iconKey", "category"),
                        colorHex = o.optLong("colorHex", 0xFF64748B),
                        isDefault = o.optBoolean("isDefault", false)
                    )
                )
            }
            dao.insertCategories(catList)
            catCount = catList.size
        } else {
            val defs = defaultCategories()
            dao.insertCategories(defs)
            catCount = defs.size
        }

        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        val txList = ArrayList<TransactionEntity>(txArr.length())
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            val dateIso = o.optString("date", LocalDate.now().toString())
            val monthIso = o.optString("month", dateIso.take(7))
            val type = o.optString("type", "expense")
            val wId = walletIdByName[o.optString("wallet", "").lowercase()] ?: firstWalletId
            val toWId = if (type == "transfer") {
                walletIdByName[o.optString("toWallet", "").lowercase()]
            } else null
            if (type == "transfer" && (toWId == null || toWId == wId)) continue
            txList.add(
                TransactionEntity(
                    type = type,
                    amount = o.optLong("amount", 0L),
                    currency = o.optString("currency", "VND"),
                    categoryName = o.optString("category", "Other Expense"),
                    walletId = wId,
                    toWalletId = toWId,
                    dateIso = dateIso,
                    monthIso = monthIso,
                    timestampMillis = o.optLong(
                        "timestampMillis",
                        runCatching { LocalDate.parse(dateIso).toEpochDay() * 86_400_000L + (txArr.length() - i) }
                            .getOrDefault(System.currentTimeMillis())
                    ),
                    note = o.optString("note", ""),
                    tags = o.optString("tags", ""),
                    receiptUri = o.optString("receiptUri", "").ifBlank { null },
                    source = o.optString("source", "manual")
                )
            )
        }
        if (txList.isNotEmpty()) dao.insertTransactions(txList)

        val budgetsArr = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until budgetsArr.length()) {
            val o = budgetsArr.getJSONObject(i)
            dao.insertBudget(
                BudgetEntity(
                    name = o.optString("name", "Budget"),
                    categoryName = if (o.has("categoryName") && !o.isNull("categoryName")) o.optString("categoryName") else null,
                    limitAmount = o.optLong("limitAmount", 0L),
                    period = o.optString("period", "monthly"),
                    alertThresholdPct = o.optInt("alertThresholdPct", 80),
                    active = o.optBoolean("active", true),
                    excludedCategories = o.optString("excludedCategories", "")
                )
            )
        }

        val recArr = root.optJSONArray("recurring") ?: JSONArray()
        for (i in 0 until recArr.length()) {
            val o = recArr.getJSONObject(i)
            val wId = walletIdByName[o.optString("wallet", "").lowercase()] ?: firstWalletId
            dao.insertRecurring(
                RecurringEntity(
                    title = o.optString("title", "Bill"),
                    type = o.optString("type", "expense"),
                    amount = o.optLong("amount", 0L),
                    categoryName = o.optString("categoryName", "Bills & Utilities"),
                    walletId = wId,
                    frequency = o.optString("frequency", "monthly"),
                    nextDueDateIso = o.optString("nextDueDateIso", LocalDate.now().toString()),
                    autoLog = o.optBoolean("autoLog", false),
                    note = o.optString("note", ""),
                    active = o.optBoolean("active", true),
                    isVariable = o.optBoolean("isVariable", false)
                )
            )
        }

        val debtsArr = root.optJSONArray("debts") ?: JSONArray()
        for (i in 0 until debtsArr.length()) {
            val o = debtsArr.getJSONObject(i)
            dao.insertDebt(
                DebtEntity(
                    personName = o.optString("personName", "Person"),
                    direction = o.optString("direction", "i_owe"),
                    totalAmount = o.optLong("totalAmount", 0L),
                    paidAmount = o.optLong("paidAmount", 0L),
                    dueDateIso = o.optString("dueDateIso", ""),
                    note = o.optString("note", ""),
                    settled = o.optBoolean("settled", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        val goalsArr = root.optJSONArray("savings_goals") ?: JSONArray()
        for (i in 0 until goalsArr.length()) {
            val o = goalsArr.getJSONObject(i)
            val linkedArr = o.optJSONArray("linkedWallets")
            val linkedIds = buildList {
                if (linkedArr != null) {
                    for (j in 0 until linkedArr.length()) {
                        val wName = linkedArr.optString(j, "").trim().lowercase()
                        walletIdByName[wName]?.let { add(it) }
                    }
                }
            }.distinct().sorted().joinToString(",")
            dao.insertGoal(
                SavingsGoalEntity(
                    name = o.optString("name", "Goal"),
                    targetAmount = o.optLong("targetAmount", 0L),
                    savedAmount = o.optLong("savedAmount", 0L),
                    targetDateIso = o.optString("targetDateIso", ""),
                    iconKey = o.optString("iconKey", "savings"),
                    colorHex = o.optLong("colorHex", 0xFF38BDF8),
                    note = o.optString("note", ""),
                    linkedWalletIds = linkedIds
                )
            )
        }

        root.optJSONObject("settings")?.let { s ->
            if (s.has("themeKey")) prefs.setTheme(s.optString("themeKey", "obsidian_emerald"))
            if (s.has("appIconKey")) {
                val iconKey = s.optString("appIconKey", "wallet")
                prefs.setAppIcon(iconKey)
                com.velo.spend.data.util.AppIconManager.applyIcon(context, iconKey)
            }
            if (s.has("defaultCurrency")) {
                prefs.setDefaultCurrency(s.optString("defaultCurrency", "VND"))
            }
            if (s.has("languageTag")) {
                val tag = s.optString("languageTag", "")
                prefs.setLanguageTag(tag)
                LocaleHelper.persistTagSync(context, tag)
            }
            if (s.has("hideBalances")) prefs.setHideBalances(s.optBoolean("hideBalances", false))
            if (s.has("showSpendableHero")) prefs.setShowSpendableHero(s.optBoolean("showSpendableHero", false))
            if (s.has("paydayCycleEnabled")) {
                prefs.setPaydayCycle(
                    enabled = s.optBoolean("paydayCycleEnabled", true),
                    day = s.optInt("paydayDay", 25),
                    shiftBusinessDay = s.optBoolean("paydayShiftBusinessDay", true),
                    holidayRegion = s.optString("paydayHolidayRegion", "").takeIf { it.isNotBlank() }
                )
            }
            s.optJSONObject("customBankApps")?.let { customObj ->
                val keys = customObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val lbl = customObj.optString(pkg, "")
                    if (pkg.isNotBlank()) prefs.addCustomBankApp(pkg, lbl)
                }
            }
            if (s.has("remindersEnabled")) prefs.setRemindersEnabled(s.optBoolean("remindersEnabled", true))
        }
        prefs.markSeeded()
        notifyWidgetUpdate()

        SnapshotRestoreResult(
            wallets = walletsArr.length(),
            categories = catCount,
            transactions = txList.size,
            budgets = budgetsArr.length(),
            recurring = recArr.length(),
            debts = debtsArr.length(),
            goals = goalsArr.length()
        )
    }

    suspend fun importUniversalCsv(
        preview: com.velo.spend.data.util.CsvImportPreview,
        defaultWalletId: Long,
        useCsvWallets: Boolean
    ): Int = withContext(Dispatchers.IO) {
        if (preview.rows.isEmpty()) return@withContext 0
        val existingWallets = dao.getWalletsOnce()
        val walletByName = existingWallets.associateBy { it.name.lowercase() }.toMutableMap()
        val existingCats = dao.getCategoriesOnce().map { it.name.lowercase() }.toMutableSet()
        val targetDefaultWallet = existingWallets.firstOrNull { it.id == defaultWalletId } ?: existingWallets.firstOrNull()

        val txsToInsert = ArrayList<TransactionEntity>(preview.rows.size)
        val baseTs = System.currentTimeMillis()
        for ((idx, row) in preview.rows.withIndex()) {
            val resolvedWallet = if (useCsvWallets && row.walletName.isNotBlank()) {
                val key = row.walletName.lowercase()
                walletByName[key] ?: run {
                    val newW = WalletEntity(
                        name = row.walletName,
                        type = "Bank",
                        role = "spending",
                        currency = row.currency,
                        exchangeRateToVnd = CurrencyRegistry.defaultRateToVnd(row.currency),
                        colorHex = 0xFF38BDF8,
                        iconKey = "bank"
                    )
                    val newId = dao.insertWallet(newW)
                    val created = newW.copy(id = newId)
                    walletByName[key] = created
                    created
                }
            } else {
                targetDefaultWallet
            }
            val resolvedWalletId = resolvedWallet?.id ?: defaultWalletId
            val targetCurrency = resolvedWallet?.currency ?: row.currency
            val txAmount = CurrencyRegistry.convertMinor(
                amountMinor = row.amountMinor,
                fromCurrency = row.currency,
                fromRateToVnd = CurrencyRegistry.defaultRateToVnd(row.currency),
                toCurrency = targetCurrency,
                toRateToVnd = resolvedWallet?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(targetCurrency)
            )

            if (row.categoryName.lowercase() !in existingCats) {
                dao.insertCategory(
                    CategoryEntity(
                        name = row.categoryName,
                        type = if (row.type == "income") "income" else "expense",
                        iconKey = if (row.type == "income") "attach_money" else "category",
                        colorHex = if (row.type == "income") 0xFF34D399 else 0xFF94A3B8,
                        isDefault = false
                    )
                )
                existingCats.add(row.categoryName.lowercase())
            }

            val rowTs = runCatching {
                LocalDate.parse(row.dateIso).toEpochDay() * 86_400_000L + (preview.rows.size - idx)
            }.getOrDefault(baseTs - idx)

            txsToInsert.add(
                TransactionEntity(
                    type = row.type,
                    amount = txAmount,
                    currency = targetCurrency,
                    categoryName = row.categoryName,
                    walletId = resolvedWalletId,
                    dateIso = row.dateIso,
                    monthIso = row.dateIso.take(7),
                    timestampMillis = rowTs,
                    note = row.note,
                    tags = row.tags,
                    source = "csv_import"
                )
            )
        }
        if (txsToInsert.isNotEmpty()) {
            dao.insertTransactions(txsToInsert)
            notifyWidgetUpdate()
        }
        txsToInsert.size
    }

    suspend fun exportToCsv(): String = withContext(Dispatchers.IO) {
        val txs = dao.getAllTransactionsOnce()
        val wallets = dao.getWalletsOnce().associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("date,month,type,category,amount,currency,wallet,note,tags")
        for (tx in txs) {
            fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
            val wName = wallets[tx.walletId]?.name ?: "Cash"
            sb.appendLine(
                listOf(
                    tx.dateIso,
                    tx.monthIso,
                    tx.type,
                    esc(tx.categoryName),
                    tx.amount.toString(),
                    tx.currency,
                    esc(wName),
                    esc(tx.note),
                    esc(tx.tags)
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    suspend fun saveTransaction(tx: TransactionEntity) {
        if (tx.id == 0L) dao.insertTransaction(tx) else dao.updateTransaction(tx)
        prefs.setLastWalletId(tx.walletId)
        notifyWidgetUpdate()
    }

    suspend fun saveTransferWithOptionalFee(
        transferTx: TransactionEntity,
        feeAmount: Long,
        feeCategoryName: String
    ) {
        saveTransaction(transferTx)
        if (feeAmount > 0L && transferTx.type == "transfer") {
            dao.insertTransaction(
                TransactionEntity(
                    type = "expense",
                    amount = feeAmount,
                    currency = transferTx.currency,
                    categoryName = feeCategoryName,
                    walletId = transferTx.walletId,
                    dateIso = transferTx.dateIso,
                    monthIso = transferTx.monthIso,
                    timestampMillis = System.currentTimeMillis() + 1L,
                    note = if (transferTx.note.isNotBlank()) "${transferTx.note} fee" else "Transfer fee",
                    source = "manual"
                )
            )
            notifyWidgetUpdate()
        }
    }

    suspend fun deleteTransaction(tx: TransactionEntity) {
        dao.deleteTransaction(tx)
        notifyWidgetUpdate()
    }

    suspend fun saveWallet(wallet: WalletEntity) {
        if (wallet.id == 0L) dao.insertWallet(wallet) else dao.updateWallet(wallet)
        notifyWidgetUpdate()
    }

    suspend fun deleteWallet(wallet: WalletEntity) {
        val remaining = dao.getWalletsOnce().filter { it.id != wallet.id }
        val fallbackId = remaining.firstOrNull()?.id
        if (fallbackId != null) {
            dao.reassignWalletTransactions(wallet.id, fallbackId)
            dao.reassignWalletToWalletTransactions(wallet.id, fallbackId)
            dao.deleteSelfTransfers()
            dao.reassignRecurringWallet(wallet.id, fallbackId)
        }
        dao.deleteWallet(wallet)
        notifyWidgetUpdate()
    }

    suspend fun addCategory(category: CategoryEntity) {
        dao.insertCategory(category)
    }

    suspend fun saveCategory(category: CategoryEntity, oldName: String? = null) = withContext(Dispatchers.IO) {
        if (category.id == 0L) {
            dao.insertCategory(category)
        } else {
            dao.updateCategory(category)
            if (!oldName.isNullOrBlank() && oldName != category.name) {
                dao.renameCategoryInTransactions(oldName, category.name)
                dao.renameCategoryInBudgets(oldName, category.name)
                dao.renameCategoryInRecurring(oldName, category.name)
                dao.getBudgetsOnce().forEach { b ->
                    val excl = b.excludedSet()
                    if (oldName in excl) {
                        val updatedExcl = excl.map { if (it == oldName) category.name else it }.distinct().joinToString(",")
                        dao.updateBudget(b.copy(excludedCategories = updatedExcl))
                    }
                }
            }
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) = withContext(Dispatchers.IO) {
        val fallback = if (category.type == "income") "Other Income" else "Other Expense"
        if (category.name != fallback) {
            dao.renameCategoryInTransactions(category.name, fallback)
            dao.renameCategoryInBudgets(category.name, fallback)
            dao.renameCategoryInRecurring(category.name, fallback)
            dao.getBudgetsOnce().forEach { b ->
                val excl = b.excludedSet()
                if (category.name in excl) {
                    val updatedExcl = excl.filterNot { it == category.name }.joinToString(",")
                    dao.updateBudget(b.copy(excludedCategories = updatedExcl))
                }
            }
        }
        dao.deleteCategory(category)
    }

    suspend fun reconcileWalletBalance(
        wallet: WalletEntity,
        currentBalance: Long,
        targetBalance: Long
    ) = withContext(Dispatchers.IO) {
        val diff = targetBalance - currentBalance
        if (diff == 0L) return@withContext
        val today = LocalDate.now()
        dao.insertTransaction(
            TransactionEntity(
                type = if (diff > 0L) "income" else "expense",
                amount = kotlin.math.abs(diff),
                currency = wallet.currency,
                categoryName = if (diff > 0L) "Other Income" else "Other Expense",
                walletId = wallet.id,
                dateIso = today.toString(),
                monthIso = today.toString().take(7),
                note = BalanceSyncHelper.ADJUSTMENT_NOTE,
                source = BalanceSyncHelper.SOURCE_BALANCE_SYNC
            )
        )
        notifyWidgetUpdate()
    }

    suspend fun saveBudget(budget: BudgetEntity) {
        if (budget.id == 0L) dao.insertBudget(budget) else dao.updateBudget(budget)
    }

    suspend fun deleteBudget(budget: BudgetEntity) = dao.deleteBudget(budget)

    suspend fun saveRecurring(item: RecurringEntity) {
        if (item.id == 0L) dao.insertRecurring(item) else dao.updateRecurring(item)
    }

    suspend fun deleteRecurring(item: RecurringEntity) = dao.deleteRecurring(item)

    suspend fun logRecurringNow(
        item: RecurringEntity,
        actualAmount: Long? = null,
        walletIdOverride: Long? = null,
        updateEstimate: Boolean = false
    ) {
        val today = LocalDate.now()
        val wallets = dao.getWalletsOnce()
        val chosenWalletId = walletIdOverride ?: item.walletId
        val targetWallet = wallets.firstOrNull { it.id == chosenWalletId } ?: wallets.firstOrNull()
        val txAmount = (actualAmount ?: item.amount).coerceAtLeast(0L)
        if (txAmount <= 0L) return
        dao.insertTransaction(
            TransactionEntity(
                type = item.type,
                amount = txAmount,
                currency = targetWallet?.currency ?: "VND",
                categoryName = item.categoryName,
                walletId = targetWallet?.id ?: chosenWalletId,
                dateIso = today.toString(),
                monthIso = today.toString().take(7),
                note = item.note.ifBlank { item.title },
                source = "recurring"
            )
        )
        val next = runCatching { LocalDate.parse(item.nextDueDateIso) }.getOrDefault(today)
        val advanced = when (item.frequency) {
            "daily" -> next.plusDays(1)
            "weekly" -> next.plusWeeks(1)
            "yearly" -> next.plusYears(1)
            else -> next.plusMonths(1)
        }
        val updatedAmount = if (updateEstimate && item.isVariable) txAmount else item.amount
        dao.updateRecurring(
            item.copy(
                amount = updatedAmount,
                walletId = targetWallet?.id ?: item.walletId,
                nextDueDateIso = advanced.toString()
            )
        )
        notifyWidgetUpdate()
    }

    suspend fun processAutoRecurring() = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val active = dao.getActiveRecurringOnce().filter { it.autoLog }
        for (item in active) {
            val due = runCatching { LocalDate.parse(item.nextDueDateIso) }.getOrNull() ?: continue
            if (!due.isAfter(today)) {
                logRecurringNow(item)
            }
        }
    }

    suspend fun saveDebt(debt: DebtEntity) {
        if (debt.id == 0L) dao.insertDebt(debt) else dao.updateDebt(debt)
    }

    suspend fun deleteDebt(debt: DebtEntity) = dao.deleteDebt(debt)

    suspend fun recordDebtPayment(
        debt: DebtEntity,
        payAmount: Long,
        walletId: Long,
        dateIso: String = LocalDate.now().toString(),
        source: String = "manual",
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val remaining = (debt.totalAmount - debt.paidAmount).coerceAtLeast(0L)
        val effectivePay = payAmount.coerceAtMost(remaining)
        if (effectivePay <= 0L) return
        val newPaid = (debt.paidAmount + effectivePay).coerceAtMost(debt.totalAmount)
        val settled = newPaid >= debt.totalAmount
        dao.updateDebt(debt.copy(paidAmount = newPaid, settled = settled))
        val parsedDate = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now())
        val settings = prefs.getSettingsOnce()
        val wallets = dao.getWalletsOnce()
        val targetWallet = wallets.firstOrNull { it.id == walletId } ?: wallets.firstOrNull()
        val targetCurrency = targetWallet?.currency ?: settings.defaultCurrency
        val txAmount = CurrencyRegistry.convertMinor(
            amountMinor = effectivePay,
            fromCurrency = settings.defaultCurrency,
            fromRateToVnd = CurrencyRegistry.defaultRateToVnd(settings.defaultCurrency),
            toCurrency = targetCurrency,
            toRateToVnd = targetWallet?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(targetCurrency)
        )
        dao.insertTransaction(
            TransactionEntity(
                type = if (debt.direction == "owe_me") "income" else "expense",
                amount = txAmount,
                currency = targetCurrency,
                categoryName = if (debt.direction == "owe_me") "Other Income" else "Repayment",
                walletId = targetWallet?.id ?: walletId,
                dateIso = parsedDate.toString(),
                monthIso = parsedDate.toString().take(7),
                timestampMillis = timestampMillis,
                note = "Debt payment: ${debt.personName}",
                source = source
            )
        )
        notifyWidgetUpdate()
    }

    suspend fun saveGoal(goal: SavingsGoalEntity) {
        if (goal.id == 0L) dao.insertGoal(goal) else dao.updateGoal(goal)
    }

    suspend fun deleteGoal(goal: SavingsGoalEntity) = dao.deleteGoal(goal)

    suspend fun contributeToGoal(goal: SavingsGoalEntity, amount: Long) {
        dao.updateGoal(goal.copy(savedAmount = goal.savedAmount + amount))
    }

    suspend fun addOrMergePendingNotification(rawItem: PendingNotificationEntity): CaptureInsertResult = notificationMutex.withLock {
        // Enrich suggested category from the user's own past approved/manual transaction history
        val validCats = dao.getCategoriesOnce().map { it.name }.toSet()
        val memory = MerchantMemoryIndex.build(dao.getAllTransactionsOnce(), validCats)
        val learnedCat = memory.suggest(rawItem.rawTitle, rawItem.detectedType)?.categoryName
            ?: memory.suggest(BankNotificationParser.extractCleanNote(rawItem.rawText), rawItem.detectedType)?.categoryName
        val item = if (!learnedCat.isNullOrBlank()) {
            rawItem.copy(suggestedCategory = learnedCat)
        } else {
            rawItem
        }

        // 1. Exact/near-identical timestamp check across ALL statuses (pending/approved/dismissed)
        // so active-notification sweeps on listener reconnect never resurrect or duplicate an alert.
        val exactSeen = dao.findAnyNotificationInWindow(
            pkg = item.appPackage,
            amount = item.detectedAmount,
            type = item.detectedType,
            fromMillis = item.timestampMillis - 2_000L,
            toMillis = item.timestampMillis + 2_000L
        )
        if (exactSeen != null) return@withLock CaptureInsertResult.DUPLICATE_IGNORED

        // 2. Deduplicate paired pending notifications from the same bank within 2 minutes (e.g. VCB QR receipt + OTT balance alert)
        val windowStart = item.timestampMillis - 120_000L
        val windowEnd = item.timestampMillis + 120_000L
        val existing = dao.findRecentDuplicateNotification(
            pkg = item.appPackage,
            amount = item.detectedAmount,
            type = item.detectedType,
            fromMillis = windowStart,
            toMillis = windowEnd
        )
        if (existing != null) {
            dao.updatePendingNotification(mergeAlertPair(existing, item, keepExistingBank = true))
            return@withLock CaptureInsertResult.MERGED
        }

        // Also skip paired notifications if the first one was already approved or dismissed within 2 minutes
        val recentProcessed = dao.findAnyNotificationInWindow(
            pkg = item.appPackage,
            amount = item.detectedAmount,
            type = item.detectedType,
            fromMillis = windowStart,
            toMillis = windowEnd
        )
        if (recentProcessed != null) return@withLock CaptureInsertResult.DUPLICATE_IGNORED

        // 3. Cross-app overlay deduplication within ±90s (e.g. Google Wallet tap + VCB alert for the same purchase)
        val crossStart = item.timestampMillis - 90_000L
        val crossEnd = item.timestampMillis + 90_000L
        val crossPending = dao.findCrossAppPendingNotification(
            excludePkg = item.appPackage,
            amount = item.detectedAmount,
            type = item.detectedType,
            fromMillis = crossStart,
            toMillis = crossEnd
        )
        if (crossPending != null && shouldMergeCrossApp(crossPending.appPackage, item.appPackage)) {
            val existingIsOverlay = BankNotificationParser.isCardOverlayPackage(crossPending.appPackage)
            val merged = mergeAlertPair(crossPending, item, keepExistingBank = !existingIsOverlay)
            dao.updatePendingNotification(merged)
            return@withLock CaptureInsertResult.MERGED
        }
        val crossProcessed = dao.findCrossAppProcessedNotification(
            excludePkg = item.appPackage,
            amount = item.detectedAmount,
            type = item.detectedType,
            fromMillis = crossStart,
            toMillis = crossEnd
        )
        if (crossProcessed != null && shouldMergeCrossApp(crossProcessed.appPackage, item.appPackage)) {
            return@withLock CaptureInsertResult.DUPLICATE_IGNORED
        }

        val settings = prefs.getSettingsOnce()
        if (settings.autoApproveNotifications) {
            val recentApproved = dao.findRecentApprovedNotification(
                pkg = item.appPackage,
                amount = item.detectedAmount,
                type = item.detectedType,
                fromMillis = windowStart,
                toMillis = windowEnd
            )
            if (recentApproved != null) return@withLock CaptureInsertResult.DUPLICATE_IGNORED

            val wallets = dao.getWalletsOnce()
            val matchedWalletId = matchWalletForBank(
                appLabel = item.appLabel,
                wallets = wallets,
                appPackage = item.appPackage,
                overrides = settings.bankWalletOverrides
            )
            val matchedWallet = wallets.firstOrNull { it.id == matchedWalletId }
            val (txAmount, txCurrency) = resolveAlertAmountForWallet(item, matchedWallet, settings.defaultCurrency)
            val alertDate = Instant.ofEpochMilli(item.timestampMillis)
                .atZone(ZoneId.systemDefault()).toLocalDate()
            val cleanNote = item.rawTitle.ifBlank { "${item.appLabel}: ${item.rawText.take(50)}" }
            dao.insertTransaction(
                TransactionEntity(
                    type = item.detectedType,
                    amount = txAmount,
                    currency = txCurrency,
                    categoryName = item.suggestedCategory,
                    walletId = matchedWalletId,
                    dateIso = alertDate.toString(),
                    monthIso = alertDate.toString().take(7),
                    timestampMillis = item.timestampMillis,
                    note = cleanNote,
                    source = "notification"
                )
            )
            dao.insertPendingNotification(item.copy(status = "approved"))
            notifyWidgetUpdate()
        } else {
            dao.insertPendingNotification(item)
        }
        return@withLock CaptureInsertResult.INSERTED
    }

    private fun shouldMergeCrossApp(pkgA: String, pkgB: String): Boolean {
        val overlayA = BankNotificationParser.isCardOverlayPackage(pkgA)
        val overlayB = BankNotificationParser.isCardOverlayPackage(pkgB)
        return overlayA != overlayB
    }

    private fun isGenericBankTitle(title: String): Boolean {
        if (title.isBlank()) return true
        val low = title.lowercase()
        return low.contains("biến động") ||
            low.contains("bien dong") ||
            low.contains("thông báo vcb") ||
            low.contains("thong bao vcb") ||
            low.contains("google wallet") ||
            low.contains("vietcombank")
    }

    private fun mergeAlertPair(
        existing: PendingNotificationEntity,
        incoming: PendingNotificationEntity,
        keepExistingBank: Boolean
    ): PendingNotificationEntity {
        val bankSide = if (keepExistingBank) existing else incoming
        val otherSide = if (keepExistingBank) incoming else existing
        val betterTitle = when {
            !isGenericBankTitle(otherSide.rawTitle) && isGenericBankTitle(bankSide.rawTitle) -> otherSide.rawTitle
            !isGenericBankTitle(bankSide.rawTitle) -> bankSide.rawTitle
            !isGenericBankTitle(otherSide.rawTitle) -> otherSide.rawTitle
            else -> bankSide.rawTitle.ifBlank { otherSide.rawTitle }
        }
        val betterCategory = when {
            bankSide.suggestedCategory !in setOf("Other Expense", "Other Income", "Incoming transfer") -> bankSide.suggestedCategory
            otherSide.suggestedCategory !in setOf("Other Expense", "Other Income", "Incoming transfer") -> otherSide.suggestedCategory
            else -> bankSide.suggestedCategory
        }
        val bankHasBalance = BankNotificationParser.extractReportedBalance(bankSide.rawText) != null
        val otherHasMerchant = otherSide.rawText.contains("cho ", ignoreCase = true) ||
            otherSide.rawText.contains("tại ", ignoreCase = true) ||
            otherSide.rawText.contains("ND:", ignoreCase = true)
        val betterText = when {
            bankHasBalance -> bankSide.rawText
            otherHasMerchant -> otherSide.rawText
            else -> bankSide.rawText.ifBlank { otherSide.rawText }
        }
        return existing.copy(
            appPackage = bankSide.appPackage,
            appLabel = bankSide.appLabel,
            rawTitle = betterTitle,
            rawText = betterText,
            suggestedCategory = betterCategory
        )
    }

    private fun resolveAlertAmountForWallet(
        item: PendingNotificationEntity,
        wallet: WalletEntity?,
        fallbackCurrency: String
    ): Pair<Long, String> {
        val targetCurrency = wallet?.currency ?: fallbackCurrency
        val alertCurrency = BankNotificationParser.detectCurrencyInText(item.rawText, targetCurrency)
        val converted = CurrencyRegistry.convertMinor(
            amountMinor = item.detectedAmount,
            fromCurrency = alertCurrency,
            fromRateToVnd = CurrencyRegistry.defaultRateToVnd(alertCurrency),
            toCurrency = targetCurrency,
            toRateToVnd = wallet?.exchangeRateToVnd ?: CurrencyRegistry.defaultRateToVnd(targetCurrency)
        )
        return converted to targetCurrency
    }

    suspend fun approvePendingNotification(
        item: PendingNotificationEntity,
        categoryName: String,
        walletId: Long,
        note: String
    ) {
        val alertDate = Instant.ofEpochMilli(item.timestampMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val wallet = dao.getWalletsOnce().firstOrNull { it.id == walletId }
        val settings = prefs.getSettingsOnce()
        val (txAmount, txCurrency) = resolveAlertAmountForWallet(item, wallet, settings.defaultCurrency)
        dao.insertTransaction(
            TransactionEntity(
                type = item.detectedType,
                amount = txAmount,
                currency = txCurrency,
                categoryName = categoryName,
                walletId = walletId,
                dateIso = alertDate.toString(),
                monthIso = alertDate.toString().take(7),
                timestampMillis = item.timestampMillis,
                note = note.ifBlank { item.rawTitle.ifBlank { item.appLabel } },
                source = "notification"
            )
        )
        dao.updatePendingNotification(item.copy(status = "approved"))
        prefs.setLastWalletId(walletId)
        if (!item.appLabel.contains("(Test)", ignoreCase = true)) {
            prefs.setBankWalletOverride(item.appPackage, walletId)
        }
        notifyWidgetUpdate()
    }

    suspend fun approveNotificationAsTransfer(
        item: PendingNotificationEntity,
        fromWalletId: Long,
        toWalletId: Long,
        note: String
    ) {
        if (fromWalletId == toWalletId) return
        val alertDate = Instant.ofEpochMilli(item.timestampMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val fromWallet = dao.getWalletsOnce().firstOrNull { it.id == fromWalletId }
        val settings = prefs.getSettingsOnce()
        val (txAmount, txCurrency) = resolveAlertAmountForWallet(item, fromWallet, settings.defaultCurrency)
        dao.insertTransaction(
            TransactionEntity(
                type = "transfer",
                amount = txAmount,
                currency = txCurrency,
                categoryName = "Transfer",
                walletId = fromWalletId,
                toWalletId = toWalletId,
                dateIso = alertDate.toString(),
                monthIso = alertDate.toString().take(7),
                timestampMillis = item.timestampMillis,
                note = note.ifBlank { item.rawTitle.ifBlank { "Transfer" } },
                source = "notification"
            )
        )
        dao.updatePendingNotification(item.copy(status = "approved"))
        notifyWidgetUpdate()
    }

    suspend fun linkNotificationsAsTransfer(
        outgoing: PendingNotificationEntity,
        incoming: PendingNotificationEntity,
        fromWalletId: Long,
        toWalletId: Long,
        note: String
    ) {
        if (fromWalletId == toWalletId) return
        val alertDate = Instant.ofEpochMilli(outgoing.timestampMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val fromWallet = dao.getWalletsOnce().firstOrNull { it.id == fromWalletId }
        val settings = prefs.getSettingsOnce()
        val (txAmount, txCurrency) = resolveAlertAmountForWallet(outgoing, fromWallet, settings.defaultCurrency)
        dao.insertTransaction(
            TransactionEntity(
                type = "transfer",
                amount = txAmount,
                currency = txCurrency,
                categoryName = "Transfer",
                walletId = fromWalletId,
                toWalletId = toWalletId,
                dateIso = alertDate.toString(),
                monthIso = alertDate.toString().take(7),
                timestampMillis = outgoing.timestampMillis,
                note = note.ifBlank { "${outgoing.appLabel} -> ${incoming.appLabel}" },
                source = "notification"
            )
        )
        dao.updatePendingNotification(outgoing.copy(status = "approved"))
        dao.updatePendingNotification(incoming.copy(status = "approved"))
        notifyWidgetUpdate()
    }

    suspend fun approveNotificationAsDebtPayment(
        item: PendingNotificationEntity,
        debt: DebtEntity,
        walletId: Long
    ) {
        val alertDate = Instant.ofEpochMilli(item.timestampMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        recordDebtPayment(
            debt = debt,
            payAmount = item.detectedAmount,
            walletId = walletId,
            dateIso = alertDate.toString(),
            source = "notification",
            timestampMillis = item.timestampMillis
        )
        dao.updatePendingNotification(item.copy(status = "approved"))
    }

    suspend fun approveNotificationAsBillPayment(
        item: PendingNotificationEntity,
        bill: RecurringEntity,
        walletId: Long
    ) {
        val alertDate = Instant.ofEpochMilli(item.timestampMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val targetWallet = dao.getWalletsOnce().firstOrNull { it.id == walletId }
        val settings = prefs.getSettingsOnce()
        val (txAmount, txCurrency) = resolveAlertAmountForWallet(item, targetWallet, settings.defaultCurrency)
        dao.insertTransaction(
            TransactionEntity(
                type = bill.type,
                amount = txAmount,
                currency = txCurrency,
                categoryName = bill.categoryName,
                walletId = walletId,
                dateIso = alertDate.toString(),
                monthIso = alertDate.toString().take(7),
                timestampMillis = item.timestampMillis,
                note = bill.note.ifBlank { bill.title },
                source = "notification"
            )
        )
        val next = runCatching { LocalDate.parse(bill.nextDueDateIso) }.getOrDefault(alertDate)
        val advanced = when (bill.frequency) {
            "daily" -> next.plusDays(1)
            "weekly" -> next.plusWeeks(1)
            "yearly" -> next.plusYears(1)
            else -> next.plusMonths(1)
        }
        val updatedEstimate = if (bill.isVariable && txAmount > 0L) txAmount else bill.amount
        dao.updateRecurring(bill.copy(amount = updatedEstimate, nextDueDateIso = advanced.toString()))
        dao.updatePendingNotification(item.copy(status = "approved"))
        notifyWidgetUpdate()
    }

    suspend fun restorePendingNotification(item: PendingNotificationEntity) {
        dao.updatePendingNotification(item.copy(status = "pending"))
    }

    suspend fun dismissPendingNotification(item: PendingNotificationEntity) {
        dao.updatePendingNotification(item.copy(status = "dismissed"))
    }

    suspend fun dismissAllPendingNotifications() {
        dao.dismissAllPendingNotifications()
    }

    fun matchWalletForBank(
        appLabel: String,
        wallets: List<WalletEntity>,
        appPackage: String = "",
        overrides: Map<String, Long> = emptyMap()
    ): Long {
        if (wallets.isEmpty()) return 1L
        if (appPackage.isNotBlank()) {
            val overriddenId = overrides[appPackage]
            if (overriddenId != null && wallets.any { it.id == overriddenId }) {
                return overriddenId
            }
        }
        val key = appLabel.lowercase()
        val keywords = when {
            key.contains("vietcombank") || key.contains("vcb") -> listOf("vcb", "vietcombank")
            key.contains("mb") -> listOf("mb")
            key.contains("techcombank") || key.contains("tcb") -> listOf("tcb", "techcombank")
            key.contains("tpbank") || key.contains("tpb") || key.contains("tp bank") -> listOf("tpb", "tpbank", "tp bank")
            key.contains("momo") -> listOf("momo")
            key.contains("zalopay") || key.contains("zalo") -> listOf("zalo")
            key.contains("shopeepay") -> listOf("shopee")
            key.contains("bidv") -> listOf("bidv")
            key.contains("acb") -> listOf("acb")
            key.contains("vpbank") || key.contains("vpb") -> listOf("vpbank", "vpb")
            key.contains("revolut") -> listOf("revolut")
            key.contains("wise") -> listOf("wise")
            key.contains("monzo") -> listOf("monzo")
            key.contains("chase") -> listOf("chase")
            key.contains("citi") -> listOf("citi")
            key.contains("amex") || key.contains("american express") -> listOf("amex", "american express")
            key.contains("paypal") -> listOf("paypal")
            key.contains("dbs") -> listOf("dbs")
            key.contains("ocbc") -> listOf("ocbc")
            key.contains("uob") -> listOf("uob")
            key.contains("grab") -> listOf("grab")
            key.contains("paypay") -> listOf("paypay")
            key.contains("kakao") -> listOf("kakao")
            else -> listOf(key)
        }
        val candidates = wallets.filter { w ->
            val wn = w.name.lowercase()
            keywords.any { kw ->
                if (kw.length <= 2) {
                    Regex("""(?<![a-z])${Regex.escape(kw)}(?![a-z])""").containsMatchIn(wn)
                } else {
                    wn.contains(kw)
                }
            }
        }
        // Prefer active primary spending wallet over reserve/term-savings accounts
        val mainCandidate = candidates.firstOrNull { it.role == "spending" && it.name.lowercase().contains("main") }
            ?: candidates.firstOrNull { it.role == "spending" }
            ?: candidates.firstOrNull { !it.name.contains("/") && it.role != "savings" && it.type != "Savings" }
            ?: candidates.firstOrNull()
        return mainCandidate?.id ?: wallets.firstOrNull { it.role == "spending" }?.id ?: wallets.first().id
    }

    fun notifyWidgetUpdate() {
        runCatching {
            val intent = Intent(context, VeloWidgetProvider::class.java).apply {
                action = VeloWidgetProvider.ACTION_UPDATE_WIDGET
            }
            context.sendBroadcast(intent)
        }
    }

    companion object {
        fun defaultCategories(): List<CategoryEntity> = listOf(
            // Default expense categories
            CategoryEntity(name = "Food & Beverage", type = "expense", iconKey = "restaurant", colorHex = 0xFFF97316, isDefault = true),
            CategoryEntity(name = "Bills & Utilities", type = "expense", iconKey = "bolt", colorHex = 0xFFEAB308, isDefault = true),
            CategoryEntity(name = "Shopping", type = "expense", iconKey = "shopping_bag", colorHex = 0xFFEC4899, isDefault = true),
            CategoryEntity(name = "Entertainment", type = "expense", iconKey = "sports_esports", colorHex = 0xFF8B5CF6, isDefault = true),
            CategoryEntity(name = "Outgoing transfer", type = "expense", iconKey = "send", colorHex = 0xFF6366F1, isDefault = true),
            CategoryEntity(name = "Phone Bill", type = "expense", iconKey = "phone_android", colorHex = 0xFF06B6D4, isDefault = true),
            CategoryEntity(name = "Gifts & Donations", type = "expense", iconKey = "card_giftcard", colorHex = 0xFFF43F5E, isDefault = true),
            CategoryEntity(name = "Transportation", type = "expense", iconKey = "directions_car", colorHex = 0xFF3B82F6, isDefault = true),
            CategoryEntity(name = "Houseware", type = "expense", iconKey = "home", colorHex = 0xFF14B8A6, isDefault = true),
            CategoryEntity(name = "Other Expense", type = "expense", iconKey = "more_horiz", colorHex = 0xFF94A3B8, isDefault = true),
            CategoryEntity(name = "Internet Bill", type = "expense", iconKey = "wifi", colorHex = 0xFF0EA5E9, isDefault = true),
            CategoryEntity(name = "Family", type = "expense", iconKey = "family_restroom", colorHex = 0xFFD946EF, isDefault = true),
            CategoryEntity(name = "Streaming Service", type = "expense", iconKey = "streaming", colorHex = 0xFF22C55E, isDefault = true),
            CategoryEntity(name = "Subscriptions", type = "expense", iconKey = "subscriptions", colorHex = 0xFF60A5FA, isDefault = true),
            CategoryEntity(name = "Personal Care", type = "expense", iconKey = "spa", colorHex = 0xFFF472B6, isDefault = true),
            CategoryEntity(name = "Withdrawal fee", type = "expense", iconKey = "atm", colorHex = 0xFF94A3B8, isDefault = true),
            CategoryEntity(name = "Rentals", type = "expense", iconKey = "apartment", colorHex = 0xFFF59E0B, isDefault = true),
            CategoryEntity(name = "Repayment", type = "expense", iconKey = "credit_score", colorHex = 0xFFEF4444, isDefault = true),
            CategoryEntity(name = "Vehicle Maintenance", type = "expense", iconKey = "build", colorHex = 0xFF64748B, isDefault = true),
            CategoryEntity(name = "Fun Money", type = "expense", iconKey = "celebration", colorHex = 0xFFA855F7, isDefault = true),
            CategoryEntity(name = "Makeup", type = "expense", iconKey = "face", colorHex = 0xFFFB7185, isDefault = true),
            CategoryEntity(name = "Other Utility Bills", type = "expense", iconKey = "receipt_long", colorHex = 0xFF0284C7, isDefault = true),
            CategoryEntity(name = "Personal Items", type = "expense", iconKey = "checkroom", colorHex = 0xFFEC4899, isDefault = true),
            CategoryEntity(name = "Health & Fitness", type = "expense", iconKey = "fitness_center", colorHex = 0xFF10B981, isDefault = true),
            CategoryEntity(name = "Education", type = "expense", iconKey = "school", colorHex = 0xFF38BDF8, isDefault = true),
            CategoryEntity(name = "Travel", type = "expense", iconKey = "flight", colorHex = 0xFF2DD4BF, isDefault = true),

            // Default income categories
            CategoryEntity(name = "Salary", type = "income", iconKey = "payments", colorHex = 0xFF10B981, isDefault = true),
            CategoryEntity(name = "Incoming transfer", type = "income", iconKey = "call_received", colorHex = 0xFF22D3EE, isDefault = true),
            CategoryEntity(name = "Other Income", type = "income", iconKey = "attach_money", colorHex = 0xFF34D399, isDefault = true),
            CategoryEntity(name = "Bonus", type = "income", iconKey = "emoji_events", colorHex = 0xFFFBBF24, isDefault = true),
            CategoryEntity(name = "Investment", type = "income", iconKey = "trending_up", colorHex = 0xFF38BDF8, isDefault = true)
        )
    }
}
