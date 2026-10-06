package com.lorenzozemp.recur.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.ReminderTime
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.Subscription
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Checks that a subscription comes back from the real database exactly as it went in. */
@RunWith(AndroidJUnit4::class)
class RoomSubscriptionRepositoryTest {
    private val database = RecurDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val repository = RoomSubscriptionRepository(database.subscriptions())

    @After fun close() = database.close()

    @Test fun everyFieldRoundTripsAndSavingAgainReplaces() = runBlocking {
        val subscription = Subscription(
            name = "Gym 🏋️",
            frequency = PaymentFrequency.HalfYearly,
            emoji = "👨‍👩‍👧‍👦",
            price = 1.234,
            startDate = LocalDate.of(2024, 2, 29),
            reminderTiming = RenewalReminderTiming.ThreeDaysBefore,
            reminderTime = ReminderTime(18, 15),
        )

        repository.save(subscription)
        assertEquals(listOf(subscription), repository.subscriptions.first())

        val edited = subscription.copy(price = 20.0, reminderTiming = RenewalReminderTiming.Off)
        repository.save(edited)
        assertEquals(listOf(edited), repository.all())

        repository.delete(subscription.id)
        assertTrue(repository.all().isEmpty())
    }
}
