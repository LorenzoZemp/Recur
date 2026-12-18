package com.lorenzozemp.recur.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.CalendarBilling
import com.lorenzozemp.recur.domain.CalendarDay
import com.lorenzozemp.recur.domain.CalendarMonthSnapshot
import com.lorenzozemp.recur.domain.NameOrdering
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * A month of payments. The arrows change month, tapping a day selects it,
 * and the footer says what is due on the selected day.
 *
 * Each calendar placed on the home screen remembers its own month and day.
 */
class CalendarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    // The widget picker draws its preview at this size.
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(380.dp, 400.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = loadWidgetSource(context)
        val pictureCache = TextPictureCache(context)
        provideContent {
            val data = source()
            val view = CalendarView.from(currentState<Preferences>(), data.today)
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) { Content(context, data, view) }
            }
        }
    }

    /** The picture shown in the widget picker, drawn from sample data. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val data = previewWidgetSource(context)
        val pictureCache = TextPictureCache(context)
        provideContent {
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) {
                    Content(context, data, CalendarView(YearMonth.from(data.today), data.today))
                }
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        showWidgetErrorFallback(context, appWidgetId)
    }

    @Composable
    private fun Content(context: Context, data: WidgetSource, view: CalendarView) {
        val colors = LocalWidgetColors.current
        val environment = data.environment
        val snapshot = remember(data, view.month) {
            CalendarBilling(data.today, environment.firstDayOfWeek, environment.locale, NameOrdering(environment.locale))
                .snapshot(data.subscriptions, view.month)
        }
        val weeks = remember(snapshot) { snapshot.days.chunked(7) }
        // Share the height left after the header, weekday row and footer between the weeks.
        val gridHeight = LocalSize.current.height - Padding * 2 - HeaderHeight - WeekdayHeight - FooterHeight - FooterGap
        val markerSize = minOf(34.dp, gridHeight / weeks.size - 2.dp).coerceAtLeast(20.dp)

        Column(
            modifier = GlanceModifier.fillMaxSize()
                .appWidgetBackground()
                .background(colors.container)
                .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .padding(Padding),
        ) {
            Header(context, data, view.month)
            Row(modifier = GlanceModifier.fillMaxWidth().height(WeekdayHeight), verticalAlignment = Alignment.CenterVertically) {
                snapshot.weekdaySymbols.forEach { symbol ->
                    // A picture stretched to fill a column would be scaled up, so a box does the filling.
                    Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                        WidgetText(symbol, 12f, colors.dim, cut = Cut.Emphasis)
                    }
                }
            }
            weeks.forEach { week ->
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    week.forEach { day ->
                        DayCell(
                            context = context,
                            data = data,
                            day = day,
                            isSelected = day.date == view.selected,
                            markerSize = markerSize,
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                        )
                    }
                }
            }
            Spacer(GlanceModifier.height(FooterGap))
            Footer(context, data, snapshot, view)
        }
    }

    @Composable
    private fun Header(context: Context, data: WidgetSource, month: YearMonth) {
        val colors = LocalWidgetColors.current
        Row(modifier = GlanceModifier.fillMaxWidth().height(HeaderHeight), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = GlanceModifier.defaultWeight().padding(start = 8.dp).clickable(openApp(context))) {
                WidgetText(data.dates.monthYear(month), 16f, colors.ink, cut = Cut.Emphasis)
            }
            MonthArrow(context, R.drawable.ic_chevron_left, R.string.widget_previous_month, CalendarAction.Previous)
            Spacer(GlanceModifier.width(8.dp))
            MonthArrow(context, R.drawable.ic_chevron_right, R.string.widget_next_month, CalendarAction.Next)
        }
    }

    @Composable
    private fun MonthArrow(context: Context, icon: Int, description: Int, step: String) {
        val colors = LocalWidgetColors.current
        Box(
            modifier = GlanceModifier.size(40.dp)
                .background(colors.tonal)
                .cornerRadius(20.dp)
                .clickable(actionRunCallback<CalendarAction>(actionParametersOf(CalendarAction.Step to step))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = context.getString(description),
                colorFilter = ColorFilter.tint(colors.onTonal),
                modifier = GlanceModifier.size(20.dp),
            )
        }
    }

    @Composable
    private fun DayCell(
        context: Context,
        data: WidgetSource,
        day: CalendarDay,
        isSelected: Boolean,
        markerSize: Dp,
        modifier: GlanceModifier,
    ) {
        val colors = LocalWidgetColors.current
        if (!day.isInDisplayedMonth) {
            // Days from the neighbouring months are shown faintly and can't be tapped.
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                WidgetText(day.dayNumber.toString(), 13f, colors.faint, contentDescription = null)
            }
            return
        }
        val dateText = data.dates.weekdayFull(day.date)
        val dayLabel = if (day.isToday) context.getString(R.string.calendar_today_label, dateText) else dateText
        val paymentLabel = if (day.paymentCount > 0) {
            context.resources.getQuantityString(R.plurals.payment_count, day.paymentCount, day.paymentCount)
        } else {
            context.getString(R.string.calendar_no_scheduled_payments)
        }
        val select = actionRunCallback<CalendarAction>(actionParametersOf(CalendarAction.Day to day.date.toString()))
        Box(modifier = modifier.clickable(select), contentAlignment = Alignment.Center) {
            val isRinged = day.isToday && !isSelected
            val marker = GlanceModifier.size(markerSize)
            Box(
                modifier = when {
                    isSelected -> marker.background(colors.accent).cornerRadius(12.dp)
                    // Glance has no border, so today's ring is an olive circle...
                    isRinged -> marker.background(colors.accent).cornerRadius(markerSize / 2)
                    else -> marker
                },
                contentAlignment = Alignment.Center,
            ) {
                if (isRinged) {
                    // ...with a slightly smaller paper circle on top of it.
                    val inside = markerSize - 4.dp
                    Box(modifier = GlanceModifier.size(inside).background(colors.container).cornerRadius(inside / 2)) {}
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WidgetText(
                        day.dayNumber.toString(), 13f,
                        if (isSelected) colors.onAccent else colors.ink,
                        cut = if (isSelected || day.isToday) Cut.Figure else Cut.Regular,
                        contentDescription = "$dayLabel, $paymentLabel",
                    )
                    // A dot marks a day with a payment. The spacer keeps every number at the same height.
                    if (day.paymentCount > 0) {
                        Box(
                            modifier = GlanceModifier.size(4.dp)
                                .background(if (isSelected) colors.onAccent else colors.accent)
                                .cornerRadius(2.dp),
                        ) {}
                    } else {
                        Spacer(GlanceModifier.size(4.dp))
                    }
                }
            }
        }
    }

    /** What is due on the selected day, or the month's total when no day is selected. */
    @Composable
    private fun Footer(context: Context, data: WidgetSource, snapshot: CalendarMonthSnapshot, view: CalendarView) {
        val colors = LocalWidgetColors.current
        val day = snapshot.days.firstOrNull { it.date == view.selected && it.isInDisplayedMonth }
        val payments = day?.payments.orEmpty()
        val single = payments.singleOrNull()

        val label = when {
            day == null -> data.dates.monthName(snapshot.month)
            day.isToday -> context.getString(R.string.calendar_today)
            else -> data.dates.weekdayDayMonth(day.date)
        }
        val count = day?.paymentCount ?: snapshot.paymentCount
        val title = when {
            single != null -> single.name
            count == 0 -> context.getString(R.string.widget_nothing_due)
            else -> context.resources.getQuantityString(R.plurals.payment_count, count, count)
        }
        val total = day?.total ?: snapshot.total
        // One payment opens that subscription; anything else opens Recur.
        val open = if (single != null) openSubscription(context, single.subscriptionId) else openApp(context)

        Row(
            modifier = GlanceModifier.fillMaxWidth().height(FooterHeight)
                .background(colors.panel)
                .cornerRadius(20.dp)
                .padding(horizontal = 14.dp)
                .clickable(open),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Room for cents here, so only a zero is shortened.
            val amount = textPicture(
                context,
                if (total == 0.0) data.money.formatWhole(0.0) else data.money.format(total),
                20f,
                Cut.Figure,
                cache = LocalTextPictureCache.current,
            )
            val hasEmoji = payments.isNotEmpty()
            // Whatever the amount and emoji leave is what the name may use before it is cut short.
            val textWidth = (LocalSize.current.width - Padding * 2 - 28.dp - amount.width - 8.dp - if (hasEmoji) 42.dp else 0.dp).coerceAtLeast(1.dp)
            payments.firstOrNull()?.let {
                Emoji(it.emoji, 22.sp)
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(label, 12f, colors.dim, cut = Cut.Emphasis, maxWidth = textWidth)
                WidgetText(title, 14f, colors.ink, cut = Cut.Emphasis, maxWidth = textWidth)
            }
            Spacer(GlanceModifier.width(8.dp))
            Picture(amount, colors.ink)
        }
    }

    private companion object {
        val Padding = 16.dp
        val HeaderHeight = 44.dp
        val WeekdayHeight = 24.dp
        val FooterHeight = 60.dp
        val FooterGap = 8.dp
    }
}

/**
 * Which month one calendar is showing and which day is selected.
 *
 * The choice only lasts for the day it was made. The next morning the
 * calendar is back on the current month with today selected, so it never
 * sits on a stale month.
 */
internal class CalendarView(val month: YearMonth, val selected: LocalDate?) {
    companion object {
        val MonthKey = stringPreferencesKey("calendar_month")
        val SelectedKey = stringPreferencesKey("calendar_selected")
        val ChosenOnKey = stringPreferencesKey("calendar_chosen_on")

        fun from(state: Preferences, today: LocalDate): CalendarView {
            val isFresh = state[ChosenOnKey] == today.toString()
            val month = state[MonthKey]?.takeIf { isFresh }?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                ?: return CalendarView(YearMonth.from(today), today)
            val selected = state[SelectedKey]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            return CalendarView(month, selected)
        }
    }
}

/** Runs when an arrow or a day is tapped: saves the new month or day, then redraws that one widget. */
class CalendarAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = LocalDate.now(ZoneId.systemDefault())
        updateAppWidgetState(context, glanceId) { state ->
            val current = CalendarView.from(state, today)
            val tappedDay = parameters[Day]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val (month, selected) = when {
                tappedDay != null -> current.month to tappedDay
                else -> {
                    val month = current.month.plusMonths(if (parameters[Step] == Previous) -1 else 1)
                    // Coming back to this month selects today again; other months start with no day.
                    month to today.takeIf { YearMonth.from(it) == month }
                }
            }
            state[CalendarView.MonthKey] = month.toString()
            state[CalendarView.ChosenOnKey] = today.toString()
            if (selected != null) state[CalendarView.SelectedKey] = selected.toString() else state.remove(CalendarView.SelectedKey)
        }
        CalendarWidget().update(context, glanceId)
    }

    companion object {
        val Step = ActionParameters.Key<String>("step")
        val Day = ActionParameters.Key<String>("day")
        const val Previous = "previous"
        const val Next = "next"
    }
}

class CalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarWidget()
}
