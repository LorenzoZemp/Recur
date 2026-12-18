package com.lorenzozemp.recur.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.lorenzozemp.recur.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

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
    private val previewsPublished = AtomicBoolean(false)

    /**
     * Redraws every placed widget, books tomorrow's redraw if there are any,
     * and puts back any picker previews Android has dropped.
     */
    suspend fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = GlanceAppWidgetManager(app)
        val placed = widgets.map { it to manager.getGlanceIds(it.javaClass) }
            .filter { it.second.isNotEmpty() }
        if (placed.isNotEmpty()) {
            coroutineScope {
                placed.forEach { (widget, ids) ->
                    ids.forEach { id -> launch { widget.update(app, id) } }
                }
            }
        }
        scheduleMidnightUpdate(app, enabled = placed.isNotEmpty())
        publishPreviews(app)
    }

    /**
     * Gives the widget picker a live picture of each widget, drawn by the
     * widget's own code. Until this has happened, the picker shows the
     * fallback pictures set in each widget's `res/xml` file instead.
     *
     * Android quietly forgets these pictures whenever it reloads Recur's
     * widget list, which happens around the first launch after an install
     * or update. So every redraw asks which widgets have lost theirs and
     * sends only those, which keeps well under Android's rate limit.
     */
    private suspend fun publishPreviews(context: Context) {
        // Pushed previews need Android 15 (API 35); older versions only have the fallbacks.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        if (!previewsPublished.compareAndSet(false, true)) return
        val missing = AppWidgetManager.getInstance(context)
            .getInstalledProvidersForPackage(context.packageName, null)
            .filter { it.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN == 0 }
            .map { it.provider.className }
        if (missing.isEmpty()) return
        val manager = GlanceAppWidgetManager(context)
        receivers.filter { it.java.name in missing }.forEach {
            // Android may refuse when asked too often; the next launch tries again.
            runCatching { manager.setWidgetPreviews(it) }
        }
    }

    private val receivers = listOf(
        PaymentsWidgetReceiver::class, PillWidgetReceiver::class, ArchWidgetReceiver::class,
        CloverWidgetReceiver::class, CalendarWidgetReceiver::class,
    )

    /**
     * Follows the saved data for as long as the app's process lives. Only
     * Recur itself changes that data, so this catches every change.
     */
    fun keepCurrent(context: Context, container: AppContainer) {
        scope.launch {
            // Only watch fields that actually affect what widgets draw, so changing sort order,
            // toolbar side or reminder settings doesn't trigger unnecessary widget redraws.
            combine(
                container.repository.subscriptions,
                container.preferences.preferences
                    .map { Triple(it.appearance, it.useWallpaperColors, it.currencyCode) }
                    .distinctUntilChanged(),
                container.environment.environment
                    .map { Triple(it.today, it.locale, it.firstDayOfWeek) }
                    .distinctUntilChanged(),
            ) { _, _, _ -> }
                .drop(1)
                .collectLatest {
                    // Saving a subscription can write more than once; redraw after it settles.
                    delay(300)
                    runCatching { updateAll(context) }
                        .onFailure { if (it is CancellationException) throw it }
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
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    runCatching { RecurWidgets.updateAll(context) }
                        .onFailure { if (it is CancellationException) throw it }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
