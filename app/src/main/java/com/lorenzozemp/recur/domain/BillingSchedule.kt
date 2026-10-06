package com.lorenzozemp.recur.domain

import java.time.LocalDate

/**
 * Works out payment dates and counts for a start date and frequency.
 *
 * Everything here is pure: the caller passes "today" in, so tests can pin the
 * date and the same inputs always give the same answer.
 */
object BillingSchedule {
    // A weekly subscription would take 19,000 years to reach this, so it only
    // exists to give the search below a fixed upper bound.
    private const val MAX_OCCURRENCES = 1_000_000

    /**
     * The next payment after [today].
     *
     * A start date still ahead of today is itself the first payment. A payment
     * that falls today counts as already made, so the answer is the first
     * occurrence on a later day.
     */
    fun nextPaymentDate(startDate: LocalDate, frequency: PaymentFrequency, today: LocalDate): LocalDate {
        if (startDate > today) return startDate
        val index = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: return startDate
        return frequency.occurrence(startDate, index)
    }

    /** Payment dates from [from] up to, but not including, [untilExclusive]. */
    fun occurrences(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
    ): List<LocalDate> =
        occurrenceIndices(startDate, frequency, from, untilExclusive)
            ?.map { frequency.occurrence(startDate, it) }
            ?: emptyList()

    /**
     * At most [limit] payment dates on or after [onOrAfter].
     *
     * The limit keeps reminder planning from building years of weekly dates.
     */
    fun upcomingOccurrences(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        onOrAfter: LocalDate,
        limit: Int,
    ): List<LocalDate> {
        if (limit <= 0) return emptyList()
        val first = firstIndexOnOrAfter(onOrAfter, startDate, frequency) ?: return emptyList()
        val count = minOf(limit, MAX_OCCURRENCES - first)
        return (first until first + count).map { frequency.occurrence(startDate, it) }
    }

    /**
     * How many payments have been made from the start through [today], today
     * included. A start date in the future has made none.
     */
    fun occurrenceCountThrough(startDate: LocalDate, frequency: PaymentFrequency, today: LocalDate): Int {
        if (startDate > today) return 0
        return firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
    }

    /** How many payments fall from [from] up to, but not including, [untilExclusive]. */
    fun occurrenceCount(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
    ): Int {
        val indices = occurrenceIndices(startDate, frequency, from, untilExclusive) ?: return 0
        return indices.last - indices.first + 1
    }

    private fun occurrenceIndices(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
    ): IntRange? {
        if (startDate >= untilExclusive) return null
        val first = firstIndexOnOrAfter(from, startDate, frequency) ?: return null
        val end = firstIndexOnOrAfter(untilExclusive, startDate, frequency) ?: MAX_OCCURRENCES
        return if (first < end) first until end else null
    }

    /**
     * Payment dates only ever move forward, so a binary search finds the first
     * one on or after [date] in about twenty steps, however old the
     * subscription is.
     */
    private fun firstIndexOnOrAfter(date: LocalDate, startDate: LocalDate, frequency: PaymentFrequency): Int? {
        var low = 0
        var high = MAX_OCCURRENCES
        while (low < high) {
            val middle = low + (high - low) / 2
            if (frequency.occurrence(startDate, middle) < date) low = middle + 1 else high = middle
        }
        return if (low < MAX_OCCURRENCES) low else null
    }
}

/** The next payment for this subscription after [today]. */
fun Subscription.nextPaymentDate(today: LocalDate): LocalDate =
    BillingSchedule.nextPaymentDate(startDate, frequency, today)
