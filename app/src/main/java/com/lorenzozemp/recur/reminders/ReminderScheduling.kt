package com.lorenzozemp.recur.reminders

import com.lorenzozemp.recur.domain.Subscription

/**
 * The view model's boundary to the notification system. Keeping it an
 * interface lets tests record what was asked for without touching alarms.
 */
interface ReminderScheduling {
    /** Whether the system currently lets Recur post reminders. */
    fun canPostReminders(): Boolean

    /**
     * Makes the pending reminder match [subscriptions]. Called after every
     * change, so it must be safe to call repeatedly with the same data.
     */
    suspend fun reconcile(subscriptions: List<Subscription>, enabled: Boolean)

    /** Removes reminders the person has already seen by opening the app. */
    fun clearDelivered()
}
