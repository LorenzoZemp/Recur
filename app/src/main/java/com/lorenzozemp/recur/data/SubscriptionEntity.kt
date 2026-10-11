package com.lorenzozemp.recur.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.ReminderTime
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.Subscription
import java.time.LocalDate
import java.util.UUID

/**
 * The database row for a subscription.
 *
 * Kept separate from the [Subscription] the rest of the app uses so storage
 * details (text keys, day numbers) stay in this file. The next payment date
 * is not stored: it is always worked out from the start date and frequency.
 */
@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val frequency: String,
    val emoji: String,
    val price: Double,
    /** Days since 1 January 1970, which is how a calendar day stores without a time zone. */
    val startEpochDay: Long,
    val reminderTiming: Int,
    val reminderMinutesAfterMidnight: Int,
    /** The last day a payment can fall on. Null for a payment with no end. */
    val endEpochDay: Long? = null,
) {
    fun toSubscription() = Subscription(
        id = UUID.fromString(id),
        name = name,
        frequency = PaymentFrequency.fromStorageKey(frequency),
        emoji = emoji,
        price = price,
        startDate = LocalDate.ofEpochDay(startEpochDay),
        reminderTiming = RenewalReminderTiming.fromStorageValue(reminderTiming),
        reminderTime = ReminderTime.fromMinutesAfterMidnight(reminderMinutesAfterMidnight) ?: ReminderTime.Default,
        endDate = endEpochDay?.let(LocalDate::ofEpochDay),
    )

    companion object {
        fun from(subscription: Subscription) = SubscriptionEntity(
            id = subscription.id.toString(),
            name = subscription.name,
            frequency = subscription.frequency.storageKey,
            emoji = subscription.emoji,
            price = subscription.price,
            startEpochDay = subscription.startDate.toEpochDay(),
            reminderTiming = subscription.reminderTiming.storageValue,
            reminderMinutesAfterMidnight = subscription.reminderTime.minutesAfterMidnight,
            endEpochDay = subscription.endDate?.toEpochDay(),
        )
    }
}
