package com.lorenzozemp.recur.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.text.util.LocalePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The outside facts every calculation depends on: what day it is and how the
 * person's region writes dates and money.
 */
data class AppEnvironment(
    val today: LocalDate,
    val locale: Locale,
    val firstDayOfWeek: DayOfWeek,
    val zone: ZoneId,
)

interface EnvironmentSource {
    val environment: StateFlow<AppEnvironment>

    /** Re-reads the date and region, for moments a broadcast may have been missed. */
    fun refresh()
}

/**
 * Follows the real clock and region. It listens for midnight, clock, time-zone
 * and language changes so "today" moves on even while the app stays open.
 */
class SystemEnvironmentSource(context: Context) : EnvironmentSource {
    private val state = MutableStateFlow(read())
    override val environment: StateFlow<AppEnvironment> = state.asStateFlow()

    init {
        val changes = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        // Registered on the application, so it lives exactly as long as the process.
        context.applicationContext.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = refresh()
            },
            changes,
            Context.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun refresh() {
        state.value = read()
    }

    private fun read(): AppEnvironment {
        val locale = Locale.getDefault(Locale.Category.FORMAT)
        val zone = ZoneId.systemDefault()
        return AppEnvironment(
            today = LocalDate.now(zone),
            locale = locale,
            firstDayOfWeek = firstDayOfWeek(locale),
            zone = zone,
        )
    }

    /** Honours the "First day of week" choice in the phone's regional settings. */
    private fun firstDayOfWeek(locale: Locale): DayOfWeek =
        when (LocalePreferences.getFirstDayOfWeek(locale)) {
            LocalePreferences.FirstDayOfWeek.MONDAY -> DayOfWeek.MONDAY
            LocalePreferences.FirstDayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
            LocalePreferences.FirstDayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
            LocalePreferences.FirstDayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
            LocalePreferences.FirstDayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
            LocalePreferences.FirstDayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
            LocalePreferences.FirstDayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
            else -> WeekFields.of(locale).firstDayOfWeek
        }
}
