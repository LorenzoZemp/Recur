package com.lorenzozemp.recur.data

import com.lorenzozemp.recur.domain.Subscription
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID

/** The only way the rest of the app reads or changes saved subscriptions. */
interface SubscriptionRepository {
    val subscriptions: Flow<List<Subscription>>

    /** A one-off read, for work that runs without the UI such as reminders. */
    suspend fun all(): List<Subscription>

    /** Inserts a new subscription or replaces the one with the same id. */
    suspend fun save(subscription: Subscription)

    suspend fun delete(id: UUID)
}

class RoomSubscriptionRepository(private val dao: SubscriptionDao) : SubscriptionRepository {
    override val subscriptions: Flow<List<Subscription>> =
        dao.observeAll()
            .map { rows -> rows.map { it.toSubscription() } }
            .flowOn(Dispatchers.Default)

    override suspend fun all(): List<Subscription> = dao.getAll().map { it.toSubscription() }

    override suspend fun save(subscription: Subscription) = dao.upsert(SubscriptionEntity.from(subscription))

    override suspend fun delete(id: UUID) = dao.deleteById(id.toString())
}
