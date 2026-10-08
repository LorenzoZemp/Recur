package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.PaymentFrequency.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/** What the home-screen widgets show for a given day. */
class WidgetSummaryTest {
    private fun summary(subscriptions: List<Subscription>, today: LocalDate, limit: Int = 3) =
        WidgetSummaryBuilder(today, NameOrdering(australia)).summary(subscriptions, limit)

    @Test fun totalCoversTodayThroughMonthEndOnly() {
        val result = summary(
            listOf(
                testSubscription(name = "Today", price = 10.0, startDate = date(2026, 7, 8)),
                testSubscription(name = "Month End", price = 20.0, startDate = date(2026, 7, 31)),
                testSubscription(name = "Already Paid", price = 30.0, startDate = date(2026, 7, 7)),
                testSubscription(name = "Next Month", price = 40.0, startDate = date(2026, 11, 1)),
            ),
            today = date(2026, 10, 8),
        )

        assertEquals(30.0, result.total, 0.0)
        assertEquals(2, result.paymentCount)
    }

    @Test fun repeatedPaymentsInTheMonthEachCount() {
        val result = summary(
            listOf(testSubscription(frequency = Weekly, price = 5.0, startDate = date(2026, 10, 1))),
            today = date(2026, 10, 8),
        )

        // 8, 15, 22 and 29 October.
        assertEquals(4, result.paymentCount)
        assertEquals(20.0, result.total, 0.0)
    }

    @Test fun upcomingCarriesOnPastMonthEndWhenNothingIsLeftThisMonth() {
        val result = summary(
            listOf(testSubscription(name = "Netflix", price = 22.99, startDate = date(2026, 1, 9))),
            today = date(2026, 10, 10),
        )

        assertEquals(0.0, result.total, 0.0)
        assertEquals(0, result.paymentCount)
        assertEquals(date(2026, 11, 9), result.nextPayment?.date)
    }

    @Test fun upcomingIsSoonestFirstThenByNameAndHonoursTheLimit() {
        val result = summary(
            listOf(
                testSubscription(name = "zeta", startDate = date(2026, 10, 12)),
                testSubscription(name = "Alpha", startDate = date(2026, 10, 12)),
                testSubscription(name = "Soonest", startDate = date(2026, 10, 9)),
                testSubscription(name = "Later", startDate = date(2026, 10, 20)),
            ),
            today = date(2026, 10, 8),
            limit = 3,
        )

        assertEquals(listOf("Soonest", "Alpha", "zeta"), result.upcoming.map { it.name })
    }

    @Test fun oneSubscriptionCanFillSeveralUpcomingRows() {
        val result = summary(
            listOf(testSubscription(frequency = Weekly, startDate = date(2026, 10, 8))),
            today = date(2026, 10, 8),
            limit = 3,
        )

        assertEquals(listOf(date(2026, 10, 8), date(2026, 10, 15), date(2026, 10, 22)), result.upcoming.map { it.date })
    }

    @Test fun freeSubscriptionsAreNotPaymentsButTheListIsNotEmpty() {
        val result = summary(
            listOf(testSubscription(name = "Free", price = 0.0, startDate = date(2026, 10, 9))),
            today = date(2026, 10, 8),
        )

        assertTrue(result.hasSubscriptions)
        assertEquals(0, result.paymentCount)
        assertNull(result.nextPayment)
    }

    @Test fun noSubscriptionsAtAll() {
        val result = summary(emptyList(), today = date(2026, 10, 8))

        assertFalse(result.hasSubscriptions)
        assertEquals(0.0, result.total, 0.0)
        assertTrue(result.upcoming.isEmpty())
    }

    @Test fun aDuplicatedRecordIsCountedOnce() {
        val id = UUID.randomUUID()
        val result = summary(
            listOf(
                testSubscription(id = id, price = 10.0, startDate = date(2026, 10, 9)),
                testSubscription(id = id, price = 10.0, startDate = date(2026, 10, 9)),
            ),
            today = date(2026, 10, 8),
        )

        assertEquals(1, result.paymentCount)
        // Three different months, not the same payment listed twice.
        assertEquals(3, result.upcoming.map { it.date }.distinct().size)
    }

    @Test fun relativeDayNamesTodayAndTomorrowOnly() {
        val today = date(2026, 12, 31)

        assertEquals(RelativeDay.Today, RelativeDay.of(today, today))
        assertEquals(RelativeDay.Tomorrow, RelativeDay.of(date(2027, 1, 1), today))
        assertEquals(RelativeDay.Later, RelativeDay.of(date(2027, 1, 2), today))
        assertEquals(RelativeDay.Later, RelativeDay.of(date(2026, 12, 30), today))
    }

    @Test fun fittedKeepsCentsWhenTheyFitAndRoundsWhenTheyDoNot() {
        val money = MoneyFormatter(australia)

        assertEquals("$87.41", money.fitted(87.41, maxCharacters = 6))
        assertEquals("$87", money.fitted(87.41, maxCharacters = 5))
        assertEquals("$88", money.fitted(87.5, maxCharacters = 5))
        assertEquals("$1,552", money.fitted(1552.46, maxCharacters = 7))
    }

    @Test fun nothingToPayAlwaysReadsAsZeroWithoutCents() {
        assertEquals("$0", MoneyFormatter(australia).fitted(0.0, maxCharacters = 20))
    }
}
