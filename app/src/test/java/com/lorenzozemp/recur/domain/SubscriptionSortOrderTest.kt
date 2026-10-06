package com.lorenzozemp.recur.domain

import com.lorenzozemp.recur.domain.SubscriptionSortOrder.*
import org.junit.Assert.assertEquals
import org.junit.Test

/** List ordering for every sort option, plus the keys kept in preferences. */
class SubscriptionSortOrderTest {
    private val today = date(2026, 8, 25)
    private val names = NameOrdering(australia)

    /**
     * Distinct on every key, so each sort order gives a different sequence
     * and no test can pass by accident. "delta" is deliberately lowercase to
     * pin the case-insensitive name comparison. Next payments from [today]:
     * Bravo 1 Sep, delta 5 Sep, Alpha 10 Sep, Charlie 20 Sep.
     */
    private val subscriptions = listOf(
        testSubscription(name = "Alpha", price = 30.0, startDate = date(2024, 1, 10)),
        testSubscription(name = "Bravo", price = 10.0, startDate = date(2023, 5, 1)),
        testSubscription(name = "Charlie", price = 20.0, startDate = date(2025, 7, 20)),
        testSubscription(name = "delta", price = 40.0, startDate = date(2022, 3, 5)),
    )

    private fun List<Subscription>.sortedNames(order: SubscriptionSortOrder) =
        sortedWith(order.comparator(today, names)).map { it.name }

    @Test fun eachOrderSortsAsAdvertised() {
        val expected = mapOf(
            NextPayment to listOf("Bravo", "delta", "Alpha", "Charlie"),
            OldestFirst to listOf("delta", "Bravo", "Alpha", "Charlie"),
            PriceDescending to listOf("delta", "Alpha", "Charlie", "Bravo"),
            PriceAscending to listOf("Bravo", "Charlie", "Alpha", "delta"),
            NameAscending to listOf("Alpha", "Bravo", "Charlie", "delta"),
            NameDescending to listOf("delta", "Charlie", "Bravo", "Alpha"),
        )
        for ((order, names) in expected) assertEquals(order.name, names, subscriptions.sortedNames(order))
    }

    @Test fun equalPrimaryKeysFallBackToName() {
        val shared = date(2026, 4, 4)
        val tied = listOf(
            testSubscription(name = "Zulu", price = 9.0, startDate = shared),
            testSubscription(name = "Alpha", price = 9.0, startDate = shared),
        )
        for (order in listOf(NextPayment, OldestFirst, PriceDescending, PriceAscending)) {
            assertEquals(order.name, listOf("Alpha", "Zulu"), tied.sortedNames(order))
        }
    }

    @Test fun identicalNamesFallBackToTheIdentifier() {
        val shared = date(2026, 4, 4)
        val same = listOf(
            testSubscription(name = "Same", price = 5.0, startDate = shared),
            testSubscription(name = "Same", price = 5.0, startDate = shared),
        )
        val byIdentifier = same.sortedBy { it.id.toString() }.map { it.id }
        for (order in SubscriptionSortOrder.entries) {
            assertEquals(order.name, byIdentifier, same.sortedWith(order.comparator(today, names)).map { it.id })
        }
    }

    /** Runs of digits compare as numbers, which is why "Plan 2" belongs ahead of "Plan 10". */
    @Test fun namesWithNumbersSortNumerically() {
        val start = date(2026, 1, 1)
        val plans = listOf(testSubscription(name = "Plan 10", startDate = start), testSubscription(name = "Plan 2", startDate = start))
        assertEquals(listOf("Plan 2", "Plan 10"), plans.sortedNames(NameAscending))
    }

    @Test fun storageKeysAreTheExpectedStoredStrings() {
        assertEquals(
            setOf("nextPayment", "oldestFirst", "priceDescending", "priceAscending", "nameAscending", "nameDescending"),
            SubscriptionSortOrder.entries.map { it.storageKey }.toSet(),
        )
        assertEquals(NextPayment, SubscriptionSortOrder.fromStorageKey("somethingOld"))
    }
}
