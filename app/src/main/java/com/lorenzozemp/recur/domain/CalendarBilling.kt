package com.lorenzozemp.recur.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns the subscriptions into one month of calendar cells and the payments
 * that land on each day. It only reads; nothing is stored or changed.
 */
class CalendarBilling(
    private val today: LocalDate,
    /** Monday in Australia, Sunday in the US: taken from the person's region. */
    private val firstDayOfWeek: DayOfWeek,
    private val locale: Locale,
    private val names: NameOrdering,
) {
    fun snapshot(subscriptions: List<Subscription>, month: YearMonth): CalendarMonthSnapshot {
        val monthStart = month.atDay(1)
        val nextMonthStart = month.plusMonths(1).atDay(1)

        // If two records ever share an ID the first is kept, even when it is
        // free, so the result doesn't depend on which one happens to be paid.
        val seenIds = HashSet<UUID>(subscriptions.size)
        val paymentsByDay = HashMap<LocalDate, MutableList<CalendarPayment>>()
        for (subscription in subscriptions) {
            if (!seenIds.add(subscription.id) || subscription.price <= 0) continue
            val indices = BillingSchedule.occurrenceIndices(
                subscription.startDate,
                subscription.frequency,
                from = monthStart,
                untilExclusive = nextMonthStart,
                endDate = subscription.endDate,
            ) ?: continue
            for (index in indices) {
                val date = subscription.frequency.occurrence(subscription.startDate, index)
                paymentsByDay.getOrPut(date) { mutableListOf() } += CalendarPayment(
                    subscriptionId = subscription.id,
                    date = date,
                    paymentNumber = index + 1,
                    name = subscription.name,
                    emoji = subscription.emoji,
                    amount = subscription.price,
                    isPaid = date <= today,
                )
            }
        }

        val paymentOrder = Comparator<CalendarPayment> { a, b -> names.compareInsensitive(a.name, b.name) }
            .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }

        // The grid starts on the first day of the week that contains the 1st
        // and always ends on a full week, so every row has seven cells.
        val monthLength = month.lengthOfMonth()
        val leadingDays = (monthStart.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val cellCount = ((leadingDays + monthLength + 6) / 7) * 7
        val gridStart = monthStart.minusDays(leadingDays.toLong())

        var totalPaymentCount = 0
        var totalAmount = 0.0
        val days = List(cellCount) { offset ->
            val date = gridStart.plusDays(offset.toLong())
            val isInMonth = offset in leadingDays until (leadingDays + monthLength)
            val dayPayments = if (isInMonth) {
                paymentsByDay[date]?.also { list ->
                    if (list.size > 1) list.sortWith(paymentOrder)
                }.orEmpty()
            } else {
                emptyList()
            }
            val day = CalendarDay(
                date = date,
                isInDisplayedMonth = isInMonth,
                isToday = date == today,
                payments = dayPayments,
            )
            totalPaymentCount += day.paymentCount
            totalAmount += day.total
            day
        }

        return CalendarMonthSnapshot(
            month = month,
            weekdaySymbols = weekdaySymbolsFor(firstDayOfWeek, locale),
            days = days,
            paymentCount = totalPaymentCount,
            total = totalAmount,
        )
    }

    private companion object {
        private data class WeekdayKey(val firstDayOfWeek: DayOfWeek, val locale: Locale)

        private val weekdayCache = ConcurrentHashMap<WeekdayKey, List<String>>()

        fun weekdaySymbolsFor(firstDayOfWeek: DayOfWeek, locale: Locale): List<String> =
            weekdayCache.computeIfAbsent(WeekdayKey(firstDayOfWeek, locale)) { key ->
                List(7) { offset ->
                    key.firstDayOfWeek.plus(offset.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, key.locale)
                }
            }
    }
}

/** One month, ready to draw. */
data class CalendarMonthSnapshot(
    val month: YearMonth,
    /** Seven single-letter weekday names, starting on the region's first day of the week. */
    val weekdaySymbols: List<String>,
    /** Includes the dimmed days from neighbouring months; always a multiple of seven. */
    val days: List<CalendarDay>,
    val paymentCount: Int,
    val total: Double,
) {
    /** Days of this month with at least one payment, in date order. */
    val paymentDays: List<CalendarDay> = days.filter { it.isInDisplayedMonth && it.paymentCount > 0 }
}

/** One cell in the month grid. */
data class CalendarDay(
    val date: LocalDate,
    val isInDisplayedMonth: Boolean,
    val isToday: Boolean,
    val payments: List<CalendarPayment>,
) {
    val dayNumber: Int get() = date.dayOfMonth
    val paymentCount: Int get() = payments.size
    val total: Double = if (payments.isEmpty()) 0.0 else payments.sumOf { it.amount }
}

/** One payment on one day. */
data class CalendarPayment(
    val subscriptionId: UUID,
    val date: LocalDate,
    /** The payment on the start date is payment 1. */
    val paymentNumber: Int,
    val name: String,
    val emoji: String,
    val amount: Double,
    /** Payments on or before today count as paid. */
    val isPaid: Boolean,
)
