package com.lorenzozemp.recur

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.work.Configuration
import com.lorenzozemp.recur.billing.PlayTipJar
import com.lorenzozemp.recur.billing.TipJar
import com.lorenzozemp.recur.data.DataStorePreferencesStore
import com.lorenzozemp.recur.data.EnvironmentSource
import com.lorenzozemp.recur.data.PreferencesStore
import com.lorenzozemp.recur.data.RecurDatabase
import com.lorenzozemp.recur.data.RoomSubscriptionRepository
import com.lorenzozemp.recur.data.SubscriptionRepository
import com.lorenzozemp.recur.data.SystemEnvironmentSource
import com.lorenzozemp.recur.reminders.AlarmReminderScheduler
import com.lorenzozemp.recur.reminders.PrefsReminderStateStore
import com.lorenzozemp.recur.reminders.ReminderEngine
import com.lorenzozemp.recur.reminders.SystemReminderAlarms
import com.lorenzozemp.recur.reminders.SystemReminderNotifier
import com.lorenzozemp.recur.reminders.ReminderScheduling
import com.lorenzozemp.recur.ui.RecurViewModel
import com.lorenzozemp.recur.widget.RecurWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope

/**
 * The app's long-lived objects, created once and handed to whoever needs
 * them. There are no global singletons: anything that wants the repository
 * is given it, which is also what lets tests pass in fakes.
 */
class AppContainer(context: Context) {
    private val context = context.applicationContext

    private val database by lazy { RecurDatabase.create(this.context) }

    val repository: SubscriptionRepository by lazy { RoomSubscriptionRepository(database.subscriptions()) }
    val preferences: PreferencesStore by lazy { DataStorePreferencesStore(this.context) }
    val environment: EnvironmentSource by lazy { SystemEnvironmentSource(this.context) }
    val reminderScheduler: AlarmReminderScheduler by lazy {
        AlarmReminderScheduler(
            engine = ReminderEngine(
                alarms = SystemReminderAlarms(this.context),
                notifier = SystemReminderNotifier(this.context),
                store = PrefsReminderStateStore(this.context),
            ),
            repository = repository,
            preferences = preferences,
        )
    }
    val reminders: ReminderScheduling get() = reminderScheduler

    // Lives as long as the app, so a purchase finishing after Settings closes is still consumed.
    private val appScope: CoroutineScope = MainScope()
    val tipJar: TipJar by lazy { PlayTipJar(this.context, appScope) }

    val viewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RecurViewModel(
                repository = repository,
                preferences = preferences,
                environmentSource = environment,
                reminders = reminders,
                tipJar = tipJar,
                savedState = createSavedStateHandle(),
                computeDispatcher = Dispatchers.Default,
                ioDispatcher = Dispatchers.IO,
            )
        }
    }
}

class RecurApplication : Application(), Configuration.Provider {
    val container: AppContainer by lazy { AppContainer(this) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        // Redraws the home-screen widgets whenever what they show changes.
        RecurWidgets.keepCurrent(this, container)
    }
}
