package com.lorenzozemp.recur.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.LocalContext
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.color.ColorProvider
import androidx.glance.text.Text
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
import kotlin.math.ceil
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
    val money = MoneyFormatter(environment.locale, preferences.currencyCode)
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
        // Due today, so the calendar's footer shows a payment rather than "Nothing due".
        sample("Netflix", "🎬", 22.99, daysAway = 0),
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
    // Mixed into the paper as a solid colour. A see-through colour loses its
    // transparency when it tints a picture in dark theme, and the text comes out full strength.
    val faint: ColorProvider = ColorProvider(
        lerp(light.surfaceContainerLow, light.onSurfaceVariant, 0.45f),
        lerp(dark.surfaceContainerLow, dark.onSurfaceVariant, 0.45f),
    )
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

/**
 * The cuts of Google Sans Flex the widgets use. One font file holds every
 * weight and roundness, so a cut is just a pair of settings.
 */
internal enum class Cut(val settings: String) {
    Regular("'ROND' 0, 'wght' 400"),
    /** Labels and row titles. */
    Emphasis("'ROND' 0, 'wght' 600"),
    /** Bold with fully rounded ends: the app's money figures. */
    Figure("'ROND' 100, 'wght' 700"),
}

/**
 * A piece of text drawn as a picture in Recur's own typeface.
 *
 * A widget's text is drawn by the launcher, which can only use the phone's
 * built-in fonts. So that the widgets look like the app, their text is drawn
 * here in Google Sans Flex and sent over as small pictures. Each picture is
 * white, tinted by the widget, and read out as the text it shows.
 */
internal class TextPicture(val text: String, val bitmap: Bitmap, val width: Dp, val height: Dp)

private const val MaxFontScale = 1.3f

@Volatile
private var cachedFlexFont: Typeface? = null

private fun flexFont(context: Context): Typeface =
    cachedFlexFont ?: context.resources.getFont(R.font.google_sans_flex).also { cachedFlexFont = it }

private fun textPaint(context: Context, sizeSp: Float, cut: Cut): TextPaint {
    // Text follows the phone's font-size setting, so the pictures do too, up
    // to a point: beyond this a large setting would push them out of the widget.
    val fontScale = context.resources.configuration.fontScale.coerceAtMost(MaxFontScale)
    return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = flexFont(context)
        fontVariationSettings = cut.settings
        textSize = sizeSp.coerceAtLeast(1f) * context.resources.displayMetrics.density * fontScale
        // Every digit the same width, so amounts don't shift as they change.
        fontFeatureSettings = "tnum"
        // White, so the widget can tint it with the theme's text colour.
        color = Color.WHITE
    }
}

/**
 * Draws [text]. With [maxWidth] it wraps onto at most [maxLines] lines and
 * ends with "…" if it still doesn't fit; without, it is one line as wide as
 * it needs. [shrinkToFit] makes a slightly-too-wide label smaller first.
 */
internal fun textPicture(
    context: Context,
    text: String,
    sizeSp: Float,
    cut: Cut = Cut.Regular,
    maxWidth: Dp? = null,
    maxLines: Int = 1,
    centered: Boolean = false,
    shrinkToFit: Boolean = false,
): TextPicture {
    val density = context.resources.displayMetrics.density
    var paint = textPaint(context, sizeSp, cut)
    var natural = ceil(Layout.getDesiredWidth(text, paint)).toInt()
    val limit = maxWidth?.let { (it.value * density).toInt().coerceAtLeast(1) } ?: natural.coerceAtLeast(1)
    if (shrinkToFit && natural > limit && natural > 0) {
        // A short label reads better a little smaller than cut off. Only so
        // far, though: below about three quarters it gets too small to read.
        paint = textPaint(context, sizeSp * (limit.toFloat() / natural).coerceAtLeast(0.75f), cut)
        natural = ceil(Layout.getDesiredWidth(text, paint)).toInt()
    }
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, minOf(natural, limit).coerceAtLeast(1))
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .build()
    val bitmap = createBitmap(layout.width.coerceAtLeast(1), layout.height.coerceAtLeast(1))
    layout.draw(Canvas(bitmap))
    return TextPicture(text, bitmap, (layout.width / density).dp, (layout.height / density).dp)
}

/**
 * A headline amount sized for [maxWidth].
 *
 * Cents are kept as long as they fit at [smallestWithCents] or larger;
 * otherwise the amount is rounded to whole units. Either way it then grows
 * to use the width, up to [largest], so it suits whatever size the launcher
 * gave the widget.
 */
internal fun amountPicture(
    context: Context,
    money: MoneyFormatter,
    amount: Double,
    maxWidth: Dp,
    largest: Float,
    smallestWithCents: Float,
): TextPicture {
    val available = (maxWidth.value * context.resources.displayMetrics.density).coerceAtLeast(1f)
    // Width grows in step with size, so one measurement gives the size that exactly fills the width.
    fun sizeThatFills(text: String): Float {
        val reference = 40f
        val desired = Layout.getDesiredWidth(text, textPaint(context, reference, Cut.Figure)).coerceAtLeast(1f)
        return reference * available / desired
    }
    val text = money.fitted(amount) { sizeThatFills(it) >= smallestWithCents }
    return textPicture(context, text, minOf(largest, sizeThatFills(text)).coerceAtLeast(1f), Cut.Figure)
}

/** Shows a [TextPicture], tinted with [color]. */
@Composable
internal fun Picture(
    picture: TextPicture,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    contentDescription: String? = picture.text,
) {
    Image(
        provider = ImageProvider(picture.bitmap),
        contentDescription = contentDescription,
        colorFilter = ColorFilter.tint(color),
        modifier = modifier.width(picture.width).height(picture.height),
    )
}

/** Text in Recur's typeface. See [TextPicture] for why it isn't ordinary text. */
@Composable
internal fun WidgetText(
    text: String,
    size: Float,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
    cut: Cut = Cut.Regular,
    maxWidth: Dp? = null,
    maxLines: Int = 1,
    centered: Boolean = false,
    shrinkToFit: Boolean = false,
    contentDescription: String? = text,
) {
    Picture(
        textPicture(LocalContext.current, text, size, cut, maxWidth, maxLines, centered, shrinkToFit),
        color,
        modifier,
        contentDescription = contentDescription,
    )
}

/**
 * A subscription's emoji. This one is ordinary text: emoji come from the
 * phone's own emoji font, and tinting a picture would wash out their colours.
 */
@Composable
internal fun Emoji(emoji: String, size: TextUnit, modifier: GlanceModifier = GlanceModifier) {
    Text(text = emoji, modifier = modifier, maxLines = 1, style = TextStyle(fontSize = size))
}

internal fun openApp(context: Context): Action = actionStartActivity(MainActivity.openAppIntent(context))

internal fun openSubscription(context: Context, id: UUID): Action =
    actionStartActivity(MainActivity.openSubscriptionIntent(context, id))

internal fun openAddSubscription(context: Context): Action =
    actionStartActivity(MainActivity.addSubscriptionIntent(context))
