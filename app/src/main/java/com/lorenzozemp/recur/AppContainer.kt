package com.lorenzozemp.recur

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lorenzozemp.recur.data.DataStorePreferencesStore
import com.lorenzozemp.recur.data.EnvironmentSource
import com.lorenzozemp.recur.data.PreferencesStore
import com.lorenzozemp.recur.data.RecurDatabase
import com.lorenzozemp.recur.data.RoomSubscriptionRepository
import com.lorenzozemp.recur.data.SubscriptionRepository
import com.lorenzozemp.recur.data.SystemEnvironmentSource
import com.lorenzozemp.recur.reminders.NoReminders
import com.lorenzozemp.recur.reminders.ReminderScheduling
import com.lorenzozemp.recur.ui.RecurViewModel

/**
 * The app's long-lived objects, created once and handed to whoever needs
 * them. There are no global singletons: anything that wants the repository
 * is given it, which is also what lets tests pass in fakes.
 */
class AppContainer(context: Context) {
    private val database by lazy { RecurDatabase.create(context) }

    val repository: SubscriptionRepository by lazy { RoomSubscriptionRepository(database.subscriptions()) }
    val preferences: PreferencesStore by lazy { DataStorePreferencesStore(context) }
    val environment: EnvironmentSource by lazy { SystemEnvironmentSource(context) }
    val reminders: ReminderScheduling by lazy { NoReminders }

    val viewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RecurViewModel(repository, preferences, environment, reminders, createSavedStateHandle())
        }
    }
}

class RecurApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
