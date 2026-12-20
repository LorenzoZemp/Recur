package com.lorenzozemp.recur.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.WidgetPayment
import com.lorenzozemp.recur.domain.WidgetSummary

/**
 * The main widget. At two cells wide it shows what is left to pay this
 * month; stretched to four it adds a scrolling list of upcoming payments.
 */
class PaymentsWidget : GlanceAppWidget() {
    // Exact gives the widget's real size, so the layout can switch at a
    // width and the amount can be fitted to the space it actually has.
    override val sizeMode = SizeMode.Exact

    // The widget picker draws its preview at this size.
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 180.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = loadWidgetSource(context)
        val pictureCache = TextPictureCache(context)
        provideContent {
            val data = source()
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) { Content(context, data) }
            }
        }
    }

    /** The picture shown in the widget picker, drawn from sample data. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val data = previewWidgetSource(context)
        val pictureCache = TextPictureCache(context)
        provideContent {
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) { Content(context, data) }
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
    private fun Content(context: Context, data: WidgetSource) {
        val colors = LocalWidgetColors.current
        val size = LocalSize.current
        val summary = remember(data) { data.summary() }
        val inner = (size.width - Padding * 2).coerceAtLeast(1.dp)
        // The list needs room for a name beside the total, or it isn't worth showing.
        val showsList = size.width >= ListBreakpoint && summary.hasSubscriptions

        Row(
            modifier = GlanceModifier.fillMaxSize()
                .appWidgetBackground()
                .background(colors.container)
                .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .padding(Padding)
                .clickable(openApp(context)),
        ) {
            if (showsList) {
                // The list gets the larger share: a row has to fit an emoji, a name and a price.
                val totalWidth = (inner * 0.38f).coerceIn(100.dp, 170.dp)
                Total(context, data, summary, totalWidth, largestAmount = 36f, modifier = GlanceModifier.width(totalWidth))
                Spacer(GlanceModifier.width(ColumnGap))
                Upcoming(context, data, summary.upcoming, width = (inner - totalWidth - ColumnGap).coerceAtLeast(1.dp), GlanceModifier.defaultWeight())
            } else {
                Total(context, data, summary, inner, largestAmount = 46f, modifier = GlanceModifier.fillMaxWidth())
            }
        }
    }

    /** The label, the amount and the payment count, centred as one group. */
    @Composable
    private fun Total(
        context: Context,
        data: WidgetSource,
        summary: WidgetSummary,
        width: Dp,
        largestAmount: Float,
        modifier: GlanceModifier,
    ) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            WidgetText(context.getString(R.string.widget_left_this_month), 14f, colors.dim, cut = Cut.Emphasis, maxWidth = width, shrinkToFit = true)
            Spacer(GlanceModifier.height(GroupGap))
            if (summary.hasSubscriptions) {
                // The launcher's cells vary from phone to phone, so the amount grows
                // to use the width it was given instead of sitting small in a big cell.
                val amount = amountPicture(
                    context, data.money, summary.total, width,
                    largest = largestAmount, smallestWithCents = largestAmount * 0.72f,
                    cache = LocalTextPictureCache.current,
                )
                Picture(amount, colors.ink)
                Spacer(GlanceModifier.height(GroupGap))
                WidgetText(data.paymentCountLabel(context, summary), 12f, colors.dim, maxWidth = width, shrinkToFit = true)
            } else {
                WidgetText(context.getString(R.string.widget_add_in_recur), 18f, colors.ink, cut = Cut.Figure, maxWidth = width, maxLines = 3)
            }
        }
    }

    @Composable
    private fun Upcoming(context: Context, data: WidgetSource, payments: List<WidgetPayment>, width: Dp, modifier: GlanceModifier) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier.fillMaxHeight()) {
            WidgetText(context.getString(R.string.widget_upcoming), 12f, colors.dim, cut = Cut.Emphasis)
            // A full gap, so a row cut off mid-scroll sits clearly apart from the label.
            Spacer(GlanceModifier.height(GroupGap))
            if (payments.isEmpty()) {
                // Only free subscriptions: there is a list, but nothing to pay.
                WidgetText(context.getString(R.string.widget_no_upcoming), 12f, colors.ink, maxWidth = width, maxLines = 2)
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    // The same subscription can appear on several dates, so the id mixes both.
                    items(payments, itemId = { ((it.subscriptionId.mostSignificantBits xor it.date.toEpochDay()) and Long.MAX_VALUE) }) { payment ->
                        PaymentRow(context, data, payment, width)
                    }
                }
            }
        }
    }

    @Composable
    private fun PaymentRow(context: Context, data: WidgetSource, payment: WidgetPayment, width: Dp) {
        val colors = LocalWidgetColors.current
        val price = textPicture(context, data.money.format(payment.amount), 13f, Cut.Emphasis, cache = LocalTextPictureCache.current)
        // The price is never cut short; a long name gives way to it.
        val nameWidth = (width - EmojiColumn - RowGap * 2 - ScrollbarClearance - price.width).coerceAtLeast(1.dp)
        Row(
            modifier = GlanceModifier.fillMaxWidth()
                .height(RowHeight)
                .clickable(openSubscription(context, payment.subscriptionId))
                .padding(end = ScrollbarClearance),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Emoji(payment.emoji, 20.sp, GlanceModifier.width(EmojiColumn))
            Spacer(GlanceModifier.width(RowGap))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(payment.name, 13f, colors.ink, cut = Cut.Emphasis, maxWidth = nameWidth)
                WidgetText(data.dayLabel(context, payment.date), 12f, colors.dim, maxWidth = nameWidth)
            }
            Spacer(GlanceModifier.width(RowGap))
            Picture(price, colors.ink)
        }
    }

    private companion object {
        val Padding = 16.dp
        val ListBreakpoint = 250.dp
        val ColumnGap = 16.dp
        /** Between the label, the amount and the count, as in the design. */
        val GroupGap = 8.dp
        val RowHeight = 44.dp
        val RowGap = 8.dp
        val EmojiColumn = 28.dp
        /** Leaves room for the launcher's transient vertical scrollbar beside prices. */
        val ScrollbarClearance = 12.dp
    }
}

class PaymentsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaymentsWidget()
}
