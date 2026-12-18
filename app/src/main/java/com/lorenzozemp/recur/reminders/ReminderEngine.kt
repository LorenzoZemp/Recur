package com.lorenzozemp.recur.reminders

import com.lorenzozemp.recur.domain.DueReminder
import com.lorenzozemp.recur.domain.ReminderPlanner
import com.lorenzozemp.recur.domain.Subscription
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Sets and cancels the one wake-up Recur keeps with the system. */
interface ReminderAlarms {
    fun schedule(at: Instant)
    fun cancel()
}

/** Shows reminders to the person. */
interface ReminderNotifier {
    fun canPost(): Boolean
    fun post(reminder: DueReminder)
    fun clearAll()
}

/** The facts the engine must remember between runs, since its process may be gone by then. */
interface ReminderStateStore {
    /** Everything due up to this moment has been dealt with. */
    var lastCheckedAt: Instant?
    /** The wall-clock checkpoint of what has already been dealt with. */
    var lastCheckedLocal: LocalDateTime?
    /** When the pending alarm is meant to fire, or null when there is none. */
    var scheduledFor: Instant?

    fun writeCheckpoints(
        lastCheckedAt: Instant?,
        lastCheckedLocal: LocalDateTime?,
        scheduledFor: Instant?,
    ) {
        this.lastCheckedAt = lastCheckedAt
        this.lastCheckedLocal = lastCheckedLocal
        this.scheduledFor = scheduledFor
    }
}

/**
 * Keeps exactly one alarm set for the next reminder.
 *
 * Every entry point (a save, the alarm firing, a restart, the clock
 * changing) calls [sync], which does the same three things in order:
 *
 * 1. If the pending alarm's time has passed, show whatever became due.
 * 2. Record that everything up to now is dealt with.
 * 3. Set the alarm for the next reminder, or cancel it if there is none.
 *
 * Running it twice in a row changes nothing, which is what makes it safe to
 * call from so many places.
 */
class ReminderEngine(
    private val alarms: ReminderAlarms,
    private val notifier: ReminderNotifier,
    private val store: ReminderStateStore,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    fun canPostReminders(): Boolean = notifier.canPost()

    fun clearDelivered() = notifier.clearAll()

    // One at a time. The two alarms usually arrive together and each is handled
    // on its own background thread; if both read the saved state before either
    // updated it, the same reminder would be shown, and heard, twice.
    @Synchronized
    fun sync(subscriptions: List<Subscription>, enabled: Boolean) {
        if (!enabled || !notifier.canPost()) {
            alarms.cancel()
            // Forget the checkpoint too, so turning reminders back on later
            // starts from that moment instead of replaying what was missed.
            store.writeCheckpoints(lastCheckedAt = null, lastCheckedLocal = null, scheduledFor = null)
            return
        }

        val instant = now()
        val zoneId = zone()
        val nowLocal = LocalDateTime.ofInstant(instant, zoneId)

        val scheduledFor = store.scheduledFor
        val lastChecked = store.lastCheckedAt
        val lastLocal = store.lastCheckedLocal ?: lastChecked?.let { LocalDateTime.ofInstant(it, zoneId) }
        val effectiveNow = if (lastChecked != null && instant >= lastChecked && lastLocal != null) {
            maxOf(nowLocal, lastLocal)
        } else {
            nowLocal
        }
        // Only an alarm that was actually pending can be overdue. Without this
        // check, saving a subscription at 3pm would announce its 9am reminder.
        if (scheduledFor != null && scheduledFor <= instant && lastLocal != null) {
            ReminderPlanner
                .dueBetween(subscriptions, lastLocal, effectiveNow)
                // A reminder that arrives after its payment date is just noise.
                .filter { it.paymentDate >= nowLocal.toLocalDate() }
                .forEach(notifier::post)
        }

        val next = ReminderPlanner.nextDelivery(subscriptions, effectiveNow)?.atZone(zoneId)?.toInstant()
        if (next != null) alarms.schedule(next) else alarms.cancel()
        store.writeCheckpoints(lastCheckedAt = instant, lastCheckedLocal = effectiveNow, scheduledFor = next)
    }
}
