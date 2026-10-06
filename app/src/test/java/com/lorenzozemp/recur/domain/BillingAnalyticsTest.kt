package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.PaymentFrequency.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/** Remaining-month totals and the Spending numbers. */
class BillingAnalyticsTest {
    private fun snapshot(subscriptions: List<Subscription>, today: LocalDate) =
        BillingAnalytics(today, NameOrdering(australia)).snapshot(subscriptions)

    @Test fun remainingMonthIncludesTodayMonthEndAndFutureStarts() {
        val summary = snapshot(
            listOf(
                testSubscription(name = "Today", price = 10.0, startDate = date(2026, 7, 16)),
                testSubscription(name = "Month End", price = 20.0, startDate = date(2026, 7, 31)),
                testSubscription(name = "Earlier", price = 30.0, startDate = date(2026, 8, 15)),
                testSubscription(name = "Future Start", price = 40.0, startDate = date(2026, 8, 20)),
            ),
            today = date(2026, 8, 16),
        ).remainingMonth

        assertEquals(date(2026, 8, 31), summary.throughDate)
        assertEquals(70.0, summary.total, 0.0)
        assertEquals(3, summary.paymentCount)
        assertEquals(3, summary.subscriptionCount)
    }

    @Test fun remainingMonthCountsRepeatedPaymentsAndDistinctSubscriptions() {
        val summary = snapshot(
            listOf(
                testSubscription(name = "Weekly", frequency = Weekly, price = 10.0, startDate = date(2026, 8, 4)),
                testSubscription(name = "Monthly", price = 5.0, startDate = date(2026, 8, 20)),
            ),
            today = date(2026, 8, 16),
        ).remainingMonth

        assertEquals(25.0, summary.total, 0.0)
        assertEquals(3, summary.paymentCount)
        assertEquals(2, summary.subscriptionCount)
    }

    @Test fun remainingMonthIgnoresZeroPricesAndDuplicateIdentifiers() {
        val sharedId = UUID.randomUUID()
        val summary = snapshot(
            listOf(
                testSubscription(id = sharedId, name = "First", frequency = Weekly, price = 10.0, startDate = date(2026, 8, 4)),
                testSubscription(id = sharedId, name = "Duplicate", price = 99.0, startDate = date(2026, 8, 20)),
                testSubscription(name = "Free", price = 0.0, startDate = date(2026, 8, 20)),
            ),
            today = date(2026, 8, 16),
        ).remainingMonth

        assertEquals(20.0, summary.total, 0.0)
        assertEquals(2, summary.paymentCount)
        assertEquals(1, summary.subscriptionCount)
    }

    @Test fun remainingMonthIncludesFinalDayAndResetsOnFirstDay() {
        val monthEnd = testSubscription(name = "Month End", frequency = Yearly, price = 15.0, startDate = date(2025, 8, 31))
        val september = testSubscription(name = "September", frequency = Yearly, price = 25.0, startDate = date(2025, 9, 3))

        val august = snapshot(listOf(monthEnd, september), date(2026, 8, 31)).remainingMonth
        assertEquals(15.0, august.total, 0.0)
        assertEquals(1, august.paymentCount)

        val nextMonth = snapshot(listOf(monthEnd, september), date(2026, 9, 1)).remainingMonth
        assertEquals(date(2026, 9, 30), nextMonth.throughDate)
        assertEquals(25.0, nextMonth.total, 0.0)
        assertEquals(1, nextMonth.subscriptionCount)

        val nothingDue = snapshot(listOf(september), date(2026, 8, 31)).remainingMonth
        assertEquals(0.0, nothingDue.total, 0.0)
        assertEquals(0, nothingDue.paymentCount)
        assertEquals(0, nothingDue.subscriptionCount)
    }

    @Test fun normalizedSpendingContributionsAndPaidSoFar() {
        val large = testSubscription(name = "Large", price = 20.0, startDate = date(2024, 1, 31))
        val small = testSubscription(name = "Small", price = 10.0, startDate = date(2024, 1, 1))
        val result = snapshot(listOf(large, small), date(2024, 3, 31))

        assertEquals(30.0, result.normalizedMonthlySpend, 0.0)
        assertEquals(360.0, result.annualizedSpend, 0.0)
        assertEquals(360 / 365.25, result.perDayCost, 0.000_001)
        assertEquals(listOf(large.id, small.id), result.spendingContributions.map { it.subscriptionId })
        assertEquals(listOf(240.0, 120.0), result.spendingContributions.map { it.annualSpend })
        assertEquals(2.0 / 3.0, result.spendingContributions[0].share, 0.000_001)
        assertEquals(60.0, result.paidSoFar(large.id), 0.0)
    }

    /** Shares under 1% get two decimals so they never read as "0%". */
    @Test fun spendingContributionFractionDigits() {
        for ((share, digits) in listOf(0.000001 to 2, 0.0099 to 2, 0.01 to 0, 0.0101 to 0)) {
            val contribution = SpendingContribution(UUID.randomUUID(), "Share", "", 1.0, share)
            assertEquals("share $share", digits, contribution.shareFractionDigits)
        }
    }

    @Test fun fortnightlySpendingUsesFourteenDayPeriods() {
        val subscription = testSubscription(frequency = Fortnightly, price = 14.0, startDate = date(2024, 1, 1))
        val result = snapshot(listOf(subscription), date(2024, 1, 29))

        assertEquals(365.25, result.annualizedSpend, 0.000_001)
        assertEquals(30.4375, result.normalizedMonthlySpend, 0.000_001)
        assertEquals(1.0, result.perDayCost, 0.000_001)
        assertEquals(42.0, result.paidSoFar(subscription.id), 0.0)
    }

    /**
     * Weekly and fortnightly use the average year of 365.25 days, so a price
     * of 10 does not become a round 520 or 260.
     */
    @Test fun annualSpendForEachFrequency() {
        val cases = mapOf(
            Weekly to 521.785_714, Fortnightly to 260.892_857, Monthly to 120.0,
            Quarterly to 40.0, HalfYearly to 20.0, Yearly to 10.0,
        )
        for ((frequency, expectedAnnual) in cases) {
            val result = snapshot(
                listOf(testSubscription(frequency = frequency, price = 10.0, startDate = date(2024, 1, 1))),
                date(2024, 6, 15),
            )
            assertEquals(frequency.name, expectedAnnual, result.spendingContributions.first().annualSpend, 0.000_01)
            assertEquals(frequency.name, expectedAnnual / 12, result.normalizedMonthlySpend, 0.000_01)
        }
    }

    @Test fun emptyZeroPriceAndFutureSubscriptions() {
        val today = date(2024, 6, 15)
        val empty = snapshot(emptyList(), today)
        assertEquals(0.0, empty.annualizedSpend, 0.0)
        assertEquals(0.0, empty.perDayCost, 0.0)
        assertTrue(empty.spendingContributions.isEmpty())

        val zero = testSubscription(price = 0.0, startDate = date(2024, 1, 1))
        val future = testSubscription(price = 50.0, startDate = date(2024, 7, 1))
        val combined = snapshot(listOf(zero, future), today)
        assertEquals(0.0, combined.annualizedSpend, 0.0)
        assertTrue(combined.spendingContributions.isEmpty())
        assertEquals(0.0, combined.paidSoFar(future.id), 0.0)
        assertEquals(listOf(future.id), combined.upcomingContributions.map { it.subscriptionId })
    }

    @Test fun upcomingSubscriptionsAreListedByStartDateWithoutChangingTotals() {
        val paid = testSubscription(name = "Paid", price = 10.0, startDate = date(2024, 1, 1))
        // Starting today means today's payment has been made, so it is paid spend.
        val startsToday = testSubscription(name = "Today", price = 5.0, startDate = date(2024, 6, 15))
        val later = testSubscription(name = "Later", frequency = Yearly, price = 299.0, startDate = date(2024, 8, 1))
        val sooner = testSubscription(name = "Sooner", price = 20.0, startDate = date(2024, 6, 16))
        val free = testSubscription(name = "Free", price = 0.0, startDate = date(2024, 7, 1))

        val result = snapshot(listOf(paid, startsToday, later, sooner, free), date(2024, 6, 15))

        assertEquals(180.0, result.annualizedSpend, 0.0)
        assertEquals(listOf(paid.id, startsToday.id), result.spendingContributions.map { it.subscriptionId })
        assertEquals(listOf(sooner.id, later.id), result.upcomingContributions.map { it.subscriptionId })
        assertEquals(listOf(240.0, 299.0), result.upcomingContributions.map { it.annualSpend })
        assertEquals(listOf(sooner.startDate, later.startDate), result.upcomingContributions.map { it.startDate })
    }

    @Test fun upcomingSubscriptionsStartingTheSameDayUseNameOrdering() {
        val result = snapshot(
            listOf(
                testSubscription(name = "Zulu", startDate = date(2024, 7, 1)),
                testSubscription(name = "Alpha", startDate = date(2024, 7, 1)),
            ),
            date(2024, 6, 15),
        )
        assertEquals(listOf("Alpha", "Zulu"), result.upcomingContributions.map { it.name })
    }

    @Test fun equalAnnualCostsUseNameThenIdentifierOrdering() {
        val start = date(2024, 1, 1)
        val first = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val second = UUID.fromString("00000000-0000-0000-0000-000000000002")
        val third = UUID.fromString("00000000-0000-0000-0000-000000000003")
        val result = snapshot(
            listOf(
                testSubscription(id = third, name = "Alpha", startDate = start),
                testSubscription(id = first, name = "Zulu", startDate = start),
                testSubscription(id = second, name = "Alpha", startDate = start),
            ),
            date(2024, 6, 15),
        )
        assertEquals(listOf("Alpha", "Alpha", "Zulu"), result.spendingContributions.map { it.name })
        assertEquals(listOf(second, third, first), result.spendingContributions.map { it.subscriptionId })
    }

    @Test fun duplicateSubscriptionIdsUnderstateRatherThanDoubleCount() {
        val sharedId = UUID.randomUUID()
        val first = testSubscription(id = sharedId, name = "First", price = 10.0, startDate = date(2024, 1, 31))
        val second = testSubscription(id = sharedId, name = "Second", price = 20.0, startDate = date(2024, 1, 31))
        val result = snapshot(listOf(first, second), date(2024, 3, 31))

        assertEquals(120.0, result.annualizedSpend, 0.0)
        assertEquals(listOf("First"), result.spendingContributions.map { it.name })
        assertEquals(30.0, result.paidSoFar(sharedId), 0.0)
    }

    @Test fun duplicateUpcomingSubscriptionIdsAppearOnce() {
        val sharedId = UUID.randomUUID()
        val result = snapshot(
            listOf(
                testSubscription(id = sharedId, name = "First", startDate = date(2024, 5, 1)),
                testSubscription(id = sharedId, name = "Second", startDate = date(2024, 4, 1)),
            ),
            date(2024, 3, 31),
        )
        assertEquals(listOf("First"), result.upcomingContributions.map { it.name })
        assertTrue(result.spendingContributions.isEmpty())
    }

    @Test fun nextPaidSubscriptionIsTheSoonestByDateAndSkipsFreeOnes() {
        val free = testSubscription(name = "Free", price = 0.0, startDate = date(2024, 6, 16))
        val soon = testSubscription(name = "Soon", startDate = date(2024, 5, 20))
        val later = testSubscription(name = "Later", startDate = date(2024, 5, 28))
        val result = snapshot(listOf(later, free, soon), date(2024, 6, 15))
        assertEquals(soon.id, result.nextPaidSubscriptionId)
        assertEquals(null, snapshot(listOf(free), date(2024, 6, 15)).nextPaidSubscriptionId)
    }
}
