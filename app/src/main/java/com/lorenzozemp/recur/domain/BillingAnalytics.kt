package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/**
 * Builds every spending number the Home and Spending screens show from one
 * list of subscriptions, so the two screens can never disagree.
 */
class BillingAnalytics(
    private val today: LocalDate,
    private val names: NameOrdering,
) {
    fun snapshot(subscriptions: List<Subscription>): BillingSnapshot {
        // Yearly totals leave out free subscriptions, ones that haven't
        // started, and ones whose end date has passed. Future starts are listed separately so Spending can show
        // them without changing what the totals mean. One ID set covers both
        // lists so a duplicated record never appears as paid and upcoming.
        val seenIds = mutableSetOf<UUID>()
        val contributors = mutableListOf<Subscription>()
        val upcoming = mutableListOf<Subscription>()
        for (subscription in subscriptions) {
            if (subscription.price <= 0 || !seenIds.add(subscription.id)) continue
            if (subscription.hasEnded(today)) continue
            if (subscription.startDate <= today) contributors += subscription else upcoming += subscription
        }

        val annualizedSpend = contributors.sumOf { it.annualSpend }

        val spendingContributions = contributors
            .map {
                SpendingContribution(
                    subscriptionId = it.id,
                    name = it.name,
                    emoji = it.emoji,
                    annualSpend = it.annualSpend,
                    share = if (annualizedSpend > 0) it.annualSpend / annualizedSpend else 0.0,
                )
            }
            .sortedWith(
                compareByDescending<SpendingContribution> { it.annualSpend }
                    .thenComparing { a, b -> names.compareInsensitive(a.name, b.name) }
                    .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }
            )

        val upcomingContributions = upcoming
            .map {
                UpcomingContribution(
                    subscriptionId = it.id,
                    name = it.name,
                    emoji = it.emoji,
                    annualSpend = it.annualSpend,
                    startDate = it.startDate,
                )
            }
            .sortedWith(
                compareBy<UpcomingContribution> { it.startDate }
                    .thenComparing { a, b -> names.compareInsensitive(a.name, b.name) }
                    .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }
            )

        // If two records ever share an ID, the first one wins. That understates
        // rather than double-counts what has been paid.
        val paidSoFar = mutableMapOf<UUID, Double>()
        for (subscription in subscriptions) {
            if (subscription.id in paidSoFar) continue
            val count = BillingSchedule.occurrenceCountThrough(
                subscription.startDate, subscription.frequency, today, subscription.endDate,
            )
            paidSoFar[subscription.id] = count * subscription.price
        }

        return BillingSnapshot(
            normalizedMonthlySpend = annualizedSpend / 12,
            annualizedSpend = annualizedSpend,
            perDayCost = annualizedSpend / 365.25,
            spendingContributions = spendingContributions,
            upcomingContributions = upcomingContributions,
            paidSoFarById = paidSoFar,
            remainingMonth = remainingMonth(subscriptions),
            nextPaidSubscriptionId = nextPaidSubscriptionId(subscriptions),
        )
    }

    /** Payments from today to the end of this month, today included. */
    private fun remainingMonth(subscriptions: List<Subscription>): RemainingMonthSummary {
        val month = YearMonth.from(today)
        val nextMonthStart = month.plusMonths(1).atDay(1)
        val seenIds = mutableSetOf<UUID>()
        var total = 0.0
        var paymentCount = 0
        var subscriptionCount = 0
        for (subscription in subscriptions) {
            if (subscription.price <= 0 || !seenIds.add(subscription.id)) continue
            val count = BillingSchedule.occurrenceCount(
                subscription.startDate, subscription.frequency, from = today, untilExclusive = nextMonthStart,
                endDate = subscription.endDate,
            )
            if (count == 0) continue
            total += count * subscription.price
            paymentCount += count
            subscriptionCount += 1
        }
        return RemainingMonthSummary(
            throughDate = month.atEndOfMonth(),
            total = total,
            paymentCount = paymentCount,
            subscriptionCount = subscriptionCount,
        )
    }

    /**
     * The paid subscription that renews soonest. "Next" means soonest by date,
     * whatever order the list is sorted in.
     */
    private fun nextPaidSubscriptionId(subscriptions: List<Subscription>): UUID? =
        subscriptions
            .filter { it.price > 0 }
            .mapNotNull { subscription -> subscription.nextPaymentDate(today)?.let { subscription to it } }
            .minWithOrNull(
                compareBy<Pair<Subscription, LocalDate>> { it.second }
                    .thenComparing { a, b -> names.compareInsensitive(a.first.name, b.first.name) }
                    .thenComparing { a, b -> compareIds(a.first.id, b.first.id) }
            )
            ?.first?.id

    private val Subscription.annualSpend: Double get() = price * frequency.annualizationFactor
}

/** The numbers Home and Spending draw, all worked out from the same list. */
data class BillingSnapshot(
    val normalizedMonthlySpend: Double,
    val annualizedSpend: Double,
    val perDayCost: Double,
    val spendingContributions: List<SpendingContribution>,
    /** Paid subscriptions that start after today, soonest first. Not part of the totals above. */
    val upcomingContributions: List<UpcomingContribution>,
    val paidSoFarById: Map<UUID, Double>,
    val remainingMonth: RemainingMonthSummary,
    val nextPaidSubscriptionId: UUID?,
) {
    fun paidSoFar(subscriptionId: UUID): Double = paidSoFarById[subscriptionId] ?: 0.0
}

/** Payments still expected before the current month ends. */
data class RemainingMonthSummary(
    /** The last day of the month. */
    val throughDate: LocalDate,
    val total: Double,
    val paymentCount: Int,
    val subscriptionCount: Int,
)

/** One subscription's share of the yearly total. */
data class SpendingContribution(
    val subscriptionId: UUID,
    val name: String,
    val emoji: String,
    val annualSpend: Double,
    /** Between 0 and 1. */
    val share: Double,
) {
    /** Shares under 1% get two decimals so they never read as "0%". */
    val shareFractionDigits: Int get() = if (share < 0.01) 2 else 0
}

/** A paid subscription that hasn't started yet, shown on Spending but not counted. */
data class UpcomingContribution(
    val subscriptionId: UUID,
    val name: String,
    val emoji: String,
    val annualSpend: Double,
    val startDate: LocalDate,
)
