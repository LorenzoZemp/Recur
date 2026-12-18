package com.lorenzozemp.recur.reminders

import com.lorenzozemp.recur.domain.DueReminder
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.date
import com.lorenzozemp.recur.domain.testSubscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The one-alarm reminder loop: what it shows, and when it next wakes. */
class ReminderEngineTest {
    private val melbourne = ZoneId.of("Australia/Melbourne")
    private var zone: ZoneId = melbourne
    private var now: Instant = at(2026, 10, 6, 12, 0)

    private val alarms = object : ReminderAlarms {
        var scheduled: Instant? = null
        override fun schedule(at: Instant) { scheduled = at }
        override fun cancel() { scheduled = null }
    }
    private val notifier = object : ReminderNotifier {
        var permitted = true
        val posted = mutableListOf<DueReminder>()
        override fun canPost() = permitted
        override fun post(reminder: DueReminder) { posted += reminder }
        override fun clearAll() = Unit
    }
    private val store = object : ReminderStateStore {
        override var lastCheckedAt: Instant? = null
        override var lastCheckedLocal: LocalDateTime? = null
        override var scheduledFor: Instant? = null
    }
    private val engine = ReminderEngine(alarms, notifier, store, now = { now }, zone = { zone })

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int, zoneId: ZoneId = melbourne): Instant =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zoneId).toInstant()

    private val spotify = testSubscription(name = "Spotify", startDate = date(2025, 3, 8))
    private val netflix = testSubscription(
        name = "Netflix", startDate = date(2025, 3, 18), reminderTiming = RenewalReminderTiming.OneDayBefore,
    )

    @Test fun turningRemindersOnSetsTheAlarmForTheNextOneAndShowsNothing() {
        engine.sync(listOf(spotify, netflix), enabled = true)

        assertEquals(at(2026, 10, 8, 9, 0), alarms.scheduled)
        assertEquals(alarms.scheduled, store.scheduledFor)
        assertTrue(notifier.posted.isEmpty())
    }

    @Test fun whenTheAlarmFiresTheReminderIsShownAndTheNextOneIsSet() {
        engine.sync(listOf(spotify, netflix), enabled = true)

        now = at(2026, 10, 8, 9, 4)
        engine.sync(listOf(spotify, netflix), enabled = true)

        assertEquals(listOf("Spotify"), notifier.posted.map { it.name })
        assertEquals(at(2026, 10, 17, 9, 0), alarms.scheduled)
    }

    @Test fun firingTwiceForTheSameMomentShowsTheReminderOnce() {
        engine.sync(listOf(spotify), enabled = true)
        now = at(2026, 10, 8, 9, 4)

        // The punctual alarm and its while-idle backup both arrive.
        engine.sync(listOf(spotify), enabled = true)
        engine.sync(listOf(spotify), enabled = true)

        assertEquals(1, notifier.posted.size)
    }

    @Test fun twoAlarmsArrivingAtTheSameInstantShowTheReminderOnce() {
        // The two alarms are usually delivered together, and each is handled on
        // its own background thread. A slow notifier keeps the first one busy
        // for long enough that the second would overlap it.
        val posted = java.util.concurrent.atomic.AtomicInteger()
        val slowNotifier = object : ReminderNotifier {
            override fun canPost() = true
            override fun post(reminder: DueReminder) {
                posted.incrementAndGet()
                Thread.sleep(150)
            }
            override fun clearAll() = Unit
        }
        val engine = ReminderEngine(alarms, slowNotifier, store, now = { now }, zone = { zone })
        engine.sync(listOf(spotify), enabled = true)
        now = at(2026, 10, 8, 9, 4)

        val start = java.util.concurrent.CountDownLatch(1)
        val threads = List(2) {
            Thread {
                start.await()
                engine.sync(listOf(spotify), enabled = true)
            }.apply { start() }
        }
        start.countDown()
        threads.forEach { it.join() }

        assertEquals(1, posted.get())
    }

    @Test fun savingASubscriptionNeverAnnouncesAReminderWhoseTimeHasPassed() {
        engine.sync(listOf(netflix), enabled = true)

        // Added at 3pm on its payment day, hours after its 9am reminder time.
        now = at(2026, 10, 6, 15, 0)
        val addedToday = testSubscription(name = "Added today", startDate = date(2026, 10, 6))
        engine.sync(listOf(netflix, addedToday), enabled = true)

        assertTrue(notifier.posted.isEmpty())
        assertEquals(at(2026, 10, 17, 9, 0), alarms.scheduled)
    }

    @Test fun afterARestartAMissedReminderIsShownOnlyWhileItsPaymentIsStillAhead() {
        val weekBefore = testSubscription(
            name = "Insurance", startDate = date(2025, 10, 20), frequency = com.lorenzozemp.recur.domain.PaymentFrequency.Yearly,
            reminderTiming = RenewalReminderTiming.OneWeekBefore,
        )
        engine.sync(listOf(spotify, weekBefore), enabled = true)
        assertEquals(at(2026, 10, 8, 9, 0), alarms.scheduled)

        // The phone was off from the 7th to the 15th. Android dropped the alarm.
        alarms.scheduled = null
        now = at(2026, 10, 15, 20, 0)
        engine.sync(listOf(spotify, weekBefore), enabled = true)

        // Spotify's payment on the 8th has come and gone; the insurance on the 20th has not.
        assertEquals(listOf("Insurance"), notifier.posted.map { it.name })
        assertEquals(at(2026, 11, 8, 9, 0), alarms.scheduled)
    }

    @Test fun turningRemindersOffCancelsTheAlarmAndForgetsWhatWasMissed() {
        engine.sync(listOf(spotify), enabled = true)

        engine.sync(listOf(spotify), enabled = false)
        assertNull(alarms.scheduled)
        assertNull(store.scheduledFor)

        // Back on a month later: nothing from the gap is replayed.
        now = at(2026, 11, 20, 12, 0)
        engine.sync(listOf(spotify), enabled = true)
        assertTrue(notifier.posted.isEmpty())
        assertEquals(at(2026, 12, 8, 9, 0), alarms.scheduled)
    }

    @Test fun withNotificationsBlockedNoAlarmIsKept() {
        notifier.permitted = false
        engine.sync(listOf(spotify), enabled = true)
        assertNull(alarms.scheduled)
        assertTrue(notifier.posted.isEmpty())
    }

    @Test fun withNothingToRemindAboutTheAlarmIsCancelled() {
        engine.sync(listOf(spotify), enabled = true)
        engine.sync(emptyList(), enabled = true)
        assertNull(alarms.scheduled)
        assertNull(store.scheduledFor)
    }

    @Test fun nineOClockFollowsThePhoneToANewTimeZone() {
        engine.sync(listOf(spotify), enabled = true)

        // Landing in Perth, three hours behind: the reminder is still 9:00 on the 8th, local time.
        zone = ZoneId.of("Australia/Perth")
        engine.sync(listOf(spotify), enabled = true)

        assertEquals(at(2026, 10, 8, 9, 0, zone), alarms.scheduled)
        assertTrue(notifier.posted.isEmpty())
    }

    @Test fun flyingWestAfterNineOClockDoesNotReplayTodaysReminder() {
        engine.sync(listOf(spotify), enabled = true)

        // 9:04 in Melbourne: today's reminder fires and next month's is scheduled.
        now = at(2026, 10, 8, 9, 4)
        engine.sync(listOf(spotify), enabled = true)
        assertEquals(listOf("Spotify"), notifier.posted.map { it.name })

        // An hour later, landing in Perth (7:04 local): still before 9:00 locally,
        // yet today's reminder must not be scheduled or posted a second time.
        now = at(2026, 10, 8, 10, 4)
        zone = ZoneId.of("Australia/Perth")
        engine.sync(listOf(spotify), enabled = true)
        assertEquals(at(2026, 11, 8, 9, 0, zone), alarms.scheduled)

        // 9:05 in Perth: nothing else fires for October 8.
        now = at(2026, 10, 8, 9, 5, zone)
        engine.sync(listOf(spotify), enabled = true)
        assertEquals(listOf("Spotify"), notifier.posted.map { it.name })
    }
}
