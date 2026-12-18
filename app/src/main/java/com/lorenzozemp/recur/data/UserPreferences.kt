package com.lorenzozemp.recur.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lorenzozemp.recur.domain.CurrencyChoices
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Light, dark, or whatever the phone is set to. */
enum class AppAppearance(val storageKey: String) {
    System("system"),
    Light("light"),
    Dark("dark");

    companion object {
        fun fromStorageKey(key: String?): AppAppearance = entries.firstOrNull { it.storageKey == key } ?: System
    }
}

/** Which bottom corner the toolbar sits in on unfolded phones and tablets. */
enum class ToolbarSide(val storageKey: String) {
    Left("left"),
    Right("right");

    companion object {
        fun fromStorageKey(key: String?): ToolbarSide = entries.firstOrNull { it.storageKey == key } ?: Right
    }
}

/** The app-wide settings, as one value so screens always see a consistent set. */
data class UserPreferences(
    val appearance: AppAppearance = AppAppearance.System,
    val sortOrder: SubscriptionSortOrder = SubscriptionSortOrder.NextPayment,
    /** Off until the person turns reminders on and grants notification permission. */
    val remindersEnabled: Boolean = false,
    /** When true the palette follows the wallpaper and the paper texture is hidden. */
    val useWallpaperColors: Boolean = false,
    /** Only used on wide screens; phones keep the toolbar centred. */
    val toolbarSide: ToolbarSide = ToolbarSide.Right,
    /** Null means "Auto": the currency of the phone's region. */
    val currencyCode: String? = null,
)

interface PreferencesStore {
    val preferences: Flow<UserPreferences>
    suspend fun setAppearance(appearance: AppAppearance)
    suspend fun setSortOrder(sortOrder: SubscriptionSortOrder)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setUseWallpaperColors(enabled: Boolean)
    suspend fun setToolbarSide(side: ToolbarSide)
    suspend fun setCurrencyCode(code: String?)
}

private val Context.recurDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStorePreferencesStore(private val dataStore: DataStore<Preferences>) : PreferencesStore {
    constructor(context: Context) : this(context.recurDataStore)

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { stored ->
            UserPreferences(
                appearance = AppAppearance.fromStorageKey(stored[Keys.appearance]),
                sortOrder = SubscriptionSortOrder.fromStorageKey(stored[Keys.sortOrder]),
                remindersEnabled = stored[Keys.remindersEnabled] ?: false,
                useWallpaperColors = stored[Keys.useWallpaperColors] ?: false,
                toolbarSide = ToolbarSide.fromStorageKey(stored[Keys.toolbarSide]),
                // A code Recur no longer offers reads as Auto rather than failing.
                currencyCode = CurrencyChoices.find(stored[Keys.currencyCode])?.currencyCode,
            )
        }
        .distinctUntilChanged()

    override suspend fun setAppearance(appearance: AppAppearance) {
        dataStore.edit { it[Keys.appearance] = appearance.storageKey }
    }

    override suspend fun setSortOrder(sortOrder: SubscriptionSortOrder) {
        dataStore.edit { it[Keys.sortOrder] = sortOrder.storageKey }
    }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.remindersEnabled] = enabled }
    }

    override suspend fun setUseWallpaperColors(enabled: Boolean) {
        dataStore.edit { it[Keys.useWallpaperColors] = enabled }
    }

    override suspend fun setToolbarSide(side: ToolbarSide) {
        dataStore.edit { it[Keys.toolbarSide] = side.storageKey }
    }

    override suspend fun setCurrencyCode(code: String?) {
        dataStore.edit { if (code == null) it.remove(Keys.currencyCode) else it[Keys.currencyCode] = code }
    }

    // These names are the stored format; renaming one would reset that setting.
    private object Keys {
        val appearance = stringPreferencesKey("appearance")
        val sortOrder = stringPreferencesKey("subscriptionSortOrder")
        val remindersEnabled = booleanPreferencesKey("renewalRemindersEnabled")
        val useWallpaperColors = booleanPreferencesKey("useWallpaperColors")
        val toolbarSide = stringPreferencesKey("toolbarSide")
        val currencyCode = stringPreferencesKey("currencyCode")
    }
}
