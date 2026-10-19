package com.lorenzozemp.recur

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.Subscription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.lorenzozemp.recur.domain.ReminderTime
import java.time.LocalDate
import java.time.LocalTime

/**
 * Replaces everything with the six sample subscriptions from the design
 * wireframe, so screenshots can be compared with it side by side.
 *
 * This file lives in the debug source set, so it is not part of a release
 * build. Run it with:
 * adb shell am broadcast -n com.lorenzozemp.recur/.DebugSeedReceiver
 * Add `--ez clear true` to end with an empty app instead, or
 * `--ei reminderInMinutes 2` to add a subscription due today whose reminder
 * is that many minutes away, for checking notifications, or
 * `--ez endDates true` to add a loan that has ended and a course with three
 * weekly payments left, or `--ez showcase true` for a fuller, more varied
 * list (rent, bills and subscriptions) used for Play Store screenshots.
 */
class DebugSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repository = (context.applicationContext as RecurApplication).container.repository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            repository.all().forEach { repository.delete(it.id) }
            if (!intent.getBooleanExtra("clear", false)) {
                val list = if (intent.getBooleanExtra("showcase", false)) showcase() else samples
                list.forEach { repository.save(it) }
            }
            val minutes = intent.getIntExtra("reminderInMinutes", -1)
            if (minutes >= 0) {
                val time = LocalTime.now().plusMinutes(minutes.toLong())
                repository.save(
                    Subscription(
                        name = "Reminder test", frequency = PaymentFrequency.Monthly, emoji = "🔔", price = 1.0,
                        startDate = LocalDate.now(), reminderTime = ReminderTime(time.hour, time.minute),
                    )
                )
            }
            if (intent.getBooleanExtra("endDates", false)) {
                val today = LocalDate.now()
                repository.save(
                    Subscription(
                        name = "Car loan", frequency = PaymentFrequency.Monthly, emoji = "🚗", price = 310.0,
                        startDate = today.minusMonths(14), endDate = today.minusMonths(2),
                    )
                )
                repository.save(
                    Subscription(
                        name = "Course", frequency = PaymentFrequency.Weekly, emoji = "🎓", price = 40.0,
                        startDate = today.minusWeeks(5).plusDays(2), endDate = today.plusWeeks(3),
                    )
                )
            }
            (context.applicationContext as RecurApplication).container.reminderScheduler.syncFromStorage()
            pending.finish()
        }
    }

    private val samples = listOf(
        Subscription(name = "Spotify", frequency = PaymentFrequency.Monthly, emoji = "🎵", price = 13.99, startDate = LocalDate.of(2025, 3, 8)),
        Subscription(name = "iCloud+", frequency = PaymentFrequency.Monthly, emoji = "☁️", price = 4.49, startDate = LocalDate.of(2024, 11, 10)),
        Subscription(name = "Gym", frequency = PaymentFrequency.Weekly, emoji = "🏋️", price = 18.5, startDate = LocalDate.of(2026, 8, 3)),
        Subscription(name = "Netflix", frequency = PaymentFrequency.Monthly, emoji = "🎬", price = 22.99, startDate = LocalDate.of(2025, 3, 18)),
        Subscription(name = "Game Pass", frequency = PaymentFrequency.Monthly, emoji = "🎮", price = 15.95, startDate = LocalDate.of(2026, 6, 21)),
        Subscription(name = "The Paper", frequency = PaymentFrequency.Monthly, emoji = "📰", price = 9.99, startDate = LocalDate.of(2026, 1, 26)),
    )

    // Dates are relative to today so the store screenshots always show a
    // busy, current-looking month whenever they are retaken.
    private fun showcase(): List<Subscription> {
        val today = LocalDate.now()
        fun day(offset: Long) = today.plusDays(offset).minusMonths(6)
        return listOf(
            Subscription(name = "Rent", frequency = PaymentFrequency.Monthly, emoji = "🏠", price = 1850.0, startDate = day(3)),
            Subscription(name = "Spotify", frequency = PaymentFrequency.Monthly, emoji = "🎵", price = 13.99, startDate = day(1)),
            Subscription(name = "Phone plan", frequency = PaymentFrequency.Monthly, emoji = "📱", price = 45.0, startDate = day(6)),
            Subscription(name = "Gym", frequency = PaymentFrequency.Fortnightly, emoji = "🏋️", price = 34.9, startDate = today.minusWeeks(10).plusDays(2)),
            Subscription(name = "Netflix", frequency = PaymentFrequency.Monthly, emoji = "🎬", price = 22.99, startDate = day(9)),
            Subscription(name = "Electricity", frequency = PaymentFrequency.Quarterly, emoji = "⚡", price = 286.4, startDate = day(12)),
            Subscription(name = "iCloud+", frequency = PaymentFrequency.Monthly, emoji = "☁️", price = 4.49, startDate = day(15)),
            Subscription(name = "Car insurance", frequency = PaymentFrequency.Yearly, emoji = "🚗", price = 912.0, startDate = today.plusDays(19).minusYears(1)),
            Subscription(name = "Game Pass", frequency = PaymentFrequency.Monthly, emoji = "🎮", price = 15.95, startDate = day(21)),
            Subscription(name = "Internet", frequency = PaymentFrequency.Monthly, emoji = "🌐", price = 89.0, startDate = day(24)),
        )
    }
}
