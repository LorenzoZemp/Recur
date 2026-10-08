package com.lorenzozemp.recur.widget

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.color.ColorProvider
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lorenzozemp.recur.MainActivity
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.RecurApplication
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.AppEnvironment
import com.lorenzozemp.recur.data.UserPreferences
import com.lorenzozemp.recur.domain.MoneyFormatter
import com.lorenzozemp.recur.domain.NameOrdering
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.RelativeDay
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.WidgetSummary
import com.lorenzozemp.recur.domain.WidgetSummaryBuilder
import com.lorenzozemp.recur.domain.fitted
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.theme.RecurDarkColors
import com.lorenzozemp.recur.ui.theme.RecurLightColors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.UUID

// Shared by every widget: where the data comes from, the colours, the text
// styles and the taps that open the app.

/** How many upcoming payments the scrolling list offers. */
internal const val UPCOMING_LIST_SIZE = 12

/**
 * Everything a widget draws from, read once before the first frame so the
 * widget never shows a blank or half-loaded state.
 */
internal class WidgetSource(
    val subscriptions: List<Subscription>,
    val preferences: UserPreferences,
    val environment: AppEnvironment,
) {
    val money = MoneyFormatter(environment.locale)
    val dates = DateFormats(environment.locale)
    val today: LocalDate get() = environment.today

    fun summary(upcomingLimit: Int = UPCOMING_LIST_SIZE): WidgetSummary =
        WidgetSummaryBuilder(today, NameOrdering(environment.locale)).summary(subscriptions, upcomingLimit)

    /** "Today", "Tomorrow" or "12 Oct". */
    fun dayLabel(context: Context, date: LocalDate): String = when (RelativeDay.of(date, today)) {
        RelativeDay.Today -> context.getString(R.string.calendar_today)
        RelativeDay.Tomorrow -> context.getString(R.string.widget_tomorrow)
        RelativeDay.Later -> dates.dayMonthShort(date)
    }

    /** "4 payments", or [whenNone] once nothing else is due this month. */
    fun paymentCountLabel(context: Context, summary: WidgetSummary, whenNone: Int = R.string.widget_nothing_else_due): String =
        if (summary.paymentCount == 0) {
            context.getString(whenNone)
        } else {
            context.resources.getQuantityString(R.plurals.payment_count, summary.paymentCount, summary.paymentCount)
        }
}

/**
 * Reads the saved subscriptions and settings, then keeps following them for
 * as long as Glance keeps this widget's session alive.
 */
internal suspend fun loadWidgetSource(context: Context): @Composable () -> WidgetSource {
    val container = (context.applicationContext as RecurApplication).container
    // The process may have been asleep across midnight or a region change.
    container.environment.refresh()
    val firstSubscriptions = container.repository.all()
    val firstPreferences = container.preferences.preferences.first()
    return {
        val subscriptions by container.repository.subscriptions.collectAsState(firstSubscriptions)
        val preferences by container.preferences.preferences.collectAsState(firstPreferences)
        val environment by container.environment.environment.collectAsState()
        WidgetSource(subscriptions, preferences, environment)
    }
}

/**
 * Made-up subscriptions for the picture shown in the widget picker, so the
 * preview looks the same for everyone and never shows a person's own data.
 */
internal fun previewWidgetSource(context: Context): WidgetSource {
    val environment = (context.applicationContext as RecurApplication).container.environment.environment.value
    val today = environment.today
    fun sample(name: String, emoji: String, price: Double, daysAway: Long) = Subscription(
        name = name, frequency = PaymentFrequency.Monthly, emoji = emoji, price = price,
        // Started a month before its next payment, so that payment falls [daysAway] days from now.
        startDate = today.plusDays(daysAway).minusMonths(1),
    )
    val subscriptions = listOf(
        sample("Netflix", "🎬", 22.99, daysAway = 1),
        sample("Spotify", "🎧", 13.99, daysAway = 4),
        sample("iCloud+", "☁️", 4.49, daysAway = 7),
        sample("Gym", "🏋️", 45.94, daysAway = 13),
    )
    return WidgetSource(subscriptions, UserPreferences(), environment)
}

/** The handful of colour roles the widgets use, each with a light and a dark value. */
internal class WidgetColors(light: ColorScheme, dark: ColorScheme) {
    /** The widget's own paper. */
    val container: ColorProvider = ColorProvider(light.surfaceContainerLow, dark.surfaceContainerLow)
    /** A quieter panel sitting on the paper, such as the calendar's footer. */
    val panel: ColorProvider = ColorProvider(light.surface, dark.surface)
    val ink: ColorProvider = ColorProvider(light.onSurface, dark.onSurface)
    val dim: ColorProvider = ColorProvider(light.onSurfaceVariant, dark.onSurfaceVariant)
    val faint: ColorProvider = ColorProvider(light.onSurfaceVariant.copy(alpha = 0.45f), dark.onSurfaceVariant.copy(alpha = 0.45f))
    val accent: ColorProvider = ColorProvider(light.primary, dark.primary)
    val onAccent: ColorProvider = ColorProvider(light.onPrimary, dark.onPrimary)
    val tonal: ColorProvider = ColorProvider(light.secondaryContainer, dark.secondaryContainer)
    val onTonal: ColorProvider = ColorProvider(light.onSecondaryContainer, dark.onSecondaryContainer)
}

internal val LocalWidgetColors = staticCompositionLocalOf { WidgetColors(RecurLightColors, RecurDarkColors) }

/**
 * Gives the widget the same palette the app is using.
 *
 * Recur's Appearance setting wins over the phone's: choosing Dark in Recur
 * makes the widgets dark on a light phone too. With "Wallpaper colours" on,
 * the palette comes from the wallpaper instead of the paper and olive.
 */
@Composable
internal fun RecurWidgetTheme(context: Context, preferences: UserPreferences, content: @Composable () -> Unit) {
    val light = if (preferences.useWallpaperColors) dynamicLightColorScheme(context) else RecurLightColors
    val dark = if (preferences.useWallpaperColors) dynamicDarkColorScheme(context) else RecurDarkColors
    val colors = when (preferences.appearance) {
        AppAppearance.System -> WidgetColors(light, dark)
        AppAppearance.Light -> WidgetColors(light, light)
        AppAppearance.Dark -> WidgetColors(dark, dark)
    }
    CompositionLocalProvider(LocalWidgetColors provides colors, content = content)
}

/** Text in the system font. Glance can't use the app's own typeface. */
@Composable
internal fun WidgetText(
    text: String,
    size: TextUnit,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align),
    )
}

/** A headline amount and the size to draw it at so it fits [width]. */
internal class FittedAmount(val text: String, val size: TextUnit)

/**
 * Picks cents or whole units, then shrinks the text if even that is too wide.
 *
 * A bold digit is roughly 0.6 of its font size wide. The estimate also allows
 * for the person's font-size setting, since sp text grows with it.
 */
internal fun fitAmount(context: Context, money: MoneyFormatter, amount: Double, width: Dp, baseSize: Int): FittedAmount {
    val fontScale = context.resources.configuration.fontScale
    val characterWidth = baseSize * 0.6f * fontScale
    val text = money.fitted(amount, maxCharacters = (width.value / characterWidth).toInt())
    val largestThatFits = width.value / (text.length * 0.6f * fontScale)
    return FittedAmount(text, minOf(baseSize.toFloat(), largestThatFits).sp)
}

internal fun openApp(context: Context): Action = actionStartActivity(MainActivity.openAppIntent(context))

internal fun openSubscription(context: Context, id: UUID): Action =
    actionStartActivity(MainActivity.openSubscriptionIntent(context, id))

internal fun openAddSubscription(context: Context): Action =
    actionStartActivity(MainActivity.addSubscriptionIntent(context))
