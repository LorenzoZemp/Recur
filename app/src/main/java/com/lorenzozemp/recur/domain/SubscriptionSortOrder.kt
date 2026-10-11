package com.lorenzozemp.recur.domain

import java.time.LocalDate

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
            NextPayment -> compareBy(nullsLast()) { it.nextPaymentDate(today) }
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

    companion object {
        fun fromStorageKey(key: String?): SubscriptionSortOrder =
            entries.firstOrNull { it.storageKey == key } ?: NextPayment
    }
}
