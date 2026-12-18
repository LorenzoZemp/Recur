package com.lorenzozemp.recur.domain

import java.time.LocalDate
import java.util.IdentityHashMap
import java.util.UUID

/**
 * How the Home list is ordered.
 *
 * [storageKey] is saved in preferences, so it must stay the same even if the
 * titles shown in Settings change.
 */
enum class SubscriptionSortOrder(val storageKey: String) {
    NextPayment("nextPayment"),
    OldestFirst("oldestFirst"),
    PriceDescending("priceDescending"),
    PriceAscending("priceAscending"),
    NameAscending("nameAscending"),
    NameDescending("nameDescending");

    /**
     * Every order ends with the same name-then-identifier tie-break.
     * Subscriptions often share a price or a payment date, and without a
     * fixed tail those rows could swap places on any refresh.
     */
    fun comparator(today: LocalDate, names: NameOrdering): Comparator<Subscription> {
        val primary: Comparator<Subscription> = when (this) {
            // Anything that has ended has no next payment, so it goes last.
            NextPayment -> {
                val cache = IdentityHashMap<Subscription, Any>()
                Comparator { a, b ->
                    val da = nextDateCached(a, today, cache)
                    val db = nextDateCached(b, today, cache)
                    compareNullableDates(da, db)
                }
            }
            OldestFirst -> compareBy { it.startDate }
            PriceDescending -> compareByDescending { it.price }
            PriceAscending -> compareBy { it.price }
            NameAscending, NameDescending -> Comparator { _, _ -> 0 }
        }
        val byName = Comparator<Subscription> { a, b -> names.compareNatural(a.name, b.name) }
        return primary
            .thenComparing(if (this == NameDescending) byName.reversed() else byName)
            // The identifier only separates exact ties, so it stays ascending
            // even when the name order is reversed.
            .thenComparing { a, b -> compareIds(a.id, b.id) }
    }

    fun sorted(
        subscriptions: List<Subscription>,
        today: LocalDate,
        names: NameOrdering,
        nextPayments: Map<UUID, LocalDate?>? = null,
    ): List<Subscription> {
        if (subscriptions.size <= 1) return subscriptions.toList()
        if (this == NextPayment && nextPayments != null) {
            val byName = Comparator<Subscription> { a, b -> names.compareNatural(a.name, b.name) }
            val comparator = Comparator<Subscription> { a, b ->
                val da = if (nextPayments.containsKey(a.id)) nextPayments[a.id] else a.nextPaymentDate(today)
                val db = if (nextPayments.containsKey(b.id)) nextPayments[b.id] else b.nextPaymentDate(today)
                compareNullableDates(da, db)
            }
                .thenComparing(byName)
                .thenComparing { a, b -> compareIds(a.id, b.id) }
            return subscriptions.sortedWith(comparator)
        }
        return subscriptions.sortedWith(comparator(today, names))
    }

    companion object {
        private val NO_NEXT_PAYMENT = Any()

        private fun nextDateCached(
            subscription: Subscription,
            today: LocalDate,
            cache: IdentityHashMap<Subscription, Any>,
        ): LocalDate? {
            val cached = cache[subscription]
            if (cached === NO_NEXT_PAYMENT) return null
            if (cached != null) return cached as LocalDate
            val computed = subscription.nextPaymentDate(today)
            cache[subscription] = computed ?: NO_NEXT_PAYMENT
            return computed
        }

        private fun compareNullableDates(a: LocalDate?, b: LocalDate?): Int = when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> a.compareTo(b)
        }

        fun fromStorageKey(key: String?): SubscriptionSortOrder =
            entries.firstOrNull { it.storageKey == key } ?: NextPayment
    }
}
