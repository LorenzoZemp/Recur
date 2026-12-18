package com.lorenzozemp.recur.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.lorenzozemp.recur.MainActivity
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.RecurApplication
import com.lorenzozemp.recur.widget.RecurWidgets
import com.lorenzozemp.recur.data.PreferencesStore
import com.lorenzozemp.recur.data.SubscriptionRepository
import com.lorenzozemp.recur.domain.DueReminder
import com.lorenzozemp.recur.domain.Subscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Sets Recur's wake-up with the system's inexact alarms, which need no
 * special permission.
 *
 * Two alarms are set for the same moment because each covers the other's
 * weakness: the windowed one is punctual (within ten minutes) but waits while
 * the phone is dozing, and the while-idle one works during doze but may run
 * up to an hour late. Whichever fires first shows the reminder; the second
 * finds nothing left to do.
 */
class SystemReminderAlarms(private val context: Context) : ReminderAlarms {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun schedule(at: Instant) {
        val millis = at.toEpochMilli()
        alarmManager.setWindow(AlarmManager.RTC_WAKEUP, millis, WINDOW.toMillis(), pendingIntent(REQUEST_WINDOWED))
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent(REQUEST_WHILE_IDLE))
    }

    override fun cancel() {
        alarmManager.cancel(pendingIntent(REQUEST_WINDOWED))
        alarmManager.cancel(pendingIntent(REQUEST_WHILE_IDLE))
    }

    private fun pendingIntent(requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        // Ten minutes is the shortest window Android honours.
        val WINDOW: Duration = Duration.ofMinutes(10)
        const val REQUEST_WINDOWED = 1
        const val REQUEST_WHILE_IDLE = 2
    }
}

/** Posts reminders as notifications on their own channel. */
class SystemReminderNotifier(private val context: Context) : ReminderNotifier {
    private val manager = NotificationManagerCompat.from(context)

    @Volatile
    private var channelCreated = false

    private fun ensureChannel() {
        if (channelCreated) return
        synchronized(this) {
            if (channelCreated) return
            // Creating a channel that already exists does nothing, so this is safe on every launch.
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = context.getString(R.string.reminder_channel_description) }
            )
            channelCreated = true
        }
    }

    /** False when notifications are off for the app, or the person muted just this channel. */
    override fun canPost(): Boolean {
        ensureChannel()
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun post(reminder: DueReminder) {
        if (!canPost()) return
        val open = PendingIntent.getActivity(
            context,
            reminder.subscriptionId.hashCode(),
            MainActivity.openSubscriptionIntent(context, reminder.subscriptionId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_recur)
            .setColor(context.getColor(R.color.recur_olive))
            .setContentTitle(reminder.name)
            .setContentText(body(reminder))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // One notification per subscription: a newer reminder replaces an unread older one.
        try {
            manager.notify(reminder.subscriptionId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check above and this call; nothing to show.
        }
    }

    override fun clearAll() = manager.cancelAll()

    /**
     * Counted from the day the reminder is shown, not from its schedule. An
     * inexact alarm or a phone that was switched off can deliver "1 day before"
     * on the payment day itself, and it should then say "today".
     */
    private fun body(reminder: DueReminder): String {
        val days = ChronoUnit.DAYS.between(LocalDate.now(), reminder.paymentDate).toInt()
        return when {
            days <= 0 -> context.getString(R.string.reminder_body_today)
            days == 1 -> context.getString(R.string.reminder_body_tomorrow)
            else -> context.resources.getQuantityString(R.plurals.reminder_body_in_days, days, days)
        }
    }

    private companion object {
        const val CHANNEL_ID = "renewal_reminders"
    }
}

/** Remembers the engine's checkpoints in a small private file. */
class PrefsReminderStateStore(context: Context) : ReminderStateStore {
    private val prefs = context.getSharedPreferences("reminder_state", Context.MODE_PRIVATE)

    override var lastCheckedAt: Instant?
        get() = prefs.instant(KEY_LAST_CHECKED)
        set(value) = prefs.edit { putInstant(KEY_LAST_CHECKED, value) }

    override var lastCheckedLocal: LocalDateTime?
        get() = prefs.getString(KEY_LAST_CHECKED_LOCAL, null)?.let {
            runCatching { LocalDateTime.parse(it) }.getOrNull()
        }
        set(value) = prefs.edit {
            if (value == null) remove(KEY_LAST_CHECKED_LOCAL) else putString(KEY_LAST_CHECKED_LOCAL, value.toString())
        }

    override var scheduledFor: Instant?
        get() = prefs.instant(KEY_SCHEDULED_FOR)
        set(value) = prefs.edit { putInstant(KEY_SCHEDULED_FOR, value) }

    override fun writeCheckpoints(
        lastCheckedAt: Instant?,
        lastCheckedLocal: LocalDateTime?,
        scheduledFor: Instant?,
    ) {
        prefs.edit {
            putInstant(KEY_LAST_CHECKED, lastCheckedAt)
            if (lastCheckedLocal == null) {
                remove(KEY_LAST_CHECKED_LOCAL)
            } else {
                putString(KEY_LAST_CHECKED_LOCAL, lastCheckedLocal.toString())
            }
            putInstant(KEY_SCHEDULED_FOR, scheduledFor)
        }
    }

    private fun android.content.SharedPreferences.instant(key: String): Instant? =
        if (contains(key)) Instant.ofEpochMilli(getLong(key, 0)) else null

    private fun android.content.SharedPreferences.Editor.putInstant(key: String, value: Instant?) {
        if (value == null) remove(key) else putLong(key, value.toEpochMilli())
    }

    private companion object {
        const val KEY_LAST_CHECKED = "lastCheckedAt"
        const val KEY_LAST_CHECKED_LOCAL = "lastCheckedLocal"
        const val KEY_SCHEDULED_FOR = "scheduledFor"
    }
}

/**
 * The app's real [ReminderScheduling]: the engine plus the saved data it
 * needs when it runs without the UI.
 */
class AlarmReminderScheduler(
    private val engine: ReminderEngine,
    private val repository: SubscriptionRepository,
    private val preferences: PreferencesStore,
) : ReminderScheduling {
    override fun canPostReminders(): Boolean = engine.canPostReminders()

    // The app and the alarm receivers can both ask at once. Taking turns means
    // a receiver always plans from the data as it is when its turn comes, and
    // never sets the alarm from a list that was read before a newer save.
    private val turn = Mutex()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun reconcile(subscriptions: List<Subscription>, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            turn.withLock { engine.sync(subscriptions, enabled) }
        }

    override fun clearDelivered() {
        ioScope.launch { engine.clearDelivered() }
    }

    /** For the receivers, which have no view model to hand them the current data. */
    suspend fun syncFromStorage() = withContext(Dispatchers.IO) {
        turn.withLock {
            val enabled = preferences.preferences.first().remindersEnabled
            val subscriptions = if (enabled) repository.all() else emptyList()
            engine.sync(subscriptions, enabled)
        }
    }
}

/** Runs when the reminder alarm goes off. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.syncReminders(goAsync())
}

/** Runs after a restart, an app update, or a clock or time-zone change. */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Exported is false so only the system can deliver these protected broadcasts,
        // and we keep the action allowlist as defense-in-depth.
        if (intent.action !in handledActions) return
        context.syncReminders(goAsync())
    }

    private val handledActions = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
    )
}

private fun Context.syncReminders(pending: BroadcastReceiver.PendingResult) {
    val app = applicationContext as RecurApplication
    // goAsync keeps the process alive for the few milliseconds the database read takes.
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            withTimeoutOrNull(8_000L) {
                val scheduler = app.container.reminderScheduler
                runCatching { scheduler.syncFromStorage() }
                    .onFailure { if (it is CancellationException) throw it }
                // The same events (a restart, a new day, a clock change) leave the widgets out of date too.
                runCatching { RecurWidgets.updateAll(app) }
                    .onFailure { if (it is CancellationException) throw it }
            }
        } finally {
            pending.finish()
        }
    }
}
