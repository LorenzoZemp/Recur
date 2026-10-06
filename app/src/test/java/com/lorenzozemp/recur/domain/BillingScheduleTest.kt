package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.PaymentFrequency.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** Payment-date arithmetic. */
class BillingScheduleTest {
    @Test fun everyFrequencyAdvancesFromTheFirstOccurrence() {
        val start = date(2024, 1, 15)
        val cases = mapOf(
            Weekly to date(2024, 1, 22),
            Fortnightly to date(2024, 1, 29),
            Monthly to date(2024, 2, 15),
            Quarterly to date(2024, 4, 15),
            HalfYearly to date(2024, 7, 15),
            Yearly to date(2025, 1, 15),
        )
        for ((frequency, expected) in cases) {
            assertEquals(frequency.name, expected, BillingSchedule.nextPaymentDate(start, frequency, date(2024, 1, 16)))
        }
    }

    @Test fun aPaymentFallingTodayAdvancesToTheNextOccurrence() {
        val today = date(2026, 9, 10)
        // Starting a subscription today means today's payment has been made,
        // so the next one is a period out rather than the start date itself.
        assertEquals(date(2026, 10, 10), BillingSchedule.nextPaymentDate(today, Monthly, today))
        // A recurring occurrence landing on today reads the same way.
        assertEquals(date(2026, 10, 10), BillingSchedule.nextPaymentDate(date(2024, 9, 10), Monthly, today))
    }

    @Test fun todaysPaymentStillCountsTowardWhatHasBeenPaid() {
        val start = date(2026, 9, 10)
        assertEquals(0, BillingSchedule.occurrenceCountThrough(start, Monthly, date(2026, 9, 9)))
        assertEquals(1, BillingSchedule.occurrenceCountThrough(start, Monthly, start))
    }

    @Test fun aFutureStartDateIsItsOwnFirstPayment() {
        val start = date(2026, 9, 10)
        assertEquals(start, BillingSchedule.nextPaymentDate(start, Monthly, date(2026, 9, 9)))
    }

    @Test fun endOfMonthAndLeapYearStayAnchored() {
        val start = date(2024, 1, 31)
        assertEquals(date(2024, 2, 29), BillingSchedule.nextPaymentDate(start, Monthly, date(2024, 2, 1)))
        assertEquals(date(2024, 3, 31), BillingSchedule.nextPaymentDate(start, Monthly, date(2024, 3, 1)))
    }

    @Test fun aLeapDayYearlySubscriptionReturnsToTheLeapDay() {
        val start = date(2024, 2, 29)
        assertEquals(date(2025, 2, 28), BillingSchedule.nextPaymentDate(start, Yearly, date(2024, 3, 1)))
        assertEquals(date(2028, 2, 29), BillingSchedule.nextPaymentDate(start, Yearly, date(2027, 3, 1)))
    }

    @Test fun upcomingOccurrencesIsBoundedAndKeepsMonthEndAnchor() {
        val occurrences = BillingSchedule.upcomingOccurrences(date(2024, 1, 31), Monthly, date(2024, 2, 1), limit = 3)
        assertEquals(listOf(date(2024, 2, 29), date(2024, 3, 31), date(2024, 4, 30)), occurrences)
        assertTrue(BillingSchedule.upcomingOccurrences(date(2024, 1, 31), Monthly, date(2024, 2, 1), limit = 0).isEmpty())
    }

    @Test fun historicalScheduleCountsAndWindowsRemainAccurate() {
        val start = date(2000, 1, 31)
        val today = date(2026, 8, 4)
        val august = YearMonth.of(2026, 8)
        val from = august.atDay(1)
        val until = august.plusMonths(1).atDay(1)

        assertEquals(date(2026, 8, 31), BillingSchedule.nextPaymentDate(start, Monthly, today))
        assertEquals(319, BillingSchedule.occurrenceCountThrough(start, Monthly, today))
        assertEquals(1, BillingSchedule.occurrenceCount(start, Monthly, from, until))
        assertEquals(listOf(date(2026, 8, 31)), BillingSchedule.occurrences(start, Monthly, from, until))
    }

    @Test fun anIntervalIncludesItsFirstDayAndExcludesItsLast() {
        val from = date(2024, 1, 1)
        val until = date(2024, 2, 1)
        assertEquals(1, BillingSchedule.occurrenceCount(date(2024, 1, 31), Monthly, from, until))
        assertEquals(1, BillingSchedule.occurrenceCount(date(2024, 1, 1), Monthly, from, until))
        assertEquals(0, BillingSchedule.occurrenceCount(date(2024, 2, 1), Monthly, from, until))
    }
}
