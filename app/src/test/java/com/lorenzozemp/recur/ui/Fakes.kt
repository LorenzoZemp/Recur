package com.lorenzozemp.recur.ui

import android.app.Activity
import com.lorenzozemp.recur.billing.TipEvent
import com.lorenzozemp.recur.billing.TipJar
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.AppEnvironment
import com.lorenzozemp.recur.data.EnvironmentSource
import com.lorenzozemp.recur.data.PreferencesStore
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.data.SubscriptionRepository
import com.lorenzozemp.recur.data.UserPreferences
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import com.lorenzozemp.recur.reminders.ReminderScheduling
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID

class FakeRepository(initial: List<Subscription> = emptyList()) : SubscriptionRepository {
    override val subscriptions = MutableStateFlow(initial)
    var failNextWrite = false
    /** Runs before each one-off read, so a test can hold a read back and let other work overtake it. */
    var beforeRead: (suspend () -> Unit)? = null

    override suspend fun all(): List<Subscription> {
        beforeRead?.invoke()
        return subscriptions.value
    }

    override suspend fun save(subscription: Subscription) {
        failIfAsked()
        subscriptions.update { list -> list.filter { it.id != subscription.id } + subscription }
    }

    override suspend fun delete(id: UUID) {
        failIfAsked()
        subscriptions.update { list -> list.filter { it.id != id } }
    }

    private fun failIfAsked() {
        if (failNextWrite) {
            failNextWrite = false
            throw IOException("disk full")
        }
    }
}

class FakePreferences(initial: UserPreferences = UserPreferences()) : PreferencesStore {
    override val preferences = MutableStateFlow(initial)
    override suspend fun setAppearance(appearance: AppAppearance) = preferences.update { it.copy(appearance = appearance) }
    override suspend fun setSortOrder(sortOrder: SubscriptionSortOrder) = preferences.update { it.copy(sortOrder = sortOrder) }
    override suspend fun setRemindersEnabled(enabled: Boolean) = preferences.update { it.copy(remindersEnabled = enabled) }
    override suspend fun setUseWallpaperColors(enabled: Boolean) = preferences.update { it.copy(useWallpaperColors = enabled) }
    override suspend fun setToolbarSide(side: ToolbarSide) = preferences.update { it.copy(toolbarSide = side) }
    override suspend fun setCurrencyCode(code: String?) = preferences.update { it.copy(currencyCode = code) }
}

class FakeEnvironment(today: LocalDate, locale: Locale = Locale.forLanguageTag("en-AU")) : EnvironmentSource {
    override val environment = MutableStateFlow(AppEnvironment(today, locale, DayOfWeek.MONDAY, ZoneOffset.UTC))
    var refreshCount = 0
    override fun refresh() { refreshCount++ }
    fun setToday(today: LocalDate) = environment.update { it.copy(today = today) }
}

/** Records what the view model asked the reminder system to do. */
class RecordingReminders(var permitted: Boolean = true) : ReminderScheduling {
    data class Call(val names: List<String>, val enabled: Boolean)
    val calls = mutableListOf<Call>()
    var clearedDelivered = 0
    var failNext = false

    override fun canPostReminders() = permitted

    override suspend fun reconcile(subscriptions: List<Subscription>, enabled: Boolean) {
        if (failNext) {
            failNext = false
            throw IllegalStateException("alarm service unavailable")
        }
        calls += Call(subscriptions.map { it.name }.sorted(), enabled)
    }

    override fun clearDelivered() { clearedDelivered++ }
}

/** A tip jar the test sets a price on and sends purchase results through. */
class FakeTipJar : TipJar {
    override val price = MutableStateFlow<String?>(null)
    override val events = MutableSharedFlow<TipEvent>(extraBufferCapacity = 4)
    var refreshCount = 0
    override fun buy(activity: Activity) = Unit
    override fun refresh() { refreshCount++ }
}
