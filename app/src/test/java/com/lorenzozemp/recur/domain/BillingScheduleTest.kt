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

    @Test fun closedFormMatchesReferenceBinarySearchAcrossAllFrequenciesAndEdgeCases() {
        val maxOccurrences = BillingSchedule.MAX_OCCURRENCES

        fun refFirstIndexOnOrAfter(
            date: java.time.LocalDate,
            startDate: java.time.LocalDate,
            frequency: PaymentFrequency,
        ): Int? {
            var low = 0
            var high = maxOccurrences
            while (low < high) {
                val middle = low + (high - low) / 2
                if (frequency.occurrence(startDate, middle) < date) low = middle + 1 else high = middle
            }
            return if (low < maxOccurrences) low else null
        }

        fun refTotal(startDate: java.time.LocalDate, frequency: PaymentFrequency, endDate: java.time.LocalDate?): Int {
            if (endDate == null) return maxOccurrences
            return refFirstIndexOnOrAfter(endDate.plusDays(1), startDate, frequency) ?: maxOccurrences
        }

        fun refNextPayment(
            startDate: java.time.LocalDate,
            frequency: PaymentFrequency,
            today: java.time.LocalDate,
            endDate: java.time.LocalDate?,
        ): java.time.LocalDate? {
            val total = refTotal(startDate, frequency, endDate)
            if (startDate > today) return startDate.takeIf { total > 0 }
            val index = refFirstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: return null
            return if (index < total) frequency.occurrence(startDate, index) else null
        }

        fun refCountThrough(
            startDate: java.time.LocalDate,
            frequency: PaymentFrequency,
            today: java.time.LocalDate,
            endDate: java.time.LocalDate?,
        ): Int {
            if (startDate > today) return 0
            val made = refFirstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: maxOccurrences
            return minOf(made, refTotal(startDate, frequency, endDate))
        }

        fun refCountWindow(
            startDate: java.time.LocalDate,
            frequency: PaymentFrequency,
            from: java.time.LocalDate,
            until: java.time.LocalDate,
            endDate: java.time.LocalDate?,
        ): Int {
            if (startDate >= until) return 0
            val first = refFirstIndexOnOrAfter(from, startDate, frequency) ?: return 0
            val end = minOf(
                refFirstIndexOnOrAfter(until, startDate, frequency) ?: maxOccurrences,
                refTotal(startDate, frequency, endDate),
            )
            return if (first < end) end - first else 0
        }

        val startDates = listOf(
            date(2023, 1, 28),
            date(2023, 1, 29),
            date(2023, 1, 30),
            date(2023, 1, 31),
            date(2024, 1, 31),
            date(2024, 2, 29), // leap day
            date(2024, 3, 31),
            date(2024, 4, 30),
            date(2020, 2, 29),
            date(2099, 2, 28), // approaching 2100 non-leap century year
            date(2000, 1, 1),
        )

        val probeDates = listOf(
            date(2023, 1, 27),
            date(2023, 1, 31),
            date(2023, 2, 27),
            date(2023, 2, 28),
            date(2023, 3, 1),
            date(2024, 2, 28),
            date(2024, 2, 29),
            date(2024, 3, 1),
            date(2024, 3, 30),
            date(2024, 3, 31),
            date(2024, 4, 29),
            date(2024, 4, 30),
            date(2024, 5, 1),
            date(2025, 2, 28),
            date(2028, 2, 28),
            date(2028, 2, 29),
            date(2100, 2, 28),
            date(2100, 3, 1),
        )

        val endDateOffsets: List<java.time.LocalDate?> = listOf(
            null,
            date(2022, 12, 31), // endDate < startDate for most
            date(2024, 2, 28),
            date(2024, 2, 29),
            date(2024, 4, 30),
            date(2025, 2, 28),
        )

        for (freq in PaymentFrequency.entries) {
            for (start in startDates) {
                for (end in endDateOffsets) {
                    val expectedFinal = refTotal(start, freq, end).let {
                        if (it > 0) freq.occurrence(start, it - 1) else null
                    }
                    assertEquals(
                        "finalPaymentDate $freq start=$start end=$end",
                        if (end == null) null else expectedFinal,
                        BillingSchedule.finalPaymentDate(start, freq, end),
                    )
                    for (today in probeDates) {
                        val nextMonthStart = YearMonth.from(today).plusMonths(1).atDay(1)
                        val expectedNext = refNextPayment(start, freq, today, end)
                        val expectedPaid = refCountThrough(start, freq, today, end)
                        val expectedRem = refCountWindow(start, freq, today, nextMonthStart, end)

                        assertEquals("next $freq $start $today $end", expectedNext, BillingSchedule.nextPaymentDate(start, freq, today, end))
                        assertEquals("through $freq $start $today $end", expectedPaid, BillingSchedule.occurrenceCountThrough(start, freq, today, end))
                        assertEquals("count $freq $start $today $end", expectedRem, BillingSchedule.occurrenceCount(start, freq, today, nextMonthStart, end))

                        val facts = BillingSchedule.scheduleFacts(start, freq, today, nextMonthStart, end)
                        assertEquals("facts.next $freq $start $today $end", expectedNext, facts.nextPaymentDate)
                        assertEquals("facts.paid $freq $start $today $end", expectedPaid, facts.paidSoFarCount)
                        assertEquals("facts.rem $freq $start $today $end", expectedRem, facts.remainingMonthCount)
                    }
                }
            }
        }

        // Verify MAX_OCCURRENCES boundary across frequencies.
        val origin = date(2000, 1, 1)
        for (freq in PaymentFrequency.entries) {
            val atLast = freq.occurrence(origin, maxOccurrences - 1)
            val pastLimit = freq.occurrence(origin, maxOccurrences)
            assertEquals(atLast, BillingSchedule.nextPaymentDate(origin, freq, atLast.minusDays(1)))
            assertEquals(null, BillingSchedule.nextPaymentDate(origin, freq, atLast))
            assertEquals(null, BillingSchedule.nextPaymentDate(origin, freq, pastLimit))
            assertEquals(maxOccurrences, BillingSchedule.occurrenceCountThrough(origin, freq, pastLimit))
        }
    }
}
