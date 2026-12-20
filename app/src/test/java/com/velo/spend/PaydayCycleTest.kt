package com.velo.spend

import com.velo.spend.data.util.CycleWindow
import com.velo.spend.data.util.HolidayCalendar
import com.velo.spend.data.util.PaydayCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class PaydayCycleTest {

    @Test
    fun standardCalendarMonthMode_ignoresPaydayDay() {
        assertEquals(
            "2026-03",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 1), enabled = false, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-03",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 25), enabled = false, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-03",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 31), enabled = false, paydayDay = 25, shiftBusinessDay = true)
        )

        val window = PaydayCycle.windowForKey("2026-02", enabled = false, paydayDay = 25, shiftBusinessDay = true)
        assertEquals(
            CycleWindow(
                key = "2026-02",
                start = LocalDate.of(2026, 2, 1),
                end = LocalDate.of(2026, 2, 28),
                nextPayday = LocalDate.of(2026, 3, 1)
            ),
            window
        )
        assertEquals(28, PaydayCycle.daysTotalInWindow(window))
    }

    @Test
    fun payday25thNormalBusinessDay_mapsBeforeOnAndAfter() {
        // 2026-03-25 is a Wednesday (normal business day)
        assertEquals(
            LocalDate.of(2026, 3, 25),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 3), paydayDay = 25, shiftBusinessDay = true)
        )

        // Before payday -> current month cycle
        assertEquals(
            "2026-03",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 24), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        // On payday -> next month cycle
        assertEquals(
            "2026-04",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 25), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        // After payday -> next month cycle
        assertEquals(
            "2026-04",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 3, 26), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )

        // Year boundary: 2026-12-25 is a Friday (normal business day)
        assertEquals(
            "2026-12",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 12, 24), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2027-01",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 12, 25), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )

        // ISO helper & malformed fallback
        assertEquals(
            "2026-04",
            PaydayCycle.cycleKeyForIso("2026-03-25", enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-03",
            PaydayCycle.cycleKeyForIso("2026-03-invalid", enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
    }

    @Test
    fun weekendShift_saturdayAndSundayMoveBackToFriday() {
        // 2026-04-25 is Saturday -> shifts to Friday 2026-04-24
        assertEquals(
            LocalDate.of(2026, 4, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 4), paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-04",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 4, 23), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-05",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 4, 24), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )

        // 2026-10-25 is Sunday -> shifts to Friday 2026-10-23
        assertEquals(
            LocalDate.of(2026, 10, 23),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 10), paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-10",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 10, 22), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2026-11",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2026, 10, 23), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )

        // When shiftBusinessDay is disabled, weekend paydays stay on the 25th
        assertEquals(
            LocalDate.of(2026, 4, 25),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 4), paydayDay = 25, shiftBusinessDay = false)
        )
        assertEquals(
            LocalDate.of(2026, 10, 25),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 10), paydayDay = 25, shiftBusinessDay = false)
        )
    }

    @Test
    fun vietnamHolidayShift_tet2025AndTet2028AndFixedHolidays() {
        // Jan 2025 Tet window (Jan 25 - Feb 2):
        // 2025-01-25 (Sat, Tet) shifts to Friday 2025-01-24
        assertTrue(PaydayCycle.isVietnamHoliday(LocalDate.of(2025, 1, 25)))
        assertFalse(PaydayCycle.isBusinessDay(LocalDate.of(2025, 1, 25)))
        assertEquals(
            LocalDate.of(2025, 1, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2025, 1), paydayDay = 25, shiftBusinessDay = true)
        )
        // Multi-day Tet holiday (Mon 2025-01-27) shifts back across Jan 27, 26, 25 to Fri 2025-01-24
        assertEquals(
            LocalDate.of(2025, 1, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2025, 1), paydayDay = 27, shiftBusinessDay = true)
        )

        // Jan 2028 Tet window (Jan 25 - Jan 31):
        // 2028-01-25 is a Tuesday (weekday Tet holiday) -> shifts to Monday 2028-01-24
        assertTrue(PaydayCycle.isVietnamHoliday(LocalDate.of(2028, 1, 25)))
        assertFalse(PaydayCycle.isBusinessDay(LocalDate.of(2028, 1, 25)))
        assertTrue(PaydayCycle.isBusinessDay(LocalDate.of(2028, 1, 24)))
        assertEquals(
            LocalDate.of(2028, 1, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2028, 1), paydayDay = 25, shiftBusinessDay = true)
        )
        assertEquals(
            "2028-02",
            PaydayCycle.cycleKeyForDate(LocalDate.of(2028, 1, 24), enabled = true, paydayDay = 25, shiftBusinessDay = true)
        )

        // Fixed solar holidays: Apr 30 (Reunification Day) + May 1 (Labor Day)
        // 2025-04-30 is Wednesday -> shifts to Tuesday 2025-04-29
        assertTrue(PaydayCycle.isVietnamHoliday(LocalDate.of(2025, 4, 30)))
        assertEquals(
            LocalDate.of(2025, 4, 29),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2025, 4), paydayDay = 30, shiftBusinessDay = true)
        )
    }

    @Test
    fun windowMetrics_totalDaysLeftDayIndexAndElapsedFraction() {
        // 2026-04 payday cycle:
        // start = 2026-03-25 (Wed), nextPayday = 2026-04-24 (Fri, shifted from Sat 25th), end = 2026-04-23
        val window = PaydayCycle.windowForKey("2026-04", enabled = true, paydayDay = 25, shiftBusinessDay = true)
        assertEquals(
            CycleWindow(
                key = "2026-04",
                start = LocalDate.of(2026, 3, 25),
                end = LocalDate.of(2026, 4, 23),
                nextPayday = LocalDate.of(2026, 4, 24)
            ),
            window
        )

        // Mar 25..31 (7 days) + Apr 1..23 (23 days) = 30 days
        assertEquals(30, PaydayCycle.daysTotalInWindow(window))

        // First day of cycle (2026-03-25)
        assertEquals(1, PaydayCycle.dayIndexInWindow(LocalDate.of(2026, 3, 25), window))
        assertEquals(30, PaydayCycle.daysLeftInWindow(LocalDate.of(2026, 3, 25), window))
        assertEquals(1f / 30f, PaydayCycle.cycleElapsedFraction(LocalDate.of(2026, 3, 25), window), 0.0001f)

        // Midpoint of cycle (2026-04-08 is day 15 of 30)
        assertEquals(15, PaydayCycle.dayIndexInWindow(LocalDate.of(2026, 4, 8), window))
        assertEquals(16, PaydayCycle.daysLeftInWindow(LocalDate.of(2026, 4, 8), window))
        assertEquals(0.5f, PaydayCycle.cycleElapsedFraction(LocalDate.of(2026, 4, 8), window), 0.0001f)

        // Final day of cycle (2026-04-23)
        assertEquals(30, PaydayCycle.dayIndexInWindow(LocalDate.of(2026, 4, 23), window))
        assertEquals(1, PaydayCycle.daysLeftInWindow(LocalDate.of(2026, 4, 23), window))
        assertEquals(1.0f, PaydayCycle.cycleElapsedFraction(LocalDate.of(2026, 4, 23), window), 0.0001f)

        // Boundary clamping before start and after end
        assertEquals(1, PaydayCycle.dayIndexInWindow(LocalDate.of(2026, 3, 20), window))
        assertEquals(30, PaydayCycle.dayIndexInWindow(LocalDate.of(2026, 4, 25), window))
        assertEquals(1, PaydayCycle.daysLeftInWindow(LocalDate.of(2026, 4, 25), window))
        assertEquals(1.0f, PaydayCycle.cycleElapsedFraction(LocalDate.of(2026, 4, 25), window), 0.0001f)
    }

    @Test
    fun regionalHolidayCalendars_shiftPaydaysAccurately() {
        // Weekends-only does NOT shift Vietnam Tet (2028-01-25 Tuesday)
        assertEquals(
            LocalDate.of(2028, 1, 25),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2028, 1), 25, true, HolidayCalendar.WEEKENDS_ONLY)
        )
        // US: Christmas 2026-12-25 (Fri) shifts to Thu 2026-12-24
        assertTrue(PaydayCycle.isUsHoliday(LocalDate.of(2026, 12, 25)))
        assertEquals(
            LocalDate.of(2026, 12, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 12), 25, true, HolidayCalendar.US)
        )
        // UK: Boxing Day / Christmas 2026-12-25 (Fri) shifts to Thu 2026-12-24
        assertTrue(PaydayCycle.isUkHoliday(LocalDate.of(2026, 12, 25)))
        assertEquals(
            LocalDate.of(2026, 12, 24),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 12), 25, true, HolidayCalendar.UK)
        )
        // Singapore: National Day 2026-08-09 (Sun) observed Mon 2026-08-10
        assertTrue(PaydayCycle.isSingaporeHoliday(LocalDate.of(2026, 8, 10)))
        assertEquals(
            LocalDate.of(2026, 8, 7),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 8), 10, true, HolidayCalendar.SINGAPORE)
        )
        // Japan: Children's Day 2026-05-05 (Tue) & Greenery Day (Mon) & Constitution Day (Sun) -> shifts to Fri May 1
        assertTrue(PaydayCycle.isJapanHoliday(LocalDate.of(2026, 5, 5)))
        assertEquals(
            LocalDate.of(2026, 5, 1),
            PaydayCycle.actualPaydayInMonth(YearMonth.of(2026, 5), 5, true, HolidayCalendar.JAPAN)
        )

        // Locale suggestion
        assertEquals(HolidayCalendar.VIETNAM, HolidayCalendar.suggestedForLocale(Locale("vi", "VN")))
        assertEquals(HolidayCalendar.US, HolidayCalendar.suggestedForLocale(Locale.US))
        assertEquals(HolidayCalendar.UK, HolidayCalendar.suggestedForLocale(Locale.UK))
        assertEquals(HolidayCalendar.SINGAPORE, HolidayCalendar.suggestedForLocale(Locale("en", "SG")))
        assertEquals(HolidayCalendar.JAPAN, HolidayCalendar.suggestedForLocale(Locale.JAPAN))
        assertEquals(HolidayCalendar.WEEKENDS_ONLY, HolidayCalendar.suggestedForLocale(Locale.GERMANY))
    }
}
