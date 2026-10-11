package com.lorenzozemp.recur.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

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
        val seenIds = mutableSetOf<UUID>()
        val payable = subscriptions
            .filter { seenIds.add(it.id) }
            .filter { it.price > 0 }

        val paymentsByDay = mutableMapOf<LocalDate, MutableList<CalendarPayment>>()
        for (subscription in payable) {
            val dates = BillingSchedule.occurrences(
                subscription.startDate, subscription.frequency, from = monthStart, untilExclusive = nextMonthStart,
                endDate = subscription.endDate,
            )
            for (date in dates) {
                paymentsByDay.getOrPut(date) { mutableListOf() } += CalendarPayment(
                    subscriptionId = subscription.id,
                    date = date,
                    paymentNumber = BillingSchedule.occurrenceCountThrough(
                        subscription.startDate, subscription.frequency, date,
                    ),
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
        val leadingDays = (monthStart.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val cellCount = ((leadingDays + month.lengthOfMonth() + 6) / 7) * 7
        val gridStart = monthStart.minusDays(leadingDays.toLong())

        val days = (0 until cellCount).map { offset ->
            val date = gridStart.plusDays(offset.toLong())
            val isInMonth = YearMonth.from(date) == month
            CalendarDay(
                date = date,
                isInDisplayedMonth = isInMonth,
                isToday = date == today,
                payments = if (isInMonth) paymentsByDay[date]?.sortedWith(paymentOrder).orEmpty() else emptyList(),
            )
        }

        return CalendarMonthSnapshot(
            month = month,
            weekdaySymbols = (0 until 7).map {
                firstDayOfWeek.plus(it.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale)
            },
            days = days,
            paymentCount = days.sumOf { it.paymentCount },
            total = days.sumOf { it.total },
            hasPaidSubscriptions = payable.isNotEmpty(),
        )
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
    /** True when anything has a price, including subscriptions that start in the future. */
    val hasPaidSubscriptions: Boolean,
) {
    /** Days of this month with at least one payment, in date order. */
    val paymentDays: List<CalendarDay>
        get() = days.filter { it.isInDisplayedMonth && it.paymentCount > 0 }

    /** Today, or the first later day with a payment. Null once this month is fully paid. */
    val nextPaymentDay: CalendarDay?
        get() = paymentDays.firstOrNull { day -> day.isToday || !day.payments.all { it.isPaid } }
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
    val total: Double get() = payments.sumOf { it.amount }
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
