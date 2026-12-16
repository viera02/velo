package com.velo.spend.data.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class CycleWindow(
    val key: String, // YYYY-MM label of the cycle
    val start: LocalDate,
    val end: LocalDate,
    val nextPayday: LocalDate
)

/**
 * Supports either standard calendar months (1st..endOfMonth) or Payday-to-Payday cycles
 * (e.g. 25th of each month, shifted back to the nearest prior business day if the 25th falls
 * on a Saturday, Sunday, or Vietnam public holiday).
 */
object PaydayCycle {

    // Vietnam Lunar New Year (Tet) & Hung Kings holiday windows (2025-2029)
    // plus fixed solar holidays checked below.
    private val variableVnHolidays: Set<LocalDate> = setOf(
        // 2025 Tet (Jan 25 - Feb 2) & Hung Kings (Apr 7)
        LocalDate.of(2025, 1, 25), LocalDate.of(2025, 1, 26), LocalDate.of(2025, 1, 27),
        LocalDate.of(2025, 1, 28), LocalDate.of(2025, 1, 29), LocalDate.of(2025, 1, 30),
        LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 1), LocalDate.of(2025, 2, 2),
        LocalDate.of(2025, 4, 7),
        // 2026 Tet (Feb 16 - Feb 22) & Hung Kings (Apr 26 -> observed Apr 27)
        LocalDate.of(2026, 2, 16), LocalDate.of(2026, 2, 17), LocalDate.of(2026, 2, 18),
        LocalDate.of(2026, 2, 19), LocalDate.of(2026, 2, 20), LocalDate.of(2026, 2, 21),
        LocalDate.of(2026, 2, 22), LocalDate.of(2026, 4, 26), LocalDate.of(2026, 4, 27),
        // 2027 Tet (Feb 5 - Feb 11) & Hung Kings (Apr 16)
        LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 6), LocalDate.of(2027, 2, 7),
        LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 9), LocalDate.of(2027, 2, 10),
        LocalDate.of(2027, 2, 11), LocalDate.of(2027, 4, 16),
        // 2028 Tet (Jan 25 - Jan 31) & Hung Kings (Apr 4)
        LocalDate.of(2028, 1, 25), LocalDate.of(2028, 1, 26), LocalDate.of(2028, 1, 27),
        LocalDate.of(2028, 1, 28), LocalDate.of(2028, 1, 29), LocalDate.of(2028, 1, 30),
        LocalDate.of(2028, 1, 31), LocalDate.of(2028, 4, 4),
        // 2029 Tet (Feb 12 - Feb 18) & Hung Kings (Apr 23)
        LocalDate.of(2029, 2, 12), LocalDate.of(2029, 2, 13), LocalDate.of(2029, 2, 14),
        LocalDate.of(2029, 2, 15), LocalDate.of(2029, 2, 16), LocalDate.of(2029, 2, 17),
        LocalDate.of(2029, 2, 18), LocalDate.of(2029, 4, 23)
    )

    fun isVietnamHoliday(date: LocalDate): Boolean {
        val m = date.monthValue
        val d = date.dayOfMonth
        if ((m == 1 && d == 1) || (m == 4 && d == 30) || (m == 5 && d == 1) || (m == 9 && d == 2)) {
            return true
        }
        return date in variableVnHolidays
    }

    fun isBusinessDay(date: LocalDate): Boolean {
        return date.dayOfWeek != DayOfWeek.SATURDAY &&
            date.dayOfWeek != DayOfWeek.SUNDAY &&
            !isVietnamHoliday(date)
    }

    /**
     * Computes the actual payday in a given YearMonth.
     * If shiftBusinessDay is true and the target day lands on Sat/Sun/VN holiday,
     * moves backward to the closest preceding business day.
     */
    fun actualPaydayInMonth(ym: YearMonth, paydayDay: Int, shiftBusinessDay: Boolean): LocalDate {
        var date = ym.atDay(paydayDay.coerceIn(1, ym.lengthOfMonth()))
        if (shiftBusinessDay) {
            var guard = 0
            while (!isBusinessDay(date) && guard < 12) {
                date = date.minusDays(1)
                guard++
            }
        }
        return date
    }

    /**
     * Maps any calendar date to its canonical cycle key (YYYY-MM).
     * When paydayCycleEnabled = true (e.g. payday 25th):
     * - Nov 25..Dec 24 maps to "2026-12" (the paycheck received Nov 25 funds December's cycle).
     * - Dec 25..Jan 24 maps to "2027-01".
     */
    fun cycleKeyForDate(
        date: LocalDate,
        enabled: Boolean,
        paydayDay: Int,
        shiftBusinessDay: Boolean
    ): String {
        val ym = YearMonth.from(date)
        if (!enabled || paydayDay <= 1) return ym.toString()
        val thisMonthPayday = actualPaydayInMonth(ym, paydayDay, shiftBusinessDay)
        return if (!date.isBefore(thisMonthPayday)) {
            ym.plusMonths(1).toString()
        } else {
            ym.toString()
        }
    }

    fun cycleKeyForIso(
        dateIso: String,
        enabled: Boolean,
        paydayDay: Int,
        shiftBusinessDay: Boolean
    ): String {
        val parsed = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso.take(7)
        return cycleKeyForDate(parsed, enabled, paydayDay, shiftBusinessDay)
    }

    /** Returns the inclusive [start, end] window and nextPayday for a given cycle key (YYYY-MM). */
    fun windowForKey(
        cycleKey: String,
        enabled: Boolean,
        paydayDay: Int,
        shiftBusinessDay: Boolean
    ): CycleWindow {
        val ym = runCatching { YearMonth.parse(cycleKey) }.getOrDefault(YearMonth.now())
        if (!enabled || paydayDay <= 1) {
            val start = ym.atDay(1)
            val end = ym.atEndOfMonth()
            return CycleWindow(ym.toString(), start, end, end.plusDays(1))
        }
        val start = actualPaydayInMonth(ym.minusMonths(1), paydayDay, shiftBusinessDay)
        val nextPayday = actualPaydayInMonth(ym, paydayDay, shiftBusinessDay)
        return CycleWindow(
            key = ym.toString(),
            start = start,
            end = nextPayday.minusDays(1),
            nextPayday = nextPayday
        )
    }

    fun daysLeftInWindow(today: LocalDate, window: CycleWindow): Int {
        return (ChronoUnit.DAYS.between(today, window.end).toInt() + 1).coerceAtLeast(1)
    }

    fun daysTotalInWindow(window: CycleWindow): Int {
        return (ChronoUnit.DAYS.between(window.start, window.end).toInt() + 1).coerceAtLeast(1)
    }

    fun dayIndexInWindow(today: LocalDate, window: CycleWindow): Int {
        val total = daysTotalInWindow(window)
        val elapsed = ChronoUnit.DAYS.between(window.start, today).toInt() + 1
        return elapsed.coerceIn(1, total)
    }

    fun cycleElapsedFraction(today: LocalDate, window: CycleWindow): Float {
        val total = daysTotalInWindow(window)
        return (dayIndexInWindow(today, window).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun formatCycleTitle(
        cycleKey: String,
        enabled: Boolean,
        paydayDay: Int,
        shiftBusinessDay: Boolean,
        locale: Locale = Locale.US
    ): String {
        val ym = runCatching { YearMonth.parse(cycleKey) }.getOrDefault(YearMonth.now())
        if (!enabled || paydayDay <= 1) {
            return ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        }
        val w = windowForKey(cycleKey, true, paydayDay, shiftBusinessDay)
        val pattern = if (locale.language.equals("vi", ignoreCase = true)) "d MMM" else "MMM d"
        val fmt = DateTimeFormatter.ofPattern(pattern, locale)
        return "${w.start.format(fmt)} – ${w.end.format(fmt)}"
    }
}
