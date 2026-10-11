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
     * The next payment after [today], or null when [endDate] has passed and
     * nothing is left to pay.
     *
     * A start date still ahead of today is itself the first payment. A payment
     * that falls today counts as already made, so the answer is the first
     * occurrence on a later day.
     */
    fun nextPaymentDate(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        today: LocalDate,
        endDate: LocalDate? = null,
    ): LocalDate? {
        val total = totalOccurrences(startDate, frequency, endDate)
        if (startDate > today) return startDate.takeIf { total > 0 }
        val index = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: return startDate
        return if (index < total) frequency.occurrence(startDate, index) else null
    }

    /** The last payment before [endDate] runs out. Null when there is no end date. */
    fun finalPaymentDate(startDate: LocalDate, frequency: PaymentFrequency, endDate: LocalDate?): LocalDate? {
        if (endDate == null) return null
        val total = totalOccurrences(startDate, frequency, endDate)
        return if (total > 0) frequency.occurrence(startDate, total - 1) else null
    }

    /** Payment dates from [from] up to, but not including, [untilExclusive]. */
    fun occurrences(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
        endDate: LocalDate? = null,
    ): List<LocalDate> =
        occurrenceIndices(startDate, frequency, from, untilExclusive, endDate)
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
        endDate: LocalDate? = null,
    ): List<LocalDate> {
        if (limit <= 0) return emptyList()
        val first = firstIndexOnOrAfter(onOrAfter, startDate, frequency) ?: return emptyList()
        val count = minOf(limit, totalOccurrences(startDate, frequency, endDate) - first)
        return (first until first + count).map { frequency.occurrence(startDate, it) }
    }

    /**
     * How many payments have been made from the start through [today], today
     * included. A start date in the future has made none.
     */
    fun occurrenceCountThrough(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        today: LocalDate,
        endDate: LocalDate? = null,
    ): Int {
        if (startDate > today) return 0
        val made = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
        return minOf(made, totalOccurrences(startDate, frequency, endDate))
    }

    /** How many payments fall from [from] up to, but not including, [untilExclusive]. */
    fun occurrenceCount(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
        endDate: LocalDate? = null,
    ): Int {
        val indices = occurrenceIndices(startDate, frequency, from, untilExclusive, endDate) ?: return 0
        return indices.last - indices.first + 1
    }

    private fun occurrenceIndices(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
        endDate: LocalDate?,
    ): IntRange? {
        if (startDate >= untilExclusive) return null
        val first = firstIndexOnOrAfter(from, startDate, frequency) ?: return null
        val end = minOf(
            firstIndexOnOrAfter(untilExclusive, startDate, frequency) ?: MAX_OCCURRENCES,
            totalOccurrences(startDate, frequency, endDate),
        )
        return if (first < end) first until end else null
    }

    /**
     * How many payments there will ever be. Every other answer is capped by
     * this, which is the one place the end date is applied.
     */
    private fun totalOccurrences(startDate: LocalDate, frequency: PaymentFrequency, endDate: LocalDate?): Int {
        if (endDate == null) return MAX_OCCURRENCES
        return firstIndexOnOrAfter(endDate.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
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

/** The next payment after [today], or null once the end date has passed. */
fun Subscription.nextPaymentDate(today: LocalDate): LocalDate? =
    BillingSchedule.nextPaymentDate(startDate, frequency, today, endDate)

/** The last payment this will ever make. Null when it has no end date. */
val Subscription.finalPaymentDate: LocalDate?
    get() = BillingSchedule.finalPaymentDate(startDate, frequency, endDate)

/** True once the final payment has been made, today's included. */
fun Subscription.hasEnded(today: LocalDate): Boolean = nextPaymentDate(today) == null
