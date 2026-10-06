package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.PaymentFrequency.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

/** The read-only month grid and payments behind the Calendar tab. */
class CalendarBillingTest {
    private fun billing(today: LocalDate, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY) =
        CalendarBilling(today, firstDayOfWeek, Locale.ROOT, NameOrdering(Locale.ROOT))

    private fun CalendarMonthSnapshot.payments() = days.flatMap { it.payments }

    @Test fun startDateIsPaymentOneAndEarlierMonthsAreEmpty() {
        val start = date(2024, 1, 15)
        val subscription = testSubscription(name = "Monthly", startDate = start)
        val billing = billing(today = date(2024, 1, 1))

        assertEquals(0, billing.snapshot(listOf(subscription), YearMonth.of(2023, 12)).paymentCount)
        val payment = billing.snapshot(listOf(subscription), YearMonth.of(2024, 1)).payments().first()
        assertEquals(start, payment.date)
        assertEquals(1, payment.paymentNumber)
    }

    @Test fun everyFrequencyUsesTheBillingScheduleAnchor() {
        val start = date(2024, 1, 15)
        val cases = listOf(
            Triple(Weekly, date(2024, 2, 5), 4),
            Triple(Fortnightly, date(2024, 2, 12), 3),
            Triple(Monthly, date(2024, 2, 15), 2),
            Triple(Quarterly, date(2024, 4, 15), 2),
            Triple(HalfYearly, date(2024, 7, 15), 2),
            Triple(Yearly, date(2025, 1, 15), 2),
        )
        for ((frequency, expectedDate, expectedNumber) in cases) {
            val payment = billing(today = start)
                .snapshot(listOf(testSubscription(frequency = frequency, startDate = start)), YearMonth.from(expectedDate))
                .payments().first()
            assertEquals(frequency.name, expectedDate, payment.date)
            assertEquals(frequency.name, expectedNumber, payment.paymentNumber)
        }
    }

    @Test fun weeklySubscriptionsIncludeEveryPaymentInTheDisplayedMonth() {
        val start = date(2024, 8, 1)
        val snapshot = billing(today = start).snapshot(
            listOf(testSubscription(frequency = Weekly, price = 10.0, startDate = start)), YearMonth.of(2024, 8),
        )
        assertEquals(5, snapshot.paymentCount)
        assertEquals(50.0, snapshot.total, 0.0)
        assertEquals(5, snapshot.days.count { it.payments.isNotEmpty() })
        assertEquals(listOf(1, 2, 3, 4, 5), snapshot.payments().map { it.paymentNumber })
    }

    @Test fun aPaymentOnTheFirstOfNextMonthIsNotShownThisMonth() {
        val snapshot = billing(today = date(2024, 2, 1)).snapshot(
            listOf(
                testSubscription(name = "Ending", startDate = date(2024, 1, 31)),
                testSubscription(name = "Starting", startDate = date(2024, 2, 1)),
            ),
            YearMonth.of(2024, 1),
        )
        assertEquals(listOf("Ending"), snapshot.payments().map { it.name })
    }

    @Test fun gridSizesRespectTheFirstDayOfTheWeek() {
        val sunday = billing(today = date(2026, 2, 1), firstDayOfWeek = DayOfWeek.SUNDAY)
        assertEquals(28, sunday.snapshot(emptyList(), YearMonth.of(2026, 2)).days.size)
        assertEquals(42, sunday.snapshot(emptyList(), YearMonth.of(2021, 5)).days.size)
        val monday = billing(today = date(2021, 9, 1), firstDayOfWeek = DayOfWeek.MONDAY)
        assertEquals(35, monday.snapshot(emptyList(), YearMonth.of(2021, 9)).days.size)
    }

    @Test fun weekdaySymbolsStartOnTheFirstDayOfTheWeek() {
        val snapshot = CalendarBilling(date(2024, 1, 1), DayOfWeek.MONDAY, Locale.ENGLISH, NameOrdering(Locale.ENGLISH))
            .snapshot(emptyList(), YearMonth.of(2024, 1))
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), snapshot.weekdaySymbols)
    }

    @Test fun onlyDaysInTheDisplayedMonthCarryPayments() {
        // 29 July 2024 is a Monday, so it leads the August grid as a dimmed cell.
        val snapshot = billing(today = date(2024, 8, 1)).snapshot(
            listOf(testSubscription(frequency = Weekly, startDate = date(2024, 7, 29))), YearMonth.of(2024, 8),
        )
        val leading = snapshot.days.first()
        assertEquals(date(2024, 7, 29), leading.date)
        assertFalse(leading.isInDisplayedMonth)
        assertTrue(leading.payments.isEmpty())
        assertEquals(4, snapshot.paymentCount)
    }

    @Test fun duplicateIdentifiersKeepTheFirstRecordAndFreeRecordsAreExcluded() {
        val sharedId = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val snapshot = billing(today = date(2024, 8, 1)).snapshot(
            listOf(
                testSubscription(id = sharedId, name = "First", frequency = Weekly, price = 10.0, startDate = date(2024, 8, 1)),
                testSubscription(id = sharedId, name = "Duplicate", price = 99.0, startDate = date(2024, 8, 20)),
                testSubscription(name = "Free", price = 0.0, startDate = date(2024, 8, 1)),
            ),
            YearMonth.of(2024, 8),
        )
        assertTrue(snapshot.hasPaidSubscriptions)
        assertEquals(5, snapshot.paymentCount)
        assertEquals(50.0, snapshot.total, 0.0)
        assertTrue(snapshot.payments().all { it.name == "First" })
    }

    @Test fun aFreeFirstDuplicateDoesNotRevealTheLaterPaidRecord() {
        val sharedId = UUID.fromString("00000000-0000-0000-0000-000000000002")
        val snapshot = billing(today = date(2024, 8, 1)).snapshot(
            listOf(
                testSubscription(id = sharedId, name = "Free", price = 0.0, startDate = date(2024, 8, 1)),
                testSubscription(id = sharedId, name = "Paid", price = 99.0, startDate = date(2024, 8, 1)),
            ),
            YearMonth.of(2024, 8),
        )
        assertFalse(snapshot.hasPaidSubscriptions)
        assertEquals(0, snapshot.paymentCount)
    }

    @Test fun todayIsPaidAndLaterOccurrencesAreUpcoming() {
        val snapshot = billing(today = date(2024, 8, 15)).snapshot(
            listOf(testSubscription(frequency = Weekly, startDate = date(2024, 8, 1))), YearMonth.of(2024, 8),
        )
        val payments = snapshot.payments()
        assertEquals(5, payments.size)
        assertTrue(payments.take(3).all { it.isPaid })
        assertTrue(payments.takeLast(2).none { it.isPaid })
        // The 15th is today and paid, so the next payment day is still today.
        assertEquals(date(2024, 8, 15), snapshot.nextPaymentDay?.date)
    }

    @Test fun nextPaymentDayIsNullOnceTheMonthIsFullyPaid() {
        val snapshot = billing(today = date(2024, 8, 20)).snapshot(
            listOf(testSubscription(startDate = date(2024, 8, 5))), YearMonth.of(2024, 8),
        )
        assertEquals(null, snapshot.nextPaymentDay)
    }

    @Test fun sameDayRowsSortByNameIgnoringCaseThenIdentifier() {
        val today = date(2024, 8, 10)
        val firstId = UUID.fromString("00000000-0000-0000-0000-000000000010")
        val secondId = UUID.fromString("00000000-0000-0000-0000-000000000011")
        val snapshot = billing(today).snapshot(
            listOf(
                testSubscription(name = "Zeta", startDate = today),
                testSubscription(id = secondId, name = "alpha", startDate = today),
                testSubscription(id = firstId, name = "Alpha", startDate = today),
            ),
            YearMonth.of(2024, 8),
        )
        assertEquals(listOf("Alpha", "alpha", "Zeta"), snapshot.payments().map { it.name })
        assertEquals(listOf(firstId, secondId), snapshot.payments().map { it.subscriptionId }.take(2))
    }
}
