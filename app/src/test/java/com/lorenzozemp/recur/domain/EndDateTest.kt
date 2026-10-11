package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.PaymentFrequency.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale

/** A payment with an end date stops there, on every screen that counts payments. */
class EndDateTest {
    private val names = NameOrdering(australia)

    /** Monthly on the 8th from March 2026, ending part-way through September: seven payments, the last on 8 Sep. */
    private val loan = testSubscription(name = "Loan", price = 100.0, startDate = date(2026, 3, 8), endDate = date(2026, 9, 20))

    @Test fun aPaymentOnTheEndDateStillHappensAndTheNextDoesNot() {
        val start = date(2026, 3, 8)
        val onPaymentDay = date(2026, 9, 8)
        assertEquals(onPaymentDay, BillingSchedule.nextPaymentDate(start, Monthly, date(2026, 9, 7), onPaymentDay))
        assertNull(BillingSchedule.nextPaymentDate(start, Monthly, date(2026, 9, 7), date(2026, 9, 7)))
        assertEquals(onPaymentDay, BillingSchedule.finalPaymentDate(start, Monthly, onPaymentDay))
    }

    @Test fun anEndDateBetweenPaymentsEndsOnTheOneBefore() {
        assertEquals(date(2026, 9, 8), loan.finalPaymentDate)
        assertEquals(date(2026, 9, 8), loan.nextPaymentDate(date(2026, 8, 31)))
        // The final payment is made on the day itself, so from then it has ended.
        assertFalse(loan.hasEnded(date(2026, 9, 7)))
        assertTrue(loan.hasEnded(date(2026, 9, 8)))
        assertNull(loan.nextPaymentDate(date(2027, 1, 1)))
    }

    @Test fun noEndDateMeansNoFinalPayment() {
        val open = testSubscription(startDate = date(2026, 3, 8))
        assertNull(open.finalPaymentDate)
        assertFalse(open.hasEnded(date(2040, 1, 1)))
    }

    @Test fun countsAndListsStopAtTheEndDate() {
        val start = loan.startDate
        val end = loan.endDate
        assertEquals(7, BillingSchedule.occurrenceCountThrough(start, Monthly, date(2030, 1, 1), end))
        assertEquals(6, BillingSchedule.occurrenceCountThrough(start, Monthly, date(2026, 8, 31), end))
        assertEquals(
            listOf(date(2026, 8, 8), date(2026, 9, 8)),
            BillingSchedule.occurrences(start, Monthly, date(2026, 8, 1), date(2027, 1, 1), end),
        )
        assertEquals(0, BillingSchedule.occurrenceCount(start, Monthly, date(2026, 10, 1), date(2026, 11, 1), end))
        assertEquals(
            listOf(date(2026, 9, 8)),
            BillingSchedule.upcomingOccurrences(start, Monthly, date(2026, 8, 9), limit = 5, endDate = end),
        )
        assertTrue(BillingSchedule.upcomingOccurrences(start, Monthly, date(2026, 9, 9), limit = 5, endDate = end).isEmpty())
    }

    @Test fun spendingDropsAnEndedPaymentButKeepsWhatWasPaid() {
        val netflix = testSubscription(name = "Netflix", price = 20.0, startDate = date(2026, 1, 5))

        val during = BillingAnalytics(date(2026, 9, 6), names).snapshot(listOf(loan, netflix))
        assertEquals(1440.0, during.annualizedSpend, 0.0)
        assertEquals(loan.id, during.nextPaidSubscriptionId)

        val after = BillingAnalytics(date(2026, 10, 1), names).snapshot(listOf(loan, netflix))
        assertEquals(240.0, after.annualizedSpend, 0.0)
        assertEquals(listOf(netflix.id), after.spendingContributions.map { it.subscriptionId })
        assertEquals(700.0, after.paidSoFar(loan.id), 0.0)
        assertEquals(netflix.id, after.nextPaidSubscriptionId)
        assertEquals(20.0, after.remainingMonth.total, 0.0)
    }

    @Test fun theCalendarShowsNothingAfterTheFinalPayment() {
        val billing = CalendarBilling(date(2026, 8, 31), DayOfWeek.MONDAY, Locale.ROOT, NameOrdering(Locale.ROOT))
        assertEquals(1, billing.snapshot(listOf(loan), YearMonth.of(2026, 9)).paymentCount)
        assertEquals(0, billing.snapshot(listOf(loan), YearMonth.of(2026, 10)).paymentCount)
    }

    @Test fun widgetsStopListingItOnceItHasEnded() {
        val before = WidgetSummaryBuilder(date(2026, 8, 31), names).summary(listOf(loan), upcomingLimit = 3)
        assertEquals(listOf(date(2026, 9, 8)), before.upcoming.map { it.date })

        val after = WidgetSummaryBuilder(date(2026, 9, 9), names).summary(listOf(loan), upcomingLimit = 3)
        assertTrue(after.upcoming.isEmpty())
        assertEquals(0.0, after.total, 0.0)
        // Still not the "nothing added" state: the payment exists, it just has nothing left.
        assertTrue(after.hasSubscriptions)
    }

    @Test fun noReminderIsPlannedPastTheFinalPayment() {
        assertEquals(
            LocalDateTime.of(2026, 9, 8, 9, 0),
            ReminderPlanner.nextDelivery(listOf(loan), LocalDateTime.of(2026, 8, 8, 9, 0)),
        )
        assertNull(ReminderPlanner.nextDelivery(listOf(loan), LocalDateTime.of(2026, 9, 8, 9, 0)))
    }

    @Test fun sortingByNextPaymentPutsEndedPaymentsLast() {
        val soon = testSubscription(name = "Soon", startDate = date(2026, 1, 12))
        val later = testSubscription(name = "Later", startDate = date(2026, 1, 25))
        val order = SubscriptionSortOrder.NextPayment.comparator(date(2026, 10, 10), names)
        assertEquals(listOf("Soon", "Later", "Loan"), listOf(loan, later, soon).sortedWith(order).map { it.name })
    }

    @Test fun theEditorRejectsAnEndBeforeTheStartAndKeepsAValidOne() {
        val draft = SubscriptionDraft(name = "Loan", priceText = "100", startDate = date(2026, 3, 8))
        assertNull(draft.validation(Locale.US).endDateError)
        assertNull(draft.copy(endDate = date(2026, 3, 8)).validation(Locale.US).endDateError)
        assertEquals(
            SubscriptionDraftError.EndBeforeStart,
            draft.copy(endDate = date(2026, 3, 7)).validation(Locale.US).endDateError,
        )
        assertNull(draft.copy(endDate = date(2026, 3, 7)).validated(Locale.US))
        assertEquals(date(2026, 9, 20), draft.copy(endDate = date(2026, 9, 20)).validated(Locale.US)?.endDate)
        assertEquals(loan.endDate, SubscriptionDraft.from(loan, Locale.US).endDate)
    }
}
