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
        val month = YearMonth.from(today)
        val nextMonthStart = month.plusMonths(1).atDay(1)
        val seenPaidIds = HashSet<UUID>(subscriptions.size)
        val paidSoFar = HashMap<UUID, Double>(subscriptions.size)
        val contributors = ArrayList<Subscription>()
        val upcomingContributions = ArrayList<UpcomingContribution>()

        var annualizedSpend = 0.0
        var remainingMonthTotal = 0.0
        var remainingMonthCount = 0
        var bestNextSubscription: Subscription? = null
        var bestNextDate: LocalDate? = null

        for (subscription in subscriptions) {
            val firstForId = !paidSoFar.containsKey(subscription.id)
            if (subscription.price <= 0.0) {
                if (firstForId) paidSoFar[subscription.id] = 0.0
                continue
            }

            val firstPaidForId = seenPaidIds.add(subscription.id)
            if (!firstForId && !firstPaidForId) continue

            val facts = BillingSchedule.scheduleFacts(
                subscription.startDate,
                subscription.frequency,
                today,
                nextMonthStart,
                subscription.endDate,
            )

            // If two records ever share an ID, the first one wins. That understates
            // rather than double-counts what has been paid.
            if (firstForId) {
                paidSoFar[subscription.id] = facts.paidSoFarCount * subscription.price
            }

            if (!firstPaidForId) continue

            if (facts.remainingMonthCount > 0) {
                remainingMonthTotal += facts.remainingMonthCount * subscription.price
                remainingMonthCount += facts.remainingMonthCount
            }

            val nextDate = facts.nextPaymentDate ?: continue
            if (subscription.startDate <= today) {
                contributors += subscription
                annualizedSpend += subscription.annualSpend
            } else {
                upcomingContributions += UpcomingContribution(
                    subscriptionId = subscription.id,
                    name = subscription.name,
                    emoji = subscription.emoji,
                    annualSpend = subscription.annualSpend,
                    startDate = subscription.startDate,
                )
            }

            if (isEarlierNextPayment(subscription, nextDate, bestNextSubscription, bestNextDate)) {
                bestNextSubscription = subscription
                bestNextDate = nextDate
            }
        }

        val spendingContributions = ArrayList<SpendingContribution>(contributors.size)
        for (sub in contributors) {
            val annual = sub.annualSpend
            spendingContributions += SpendingContribution(
                subscriptionId = sub.id,
                name = sub.name,
                emoji = sub.emoji,
                annualSpend = annual,
                share = if (annualizedSpend > 0) annual / annualizedSpend else 0.0,
            )
        }
        spendingContributions.sortWith(
            compareByDescending<SpendingContribution> { it.annualSpend }
                .thenComparing { a, b -> names.compareInsensitive(a.name, b.name) }
                .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }
        )

        upcomingContributions.sortWith(
            compareBy<UpcomingContribution> { it.startDate }
                .thenComparing { a, b -> names.compareInsensitive(a.name, b.name) }
                .thenComparing { a, b -> compareIds(a.subscriptionId, b.subscriptionId) }
        )

        return BillingSnapshot(
            normalizedMonthlySpend = annualizedSpend / 12,
            annualizedSpend = annualizedSpend,
            perDayCost = annualizedSpend / 365.25,
            spendingContributions = spendingContributions,
            upcomingContributions = upcomingContributions,
            paidSoFarById = paidSoFar,
            remainingMonth = RemainingMonthSummary(
                throughDate = month.atEndOfMonth(),
                total = remainingMonthTotal,
                paymentCount = remainingMonthCount,
            ),
            nextPaidSubscriptionId = bestNextSubscription?.id,
        )
    }

    private fun isEarlierNextPayment(
        candidate: Subscription,
        candidateDate: LocalDate,
        currentBest: Subscription?,
        currentDate: LocalDate?,
    ): Boolean {
        if (currentBest == null || currentDate == null) return true
        val dateCmp = candidateDate.compareTo(currentDate)
        if (dateCmp != 0) return dateCmp < 0
        val nameCmp = names.compareInsensitive(candidate.name, currentBest.name)
        if (nameCmp != 0) return nameCmp < 0
        return compareIds(candidate.id, currentBest.id) < 0
    }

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
