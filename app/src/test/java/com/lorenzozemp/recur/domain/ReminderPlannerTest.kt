package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.RenewalReminderTiming.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** When reminders are due, worked out from start dates, timings and clock times. */
class ReminderPlannerTest {
    private fun at(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0) =
        LocalDateTime.of(year, month, day, hour, minute)

    @Test fun eachTimingArrivesThatManyDaysBeforeThePayment() {
        val cases = mapOf(
            PaymentDay to at(2026, 10, 8),
            OneDayBefore to at(2026, 10, 7),
            ThreeDaysBefore to at(2026, 10, 5),
            OneWeekBefore to at(2026, 10, 1),
        )
        for ((timing, expected) in cases) {
            val subscription = testSubscription(startDate = date(2025, 3, 8), reminderTiming = timing)
            assertEquals(timing.name, expected, ReminderPlanner.nextDelivery(listOf(subscription), at(2026, 9, 30)))
        }
    }

    @Test fun aSubscriptionWithItsReminderOffIsNeverPlanned() {
        val off = testSubscription(startDate = date(2025, 3, 8), reminderTiming = Off)
        assertNull(ReminderPlanner.nextDelivery(listOf(off), at(2026, 9, 30)))
        assertTrue(ReminderPlanner.dueBetween(listOf(off), at(2026, 1, 1), at(2026, 12, 31)).isEmpty())
    }

    @Test fun theReminderUsesTheSubscriptionsOwnClockTime() {
        val evening = testSubscription(startDate = date(2025, 3, 8), reminderTime = ReminderTime(18, 15))
        assertEquals(at(2026, 10, 8, 18, 15), ReminderPlanner.nextDelivery(listOf(evening), at(2026, 10, 8, 9, 0)))
        // Once today's time has passed, the next one is a month away.
        assertEquals(at(2026, 11, 8, 18, 15), ReminderPlanner.nextDelivery(listOf(evening), at(2026, 10, 8, 18, 15)))
    }

    @Test fun theSoonestReminderAcrossSubscriptionsWins() {
        val later = testSubscription(name = "Later", startDate = date(2025, 3, 18))
        val sooner = testSubscription(name = "Sooner", startDate = date(2025, 3, 8), reminderTiming = OneDayBefore)
        assertEquals(at(2026, 10, 7), ReminderPlanner.nextDelivery(listOf(later, sooner), at(2026, 10, 6, 12, 0)))
    }

    @Test fun monthEndPaymentsKeepTheirAnchorWhenCountingBack() {
        val monthEnd = testSubscription(startDate = date(2024, 1, 31), reminderTiming = OneDayBefore)
        // February's payment is the 29th in a leap year, so its reminder is the 28th.
        assertEquals(at(2024, 2, 28), ReminderPlanner.nextDelivery(listOf(monthEnd), at(2024, 2, 1)))
        assertEquals(at(2024, 3, 30), ReminderPlanner.nextDelivery(listOf(monthEnd), at(2024, 2, 28)))
    }

    @Test fun aFutureStartDateIsRemindedAboutToo() {
        val upcoming = testSubscription(startDate = date(2026, 10, 28), reminderTiming = ThreeDaysBefore)
        assertEquals(at(2026, 10, 25), ReminderPlanner.nextDelivery(listOf(upcoming), at(2026, 10, 6)))
    }

    @Test fun dueBetweenIncludesTheEndAndExcludesTheStart() {
        val spotify = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
        val due = ReminderPlanner.dueBetween(listOf(spotify), at(2026, 9, 8), at(2026, 10, 8))
        assertEquals(listOf(at(2026, 10, 8)), due.map { it.deliverAt })
        assertEquals(date(2026, 10, 8), due.single().paymentDate)
        assertTrue(ReminderPlanner.dueBetween(listOf(spotify), at(2026, 10, 8), at(2026, 10, 8, 23, 0)).isEmpty())
    }

    @Test fun severalRemindersInOneStretchComeBackOldestFirst() {
        val weekly = testSubscription(name = "Gym", frequency = PaymentFrequency.Weekly, startDate = date(2026, 8, 3))
        val monthly = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
        val due = ReminderPlanner.dueBetween(listOf(weekly, monthly), at(2026, 10, 4, 12, 0), at(2026, 10, 12, 12, 0))
        assertEquals(listOf("Gym", "Spotify", "Gym"), due.map { it.name })
        assertEquals(listOf(at(2026, 10, 5), at(2026, 10, 8), at(2026, 10, 12)), due.map { it.deliverAt })
    }
}
