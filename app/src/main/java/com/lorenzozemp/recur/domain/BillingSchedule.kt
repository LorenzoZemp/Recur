package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Works out payment dates and counts for a start date and frequency.
 *
 * Everything here is pure: the caller passes "today" in, so tests can pin the
 * date and the same inputs always give the same answer.
 */
object BillingSchedule {
    // A weekly subscription would take 19,000 years to reach this, so it only
    // exists to give the schedule math a fixed upper bound.
    internal const val MAX_OCCURRENCES = 1_000_000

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
        if (startDate > today) return if (endDate == null || startDate <= endDate) startDate else null
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) return null
        val index = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: return null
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
    ): List<LocalDate> {
        val indices = occurrenceIndices(startDate, frequency, from, untilExclusive, endDate) ?: return emptyList()
        val count = indices.last - indices.first + 1
        return List(count) { i -> frequency.occurrence(startDate, indices.first + i) }
    }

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
        if (endDate != null && endDate < onOrAfter) return emptyList()
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) return emptyList()
        val first = firstIndexOnOrAfter(onOrAfter, startDate, frequency) ?: return emptyList()
        val count = minOf(limit, total - first)
        if (count <= 0) return emptyList()
        return List(count) { i -> frequency.occurrence(startDate, first + i) }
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
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) return 0
        val made = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
        return minOf(made, total)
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

    internal fun occurrenceIndices(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        from: LocalDate,
        untilExclusive: LocalDate,
        endDate: LocalDate?,
    ): IntRange? {
        if (startDate >= untilExclusive || from >= untilExclusive) return null
        if (endDate != null && endDate < from) return null
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) return null
        val first = firstIndexOnOrAfter(from, startDate, frequency) ?: return null
        if (first >= total) return null
        val end = minOf(
            firstIndexOnOrAfter(untilExclusive, startDate, frequency) ?: MAX_OCCURRENCES,
            total,
        )
        return if (first < end) first until end else null
    }

    internal data class SubscriptionScheduleFacts(
        val nextPaymentDate: LocalDate?,
        val paidSoFarCount: Int,
        val remainingMonthCount: Int,
    )

    internal fun scheduleFacts(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        today: LocalDate,
        nextMonthStart: LocalDate,
        endDate: LocalDate? = null,
    ): SubscriptionScheduleFacts {
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) {
            return SubscriptionScheduleFacts(nextPaymentDate = null, paidSoFarCount = 0, remainingMonthCount = 0)
        }
        if (startDate > today) {
            val remaining = if (startDate < nextMonthStart) {
                minOf(
                    firstIndexOnOrAfter(nextMonthStart, startDate, frequency) ?: MAX_OCCURRENCES,
                    total,
                )
            } else {
                0
            }
            return SubscriptionScheduleFacts(
                nextPaymentDate = startDate,
                paidSoFarCount = 0,
                remainingMonthCount = remaining,
            )
        }
        val nextIndex = firstIndexOnOrAfter(today.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
        val paidSoFarCount = minOf(nextIndex, total)
        val nextPaymentDate = if (nextIndex < total) frequency.occurrence(startDate, nextIndex) else null

        val remainingMonthCount = if ((endDate != null && endDate < today) || today >= nextMonthStart) {
            0
        } else {
            val firstToday = firstIndexOnOrAfter(today, startDate, frequency) ?: MAX_OCCURRENCES
            if (firstToday >= total) {
                0
            } else {
                val monthEnd = minOf(
                    firstIndexOnOrAfter(nextMonthStart, startDate, frequency) ?: MAX_OCCURRENCES,
                    total,
                )
                (monthEnd - firstToday).coerceAtLeast(0)
            }
        }

        return SubscriptionScheduleFacts(
            nextPaymentDate = nextPaymentDate,
            paidSoFarCount = paidSoFarCount,
            remainingMonthCount = remainingMonthCount,
        )
    }

    internal inline fun forEachUpcomingOccurrence(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        onOrAfter: LocalDate,
        limit: Int,
        endDate: LocalDate? = null,
        action: (LocalDate) -> Unit,
    ) {
        if (limit <= 0) return
        if (endDate != null && endDate < onOrAfter) return
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) return
        val first = firstIndexOnOrAfter(onOrAfter, startDate, frequency) ?: return
        val count = minOf(limit, total - first)
        for (i in 0 until count) {
            action(frequency.occurrence(startDate, first + i))
        }
    }

    internal inline fun widgetSummaryForSubscription(
        startDate: LocalDate,
        frequency: PaymentFrequency,
        today: LocalDate,
        nextMonthStart: LocalDate,
        endDate: LocalDate?,
        upcomingLimit: Int,
        onResult: (remainingMonthCount: Int, firstUpcomingIndex: Int, upcomingCount: Int) -> Unit,
    ) {
        if (endDate != null && endDate < today) {
            onResult(0, 0, 0)
            return
        }
        val total = totalOccurrences(startDate, frequency, endDate)
        if (total == 0) {
            onResult(0, 0, 0)
            return
        }
        val first = firstIndexOnOrAfter(today, startDate, frequency)
        if (first == null || first >= total) {
            onResult(0, 0, 0)
            return
        }
        val remainingMonthCount = if (startDate >= nextMonthStart || today >= nextMonthStart) {
            0
        } else {
            val monthEnd = minOf(
                firstIndexOnOrAfter(nextMonthStart, startDate, frequency) ?: MAX_OCCURRENCES,
                total,
            )
            (monthEnd - first).coerceAtLeast(0)
        }
        val upcomingCount = if (upcomingLimit > 0) minOf(upcomingLimit, total - first) else 0
        onResult(remainingMonthCount, first, upcomingCount)
    }

    /**
     * How many payments there will ever be. Every other answer is capped by
     * this, which is the one place the end date is applied.
     */
    private fun totalOccurrences(startDate: LocalDate, frequency: PaymentFrequency, endDate: LocalDate?): Int {
        if (endDate == null) return MAX_OCCURRENCES
        if (endDate < startDate) return 0
        return firstIndexOnOrAfter(endDate.plusDays(1), startDate, frequency) ?: MAX_OCCURRENCES
    }

    /**
     * Finds the first occurrence index on or after [date] in O(1) closed-form arithmetic.
     */
    private fun firstIndexOnOrAfter(date: LocalDate, startDate: LocalDate, frequency: PaymentFrequency): Int? {
        if (date <= startDate) return 0
        return when (frequency) {
            PaymentFrequency.Weekly -> {
                val days = ChronoUnit.DAYS.between(startDate, date)
                val k = (days + 6L) / 7L
                if (k < MAX_OCCURRENCES) k.toInt() else null
            }
            PaymentFrequency.Fortnightly -> {
                val days = ChronoUnit.DAYS.between(startDate, date)
                val k = (days + 13L) / 14L
                if (k < MAX_OCCURRENCES) k.toInt() else null
            }
            PaymentFrequency.Monthly -> firstMonthBasedIndex(date, startDate, step = 1L)
            PaymentFrequency.Quarterly -> firstMonthBasedIndex(date, startDate, step = 3L)
            PaymentFrequency.HalfYearly -> firstMonthBasedIndex(date, startDate, step = 6L)
            PaymentFrequency.Yearly -> firstMonthBasedIndex(date, startDate, step = 12L)
        }
    }

    private fun firstMonthBasedIndex(date: LocalDate, startDate: LocalDate, step: Long): Int? {
        val m = (date.year - startDate.year) * 12L + (date.monthValue - startDate.monthValue)
        val k = m / step
        val idx = if (m % step != 0L || minOf(startDate.dayOfMonth, date.lengthOfMonth()) < date.dayOfMonth) k + 1L else k
        return if (idx < MAX_OCCURRENCES) idx.toInt() else null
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
