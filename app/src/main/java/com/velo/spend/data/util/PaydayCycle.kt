package com.velo.spend.data.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class CycleWindow(
    val key: String, // YYYY-MM label of the cycle
    val start: LocalDate,
    val end: LocalDate,
    val nextPayday: LocalDate
)

enum class HolidayCalendar(val code: String) {
    WEEKENDS_ONLY("none"),
    VIETNAM("vn"),
    US("us"),
    UK("uk"),
    SINGAPORE("sg"),
    JAPAN("jp");

    companion object {
        fun fromCode(code: String?): HolidayCalendar {
            val clean = code?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.code == clean } ?: WEEKENDS_ONLY
        }

        fun suggestedForLocale(locale: Locale): HolidayCalendar {
            val country = locale.country.uppercase(Locale.US)
            val lang = locale.language.lowercase(Locale.US)
            return when {
                country == "VN" || (country.isEmpty() && lang == "vi") -> VIETNAM
                country == "US" -> US
                country == "GB" -> UK
                country == "SG" -> SINGAPORE
                country == "JP" || (country.isEmpty() && lang == "ja") -> JAPAN
                else -> WEEKENDS_ONLY
            }
        }
    }
}

/**
 * Supports either standard calendar months (1st..endOfMonth) or Payday-to-Payday cycles
 * (e.g. 25th of each month, shifted back to the nearest prior business day if the 25th falls
 * on a Saturday, Sunday, or public holiday in the chosen [HolidayCalendar]).
 */
object PaydayCycle {

    // Vietnam Lunar New Year (Tet) & Hung Kings holiday windows (2025-2029)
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

    // Singapore variable holidays (CNY, Hari Raya Puasa/Haji, Vesak, Deepavali) 2025-2029
    private val variableSgHolidays: Set<LocalDate> = setOf(
        // 2025
        LocalDate.of(2025, 1, 29), LocalDate.of(2025, 1, 30), LocalDate.of(2025, 3, 31),
        LocalDate.of(2025, 5, 12), LocalDate.of(2025, 6, 7), LocalDate.of(2025, 10, 20),
        // 2026
        LocalDate.of(2026, 2, 17), LocalDate.of(2026, 2, 18), LocalDate.of(2026, 3, 21),
        LocalDate.of(2026, 5, 27), LocalDate.of(2026, 5, 31), LocalDate.of(2026, 6, 1),
        LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 9),
        // 2027
        LocalDate.of(2027, 2, 6), LocalDate.of(2027, 2, 7), LocalDate.of(2027, 2, 8),
        LocalDate.of(2027, 3, 10), LocalDate.of(2027, 5, 17), LocalDate.of(2027, 5, 20),
        LocalDate.of(2027, 10, 28),
        // 2028
        LocalDate.of(2028, 1, 26), LocalDate.of(2028, 1, 27), LocalDate.of(2028, 2, 27),
        LocalDate.of(2028, 2, 28), LocalDate.of(2028, 5, 5), LocalDate.of(2028, 5, 9),
        LocalDate.of(2028, 10, 17),
        // 2029
        LocalDate.of(2029, 2, 13), LocalDate.of(2029, 2, 14), LocalDate.of(2029, 2, 15),
        LocalDate.of(2029, 4, 24), LocalDate.of(2029, 5, 28), LocalDate.of(2029, 11, 5)
    )

    fun isVietnamHoliday(date: LocalDate): Boolean {
        val m = date.monthValue
        val d = date.dayOfMonth
        if ((m == 1 && d == 1) || (m == 4 && d == 30) || (m == 5 && d == 1) || (m == 9 && d == 2)) {
            return true
        }
        return date in variableVnHolidays
    }

    /** Anonymous Gregorian algorithm for Easter Sunday. */
    private fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    private fun observedUsFixed(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.minusDays(1)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> date
    }

    private fun observedNextMonday(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.plusDays(2)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> date
    }

    fun isUsHoliday(date: LocalDate): Boolean {
        val y = date.year
        val fixed = listOf(
            LocalDate.of(y, Month.JANUARY, 1),
            LocalDate.of(y, Month.JUNE, 19),
            LocalDate.of(y, Month.JULY, 4),
            LocalDate.of(y, Month.NOVEMBER, 11),
            LocalDate.of(y, Month.DECEMBER, 25)
        ).map(::observedUsFixed)
        if (date in fixed) return true
        // Next year's Jan 1 observed on Dec 31
        if (date.month == Month.DECEMBER && date.dayOfMonth == 31 &&
            LocalDate.of(y + 1, Month.JANUARY, 1).dayOfWeek == DayOfWeek.SATURDAY
        ) return true

        val floating = listOf(
            LocalDate.of(y, Month.JANUARY, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY)), // MLK
            LocalDate.of(y, Month.FEBRUARY, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY)), // Presidents
            LocalDate.of(y, Month.MAY, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY)), // Memorial
            LocalDate.of(y, Month.SEPTEMBER, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)), // Labor
            LocalDate.of(y, Month.OCTOBER, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY)), // Columbus
            LocalDate.of(y, Month.NOVEMBER, 1).with(TemporalAdjusters.dayOfWeekInMonth(4, DayOfWeek.THURSDAY)) // Thanksgiving
        )
        return date in floating
    }

    fun isUkHoliday(date: LocalDate): Boolean {
        val y = date.year
        val easter = easterSunday(y)
        val xmas = LocalDate.of(y, Month.DECEMBER, 25)
        val boxing = LocalDate.of(y, Month.DECEMBER, 26)
        val xmasObserved = when (xmas.dayOfWeek) {
            DayOfWeek.SATURDAY -> listOf(LocalDate.of(y, 12, 27), LocalDate.of(y, 12, 28))
            DayOfWeek.SUNDAY -> listOf(LocalDate.of(y, 12, 26), LocalDate.of(y, 12, 27))
            DayOfWeek.FRIDAY -> listOf(xmas, LocalDate.of(y, 12, 28))
            else -> listOf(xmas, boxing)
        }
        val holidays = buildSet {
            add(observedNextMonday(LocalDate.of(y, Month.JANUARY, 1)))
            add(easter.minusDays(2)) // Good Friday
            add(easter.plusDays(1)) // Easter Monday
            add(LocalDate.of(y, Month.MAY, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY)))
            add(LocalDate.of(y, Month.MAY, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY)))
            add(LocalDate.of(y, Month.AUGUST, 1).with(TemporalAdjusters.lastInMonth(DayOfWeek.MONDAY)))
            addAll(xmasObserved)
        }
        return date in holidays
    }

    fun isSingaporeHoliday(date: LocalDate): Boolean {
        val y = date.year
        val easter = easterSunday(y)
        val fixed = listOf(
            LocalDate.of(y, Month.JANUARY, 1),
            LocalDate.of(y, Month.MAY, 1),
            LocalDate.of(y, Month.AUGUST, 9),
            LocalDate.of(y, Month.DECEMBER, 25)
        )
        for (f in fixed) {
            if (date == f) return true
            if (f.dayOfWeek == DayOfWeek.SUNDAY && date == f.plusDays(1)) return true
        }
        if (date == easter.minusDays(2)) return true // Good Friday
        return date in variableSgHolidays
    }

    fun isJapanHoliday(date: LocalDate): Boolean {
        val y = date.year
        val baseFixed = listOf(
            LocalDate.of(y, Month.JANUARY, 1), // New Year
            LocalDate.of(y, Month.FEBRUARY, 11), // Foundation Day
            LocalDate.of(y, Month.FEBRUARY, 23), // Emperor's Birthday
            LocalDate.of(y, Month.MARCH, 20), // Vernal Equinox (approx)
            LocalDate.of(y, Month.APRIL, 29), // Showa Day
            LocalDate.of(y, Month.MAY, 3), // Constitution Day
            LocalDate.of(y, Month.MAY, 4), // Greenery Day
            LocalDate.of(y, Month.MAY, 5), // Children's Day
            LocalDate.of(y, Month.AUGUST, 11), // Mountain Day
            LocalDate.of(y, Month.SEPTEMBER, 23), // Autumnal Equinox (approx)
            LocalDate.of(y, Month.NOVEMBER, 3), // Culture Day
            LocalDate.of(y, Month.NOVEMBER, 23) // Labour Thanksgiving
        )
        val floating = listOf(
            LocalDate.of(y, Month.JANUARY, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY)), // Coming of Age
            LocalDate.of(y, Month.JULY, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY)), // Marine Day
            LocalDate.of(y, Month.SEPTEMBER, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY)), // Respect for Aged
            LocalDate.of(y, Month.OCTOBER, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY)) // Sports Day
        )
        val allBase = (baseFixed + floating).toSet()
        if (date in allBase) return true
        // Japan substitute holiday (Furikae Kyujitsu): when a holiday falls on Sunday, next non-holiday weekday is observed
        if (date.dayOfWeek == DayOfWeek.MONDAY && date.minusDays(1) in allBase) return true
        if (date == LocalDate.of(y, Month.MAY, 6) &&
            (LocalDate.of(y, 5, 3).dayOfWeek == DayOfWeek.SUNDAY ||
                LocalDate.of(y, 5, 4).dayOfWeek == DayOfWeek.SUNDAY ||
                LocalDate.of(y, 5, 5).dayOfWeek == DayOfWeek.SUNDAY)
        ) return true
        return false
    }

    fun isPublicHoliday(date: LocalDate, calendar: HolidayCalendar): Boolean = when (calendar) {
        HolidayCalendar.WEEKENDS_ONLY -> false
        HolidayCalendar.VIETNAM -> isVietnamHoliday(date)
        HolidayCalendar.US -> isUsHoliday(date)
        HolidayCalendar.UK -> isUkHoliday(date)
        HolidayCalendar.SINGAPORE -> isSingaporeHoliday(date)
        HolidayCalendar.JAPAN -> isJapanHoliday(date)
    }

    fun isBusinessDay(date: LocalDate, calendar: HolidayCalendar = HolidayCalendar.VIETNAM): Boolean {
        return date.dayOfWeek != DayOfWeek.SATURDAY &&
            date.dayOfWeek != DayOfWeek.SUNDAY &&
            !isPublicHoliday(date, calendar)
    }

    /**
     * Computes the actual payday in a given YearMonth.
     * If shiftBusinessDay is true and the target day lands on Sat/Sun or a public holiday in [calendar],
     * moves backward to the closest preceding business day.
     */
    fun actualPaydayInMonth(
        ym: YearMonth,
        paydayDay: Int,
        shiftBusinessDay: Boolean,
        calendar: HolidayCalendar = HolidayCalendar.VIETNAM
    ): LocalDate {
        var date = ym.atDay(paydayDay.coerceIn(1, ym.lengthOfMonth()))
        if (shiftBusinessDay) {
            var guard = 0
            while (!isBusinessDay(date, calendar) && guard < 12) {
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
        shiftBusinessDay: Boolean,
        calendar: HolidayCalendar = HolidayCalendar.VIETNAM
    ): String {
        val ym = YearMonth.from(date)
        if (!enabled || paydayDay <= 1) return ym.toString()
        val thisMonthPayday = actualPaydayInMonth(ym, paydayDay, shiftBusinessDay, calendar)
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
        shiftBusinessDay: Boolean,
        calendar: HolidayCalendar = HolidayCalendar.VIETNAM
    ): String {
        val parsed = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso.take(7)
        return cycleKeyForDate(parsed, enabled, paydayDay, shiftBusinessDay, calendar)
    }

    /** Returns the inclusive [start, end] window and nextPayday for a given cycle key (YYYY-MM). */
    fun windowForKey(
        cycleKey: String,
        enabled: Boolean,
        paydayDay: Int,
        shiftBusinessDay: Boolean,
        calendar: HolidayCalendar = HolidayCalendar.VIETNAM
    ): CycleWindow {
        val ym = runCatching { YearMonth.parse(cycleKey) }.getOrDefault(YearMonth.now())
        if (!enabled || paydayDay <= 1) {
            val start = ym.atDay(1)
            val end = ym.atEndOfMonth()
            return CycleWindow(ym.toString(), start, end, end.plusDays(1))
        }
        val start = actualPaydayInMonth(ym.minusMonths(1), paydayDay, shiftBusinessDay, calendar)
        val nextPayday = actualPaydayInMonth(ym, paydayDay, shiftBusinessDay, calendar)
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
        locale: Locale = Locale.US,
        calendar: HolidayCalendar = HolidayCalendar.VIETNAM
    ): String {
        val ym = runCatching { YearMonth.parse(cycleKey) }.getOrDefault(YearMonth.now())
        val lang = locale.language.lowercase(Locale.US)
        if (!enabled || paydayDay <= 1) {
            val monthPat = when (lang) {
                "ja", "zh" -> "yyyy年M月"
                "ko" -> "yyyy년 M월"
                else -> "MMMM yyyy"
            }
            return ym.format(DateTimeFormatter.ofPattern(monthPat, locale))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        }
        val w = windowForKey(cycleKey, true, paydayDay, shiftBusinessDay, calendar)
        val pattern = when (lang) {
            "vi", "es" -> "d MMM"
            "ja", "zh" -> "M月d日"
            "ko" -> "M월 d일"
            else -> "MMM d"
        }
        val fmt = DateTimeFormatter.ofPattern(pattern, locale)
        return "${w.start.format(fmt)} – ${w.end.format(fmt)}"
    }
}
