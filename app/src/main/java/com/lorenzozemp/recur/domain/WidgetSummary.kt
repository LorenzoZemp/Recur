package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * Works out what the home-screen widgets show: how much is left to pay this
 * month and which payments come next.
 *
 * Like the rest of the domain code it is pure. "Today" is passed in, so the
 * same subscriptions on the same day always give the same widget.
 */
class WidgetSummaryBuilder(
    private val today: LocalDate,
    private val names: NameOrdering,
) {
    /**
     * @param upcomingLimit how many upcoming payments to return. The widgets
     * that scroll ask for more than the ones that show a single next payment.
     */
    fun summary(subscriptions: List<Subscription>, upcomingLimit: Int = 3): WidgetSummary {
        val nextMonthStart = YearMonth.from(today).plusMonths(1).atDay(1)
        val seenIds = HashSet<UUID>(subscriptions.size)
        var total = 0.0
        var paymentCount = 0
        val limit = upcomingLimit.coerceAtLeast(0)
        val order = Comparator<WidgetPayment> { a, b ->
            val dateCmp = a.date.compareTo(b.date)
            if (dateCmp != 0) return@Comparator dateCmp
            val nameCmp = names.compareInsensitive(a.name, b.name)
            if (nameCmp != 0) return@Comparator nameCmp
            compareIds(a.subscriptionId, b.subscriptionId)
        }
        // Max-heap keeps only the top `limit` soonest payments without materializing or sorting N*limit items.
        val topHeap = if (limit > 0) java.util.PriorityQueue(limit + 1, order.reversed()) else null

        for (subscription in subscriptions) {
            if (subscription.price <= 0 || !seenIds.add(subscription.id)) continue
            // One schedule lookup computes both the remaining-month count and the upcoming list.
            BillingSchedule.widgetSummaryForSubscription(
                startDate = subscription.startDate,
                frequency = subscription.frequency,
                today = today,
                nextMonthStart = nextMonthStart,
                endDate = subscription.endDate,
                upcomingLimit = limit,
            ) { remainingCount, firstUpcomingIndex, upcomingCount ->
                total += remainingCount * subscription.price
                paymentCount += remainingCount
                if (topHeap == null || upcomingCount <= 0) return@widgetSummaryForSubscription
                for (i in 0 until upcomingCount) {
                    val date = subscription.frequency.occurrence(subscription.startDate, firstUpcomingIndex + i)
                    val worst = if (topHeap.size >= limit) topHeap.peek() else null
                    if (worst != null) {
                        val dateCmp = date.compareTo(worst.date)
                        if (dateCmp > 0) break
                        if (dateCmp == 0) {
                            val nameCmp = names.compareInsensitive(subscription.name, worst.name)
                            if (nameCmp > 0 || (nameCmp == 0 && compareIds(subscription.id, worst.subscriptionId) >= 0)) {
                                break
                            }
                        }
                    }
                    val candidate = WidgetPayment(subscription.id, subscription.name, subscription.emoji, subscription.price, date)
                    if (topHeap.size < limit) {
                        topHeap.add(candidate)
                    } else {
                        topHeap.poll()
                        topHeap.add(candidate)
                    }
                }
            }
        }

        val upcoming = if (topHeap == null || topHeap.isEmpty()) {
            emptyList()
        } else {
            val list = ArrayList<WidgetPayment>(topHeap.size)
            while (topHeap.isNotEmpty()) list += topHeap.poll()!!
            list.reverse()
            list
        }

        return WidgetSummary(
            total = total,
            paymentCount = paymentCount,
            upcoming = upcoming,
            hasSubscriptions = subscriptions.isNotEmpty(),
        )
    }
}

/** Everything a payments widget needs for one day. */
data class WidgetSummary(
    /** Still to pay from today to the end of this month, today included. */
    val total: Double,
    val paymentCount: Int,
    /** Soonest first. May run past the end of the month. */
    val upcoming: List<WidgetPayment>,
    /**
     * False only when nothing has been added at all. A list of free
     * subscriptions is not empty, it just has nothing to pay.
     */
    val hasSubscriptions: Boolean,
) {
    val nextPayment: WidgetPayment? get() = upcoming.firstOrNull()
}

/** One payment in a widget's upcoming list. */
data class WidgetPayment(
    val subscriptionId: UUID,
    val name: String,
    val emoji: String,
    val amount: Double,
    val date: LocalDate,
)

/** How a widget names a payment's day: "Today", "Tomorrow", or the date itself. */
enum class RelativeDay {
    Today, Tomorrow, Later;

    companion object {
        fun of(date: LocalDate, today: LocalDate): RelativeDay = when (date) {
            today -> Today
            today.plusDays(1) -> Tomorrow
            else -> Later
        }
    }
}

/**
 * Chooses between "$87.41" and "$87" for a widget's headline amount.
 *
 * Cents are kept when the full amount fits the space; otherwise the amount is
 * rounded to the nearest whole unit. The caller says what fits, because only
 * it knows the font and the width. Nothing reads as "$0", never "$0.00".
 */
fun MoneyFormatter.fitted(amount: Double, fits: (String) -> Boolean): String {
    if (amount == 0.0) return formatWhole(amount)
    val full = format(amount)
    return if (fits(full)) full else formatWhole(amount)
}
