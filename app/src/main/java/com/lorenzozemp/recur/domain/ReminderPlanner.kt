package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** One reminder to show: which subscription, when it should arrive, and the payment it is about. */
data class DueReminder(
    val subscriptionId: UUID,
    val name: String,
    val timing: RenewalReminderTiming,
    val paymentDate: LocalDate,
    val deliverAt: LocalDateTime,
)

/**
 * Works out when reminders are due. Pure, like the billing maths: it is
 * given the subscriptions and the time, and it never touches alarms.
 *
 * Times are wall-clock times with no zone attached. "9:00, one day before
 * the 8th" means 9:00 on the 7th wherever the phone is.
 */
object ReminderPlanner {
    /** The earliest reminder strictly after [after], or null when none is scheduled. */
    fun nextDelivery(subscriptions: List<Subscription>, after: LocalDateTime): LocalDateTime? =
        subscriptions.mapNotNull { upcoming(it, after).firstOrNull()?.deliverAt }.minOrNull()

    /**
     * Reminders whose time fell after [afterExclusive] and no later than
     * [untilInclusive], oldest first. Used when the alarm fires, including
     * late, so nothing in between is skipped or shown twice.
     */
    fun dueBetween(
        subscriptions: List<Subscription>,
        afterExclusive: LocalDateTime,
        untilInclusive: LocalDateTime,
    ): List<DueReminder> {
        if (untilInclusive <= afterExclusive) return emptyList()
        return subscriptions
            .flatMap { subscription ->
                upcoming(subscription, afterExclusive, limit = MAX_CATCH_UP).takeWhile { it.deliverAt <= untilInclusive }
            }
            .sortedWith(compareBy<DueReminder> { it.deliverAt }.thenBy { it.name }.thenBy { it.subscriptionId.toString() })
    }

    /** This subscription's next reminders after [after], soonest first. */
    private fun upcoming(subscription: Subscription, after: LocalDateTime, limit: Int = 2): List<DueReminder> {
        val daysBefore = subscription.reminderTiming.daysBeforePayment ?: return emptyList()
        val time = LocalTime.of(subscription.reminderTime.hour, subscription.reminderTime.minute)
        // A reminder on or after `after`'s date belongs to a payment at least
        // `daysBefore` later. One extra occurrence covers a reminder earlier today.
        val firstPayment = after.toLocalDate().plusDays(daysBefore.toLong())
        return BillingSchedule
            .upcomingOccurrences(subscription.startDate, subscription.frequency, firstPayment, limit + 1, subscription.endDate)
            .map { payment ->
                DueReminder(
                    subscriptionId = subscription.id,
                    name = subscription.name,
                    timing = subscription.reminderTiming,
                    paymentDate = payment,
                    deliverAt = payment.minusDays(daysBefore.toLong()).atTime(time),
                )
            }
            .filter { it.deliverAt > after }
            .take(limit)
    }

    // After a long time switched off, a weekly subscription could owe dozens
    // of reminders. Only the recent ones are worth looking at.
    private const val MAX_CATCH_UP = 8
}
