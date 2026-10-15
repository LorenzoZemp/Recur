package com.lorenzozemp.recur.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.lorenzozemp.recur.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps the home-screen widgets showing the right thing.
 *
 * A widget is a picture the launcher holds on to; nothing redraws it unless
 * Recur asks. It needs asking when the subscriptions or settings change, and
 * once a day, because "Tomorrow" becomes "Today" at midnight and the month's
 * total starts again on the 1st.
 */
object RecurWidgets {
    private val widgets = listOf(PaymentsWidget(), PillWidget(), ArchWidget(), CloverWidget(), CalendarWidget())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Redraws every placed widget, and books tomorrow's redraw if there are any. */
    suspend fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = GlanceAppWidgetManager(app)
        val hasWidgets = widgets.any { manager.getGlanceIds(it.javaClass).isNotEmpty() }
        if (hasWidgets) widgets.forEach { it.updateAll(app) }
        scheduleMidnightUpdate(app, enabled = hasWidgets)
    }

    /**
     * Gives the widget picker a real picture of each widget. Android limits
     * how often an app may do this, so it is done once per installed version.
     */
    private suspend fun publishPreviews(context: Context) {
        // Pushed previews need Android 15 (API 35); older versions show the picker's default.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val store = context.getSharedPreferences("widget_previews", Context.MODE_PRIVATE)
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        if (store.getLong(PublishedVersionKey, -1) == version) return
        val manager = GlanceAppWidgetManager(context)
        // Android may refuse when asked too often; if so, try again next launch.
        val published = runCatching {
            receivers.all { manager.setWidgetPreviews(it) == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS }
        }.getOrDefault(false)
        if (published) store.edit().putLong(PublishedVersionKey, version).apply()
    }

    private const val PublishedVersionKey = "published_version"
    private val receivers = listOf(
        PaymentsWidgetReceiver::class, PillWidgetReceiver::class, ArchWidgetReceiver::class,
        CloverWidgetReceiver::class, CalendarWidgetReceiver::class,
    )

    /**
     * Follows the saved data for as long as the app's process lives. Only
     * Recur itself changes that data, so this catches every change.
     */
    fun keepCurrent(context: Context, container: AppContainer) {
        scope.launch { publishPreviews(context.applicationContext) }
        scope.launch {
            combine(
                container.repository.subscriptions,
                container.preferences.preferences,
                container.environment.environment,
            ) { _, _, _ -> }.collectLatest {
                // Saving a subscription can write more than once; redraw after it settles.
                delay(300)
                updateAll(context)
            }
        }
    }

    private fun scheduleMidnightUpdate(context: Context, enabled: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!enabled) {
            alarms.cancel(intent)
            return
        }
        val zone = ZoneId.systemDefault()
        val justAfterMidnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).plusSeconds(5).toInstant()
        // Inexact and not waking the phone: the widget only has to be right
        // by the time someone looks at it, so this needs no special permission.
        alarms.set(AlarmManager.RTC, justAfterMidnight.toEpochMilli(), intent)
    }
}

/** Runs just after midnight to move the widgets on to the new day. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                RecurWidgets.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
