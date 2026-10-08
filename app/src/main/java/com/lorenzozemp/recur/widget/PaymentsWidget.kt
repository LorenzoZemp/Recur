package com.lorenzozemp.recur.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import androidx.glance.text.FontWeight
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
        provideContent {
            val data = source()
            RecurWidgetTheme(context, data.preferences) { Content(context, data) }
        }
    }

    /** The picture shown in the widget picker, drawn from sample data. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val data = previewWidgetSource(context)
        provideContent { RecurWidgetTheme(context, data.preferences) { Content(context, data) } }
    }

    @Composable
    private fun Content(context: Context, data: WidgetSource) {
        val colors = LocalWidgetColors.current
        val size = LocalSize.current
        val summary = data.summary()
        val inner = size.width - Padding * 2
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
                val totalWidth = minOf(134.dp, inner * 0.4f)
                Total(context, data, summary, width = totalWidth, amountSize = 34, modifier = GlanceModifier.width(totalWidth))
                Spacer(GlanceModifier.width(16.dp))
                Upcoming(context, data, summary.upcoming, GlanceModifier.defaultWeight())
            } else {
                Total(context, data, summary, width = inner, amountSize = 40, modifier = GlanceModifier.fillMaxWidth())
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
        amountSize: Int,
        modifier: GlanceModifier,
    ) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            WidgetText(context.getString(R.string.widget_left_this_month), 14.sp, colors.dim, weight = FontWeight.Medium)
            Spacer(GlanceModifier.height(4.dp))
            if (summary.hasSubscriptions) {
                val amount = fitAmount(context, data.money, summary.total, width, amountSize)
                WidgetText(amount.text, amount.size, colors.ink, weight = FontWeight.Bold)
                Spacer(GlanceModifier.height(4.dp))
                WidgetText(data.paymentCountLabel(context, summary), 12.sp, colors.dim)
            } else {
                WidgetText(context.getString(R.string.widget_add_in_recur), 18.sp, colors.ink, weight = FontWeight.Bold, maxLines = 3)
            }
        }
    }

    @Composable
    private fun Upcoming(context: Context, data: WidgetSource, payments: List<WidgetPayment>, modifier: GlanceModifier) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier.fillMaxHeight()) {
            WidgetText(context.getString(R.string.widget_upcoming), 12.sp, colors.dim, weight = FontWeight.Medium)
            Spacer(GlanceModifier.height(4.dp))
            if (payments.isEmpty()) {
                // Only free subscriptions: there is a list, but nothing to pay.
                WidgetText(context.getString(R.string.widget_no_upcoming), 12.sp, colors.ink, maxLines = 2)
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    // The same subscription can appear on several dates, so the id mixes both.
                    items(payments, itemId = { (it.subscriptionId.toString() + it.date).hashCode().toLong() }) { payment ->
                        PaymentRow(context, data, payment)
                    }
                }
            }
        }
    }

    @Composable
    private fun PaymentRow(context: Context, data: WidgetSource, payment: WidgetPayment) {
        val colors = LocalWidgetColors.current
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(44.dp).clickable(openSubscription(context, payment.subscriptionId)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WidgetText(payment.emoji, 20.sp, colors.ink)
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(payment.name, 13.sp, colors.ink, weight = FontWeight.Medium)
                WidgetText(data.dayLabel(context, payment.date), 12.sp, colors.dim)
            }
            Spacer(GlanceModifier.width(4.dp))
            WidgetText(data.money.format(payment.amount), 13.sp, colors.ink, weight = FontWeight.Medium)
        }
    }

    private companion object {
        val Padding = 16.dp
        val ListBreakpoint = 250.dp
    }
}

class PaymentsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaymentsWidget()
}
