package com.velo.spend.data.util

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Immutable
data class BankCaptureLogEntry(
    val id: Long,
    val timestampMillis: Long,
    val appPackage: String,
    val appLabel: String,
    val rawTitle: String,
    val rawText: String,
    val outcome: String, // captured, merged, skipped_promo, skipped_unsettled, skipped_no_amount, skipped_too_small, skipped_disabled
    val detectedAmount: Long = 0L,
    val detectedType: String = "expense"
)

/**
 * Lightweight on-device ring buffer (last 25 entries) recording bank notifications seen by
 * BankNotificationListener, persisted in app-private filesDir so users can diagnose missed alerts.
 */
object BankCaptureLog {

    private const val FILE_NAME = "bank_capture_log.json"
    private const val MAX_ENTRIES = 25

    private val lock = Any()
    private val _entries = MutableStateFlow<List<BankCaptureLogEntry>>(emptyList())
    val entries: StateFlow<List<BankCaptureLogEntry>> = _entries.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            _entries.value = readFromDisk(context.applicationContext)
            loaded = true
        }
    }

    fun record(context: Context, entry: BankCaptureLogEntry) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            if (!loaded) {
                _entries.value = readFromDisk(appCtx)
                loaded = true
            }
            val current = _entries.value
            // Avoid flooding the log when activeNotifications sweep re-sees the exact same notification
            val alreadyLogged = current.any {
                it.appPackage == entry.appPackage &&
                    it.rawText == entry.rawText &&
                    kotlin.math.abs(it.timestampMillis - entry.timestampMillis) <= 3_000L
            }
            if (alreadyLogged) return

            val updated = (listOf(entry) + current).take(MAX_ENTRIES)
            _entries.value = updated
            writeToDisk(appCtx, updated)
        }
    }

    fun clear(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            _entries.value = emptyList()
            loaded = true
            runCatching { File(appCtx.filesDir, FILE_NAME).delete() }
        }
    }

    private fun readFromDisk(context: Context): List<BankCaptureLogEntry> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        val out = ArrayList<BankCaptureLogEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                BankCaptureLogEntry(
                    id = o.optLong("id", i.toLong()),
                    timestampMillis = o.optLong("ts", 0L),
                    appPackage = o.optString("pkg", ""),
                    appLabel = o.optString("label", ""),
                    rawTitle = o.optString("title", ""),
                    rawText = o.optString("text", ""),
                    outcome = o.optString("outcome", "captured"),
                    detectedAmount = o.optLong("amt", 0L),
                    detectedType = o.optString("type", "expense")
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    private fun writeToDisk(context: Context, list: List<BankCaptureLogEntry>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("ts", e.timestampMillis)
                        put("pkg", e.appPackage)
                        put("label", e.appLabel)
                        put("title", e.rawTitle.take(120))
                        put("text", e.rawText.take(400))
                        put("outcome", e.outcome)
                        put("amt", e.detectedAmount)
                        put("type", e.detectedType)
                    }
                )
            }
            File(context.filesDir, FILE_NAME).writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
