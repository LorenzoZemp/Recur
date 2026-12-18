package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** One reminder to show: which subscription, when it should arrive, and the payment it is about. */
data class DueReminder(
    val subscriptionId: UUID,
    val name: String,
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
    fun nextDelivery(subscriptions: List<Subscription>, after: LocalDateTime): LocalDateTime? {
        var earliest: LocalDateTime? = null
        val afterDate = after.toLocalDate()
        for (subscription in subscriptions) {
            val candidate = nextDeliveryFor(subscription, after, afterDate) ?: continue
            if (earliest == null || candidate < earliest) earliest = candidate
        }
        return earliest
    }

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
        val afterDate = afterExclusive.toLocalDate()
        val result = ArrayList<DueReminder>()
        for (subscription in subscriptions) {
            val daysBefore = subscription.reminderTiming.daysBeforePayment ?: continue
            val time = LocalTime.of(subscription.reminderTime.hour, subscription.reminderTime.minute)
            val firstPayment = afterDate.plusDays(daysBefore.toLong())
            var added = 0
            BillingSchedule.forEachUpcomingOccurrence(
                subscription.startDate,
                subscription.frequency,
                onOrAfter = firstPayment,
                limit = MAX_CATCH_UP + 1,
                endDate = subscription.endDate,
            ) { payment ->
                val deliverAt = payment.minusDays(daysBefore.toLong()).atTime(time)
                if (deliverAt > untilInclusive) return@forEachUpcomingOccurrence
                if (deliverAt > afterExclusive && added < MAX_CATCH_UP) {
                    result += DueReminder(
                        subscriptionId = subscription.id,
                        name = subscription.name,
                        paymentDate = payment,
                        deliverAt = deliverAt,
                    )
                    added++
                }
            }
        }
        if (result.size > 1) {
            result.sortWith(
                compareBy<DueReminder> { it.deliverAt }
                    .thenBy { it.name }
                    .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }
            )
        }
        return result
    }

    private fun nextDeliveryFor(
        subscription: Subscription,
        after: LocalDateTime,
        afterDate: LocalDate,
    ): LocalDateTime? {
        val daysBefore = subscription.reminderTiming.daysBeforePayment ?: return null
        val time = LocalTime.of(subscription.reminderTime.hour, subscription.reminderTime.minute)
        // A reminder on or after `after`'s date belongs to a payment at least
        // `daysBefore` later. Checking at most 2 occurrences covers a reminder earlier today.
        val firstPayment = afterDate.plusDays(daysBefore.toLong())
        BillingSchedule.forEachUpcomingOccurrence(
            subscription.startDate,
            subscription.frequency,
            onOrAfter = firstPayment,
            limit = 2,
            endDate = subscription.endDate,
        ) { payment ->
            val deliverAt = payment.minusDays(daysBefore.toLong()).atTime(time)
            if (deliverAt > after) return deliverAt
        }
        return null
    }

    // After a long time switched off, a weekly subscription could owe dozens
    // of reminders. Only the recent ones are worth looking at.
    private const val MAX_CATCH_UP = 8
}
