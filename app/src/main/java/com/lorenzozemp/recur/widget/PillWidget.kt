package com.lorenzozemp.recur.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.WidgetPayment
import com.lorenzozemp.recur.domain.WidgetSummary

/**
 * A one-row pill with an add button. It shows more as it gets wider: the
 * total at two cells, the next payment's emoji and day at three, and the
 * next payment's name as well at four.
 */
class PillWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    // The widget picker draws its preview at this size.
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(190.dp, 84.dp)))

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

    private enum class Width { Small, Medium, Large }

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
        val width = when {
            size.width < 230.dp -> Width.Small
            size.width < 330.dp -> Width.Medium
            else -> Width.Large
        }
        val summary = remember(data) { data.summary(upcomingLimit = 1) }
        // What is left for text once the padding and the add button are taken out.
        val textWidth = (size.width - StartPadding - EndPadding - AddSize - Gap).coerceAtLeast(1.dp)

        Row(
            modifier = GlanceModifier.fillMaxSize()
                .appWidgetBackground()
                .background(colors.container)
                // Larger than any pill is tall, so the ends are always half circles.
                .cornerRadius(100.dp)
                .padding(start = StartPadding, end = EndPadding)
                .clickable(openApp(context)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val next = summary.nextPayment
            when {
                !summary.hasSubscriptions -> AddPrompt(context, width, textWidth, GlanceModifier.defaultWeight())
                width == Width.Small -> {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Picture(
                            amountPicture(
                                context,
                                data.money,
                                summary.total,
                                textWidth,
                                largest = 22f,
                                smallestWithCents = 17f,
                                cache = LocalTextPictureCache.current,
                            ),
                            colors.ink,
                        )
                        // "Nothing else due" is too long for two cells.
                        WidgetText(data.paymentCountLabel(context, summary, whenNone = R.string.widget_nothing_due), 12f, colors.dim, maxWidth = textWidth, shrinkToFit = true)
                    }
                }
                width == Width.Medium -> {
                    Total(context, data, summary, (textWidth - CompactNextWidth - Gap).coerceAtLeast(1.dp), GlanceModifier.defaultWeight())
                    if (next != null) CompactNext(context, data, next)
                }
                else -> {
                    Total(context, data, summary, LargeTotalWidth, GlanceModifier.defaultWeight())
                    if (next != null) FullNext(context, data, next, maxWidth = (textWidth - LargeTotalWidth - Gap).coerceAtLeast(1.dp))
                }
            }
            Spacer(GlanceModifier.width(Gap))
            AddButton(context)
        }
    }

    @Composable
    private fun Total(context: Context, data: WidgetSource, summary: WidgetSummary, width: Dp, modifier: GlanceModifier) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier) {
            WidgetText(context.getString(R.string.widget_left_this_month), 12f, colors.dim, cut = Cut.Emphasis, maxWidth = width, shrinkToFit = true)
            Picture(
                amountPicture(
                    context,
                    data.money,
                    summary.total,
                    width,
                    largest = 24f,
                    smallestWithCents = 18f,
                    cache = LocalTextPictureCache.current,
                ),
                colors.ink,
            )
        }
    }

    /** Three cells: no room for a name, so the emoji stands in for it. */
    @Composable
    private fun CompactNext(context: Context, data: WidgetSource, payment: WidgetPayment) {
        val colors = LocalWidgetColors.current
        Column(
            modifier = GlanceModifier.clickable(openSubscription(context, payment.subscriptionId)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Emoji(payment.emoji, 20.sp)
            WidgetText(data.dayLabel(context, payment.date), 12f, colors.dim)
        }
    }

    @Composable
    private fun FullNext(context: Context, data: WidgetSource, payment: WidgetPayment, maxWidth: Dp) {
        val colors = LocalWidgetColors.current
        Row(
            modifier = GlanceModifier.clickable(openSubscription(context, payment.subscriptionId)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Emoji(payment.emoji, 20.sp)
            Spacer(GlanceModifier.width(8.dp))
            // A long name is cut short instead of pushing the add button out.
            val nameWidth = (maxWidth - 36.dp).coerceIn(48.dp, 140.dp)
            Column {
                WidgetText(payment.name, 13f, colors.ink, cut = Cut.Emphasis, maxWidth = nameWidth)
                WidgetText(data.dayLabel(context, payment.date), 12f, colors.dim, maxWidth = nameWidth)
            }
        }
    }

    /** Shown before anything has been added. The button beside it does the adding. */
    @Composable
    private fun AddPrompt(context: Context, width: Width, textWidth: Dp, modifier: GlanceModifier) {
        val colors = LocalWidgetColors.current
        Column(modifier = modifier) {
            WidgetText(
                context.getString(R.string.widget_add_a_subscription),
                if (width == Width.Small) 13f else 14f,
                colors.ink,
                cut = Cut.Emphasis,
                maxWidth = textWidth,
                maxLines = if (width == Width.Small) 2 else 1,
            )
            when (width) {
                Width.Small -> Unit
                Width.Medium -> WidgetText(context.getString(R.string.widget_nothing_to_track), 12f, colors.dim, maxWidth = textWidth)
                Width.Large -> WidgetText(context.getString(R.string.widget_start_tracking), 12f, colors.dim, maxWidth = textWidth)
            }
        }
    }

    @Composable
    private fun AddButton(context: Context) {
        val colors = LocalWidgetColors.current
        Box(
            modifier = GlanceModifier.size(AddSize)
                .background(colors.accent)
                .cornerRadius(AddSize / 2)
                .clickable(openAddSubscription(context)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_add),
                contentDescription = context.getString(R.string.action_add_subscription),
                colorFilter = ColorFilter.tint(colors.onAccent),
                modifier = GlanceModifier.size(24.dp),
            )
        }
    }

    private companion object {
        val StartPadding = 24.dp
        val EndPadding = 12.dp
        val AddSize = 48.dp
        val Gap = 12.dp
        val CompactNextWidth = 64.dp
        val LargeTotalWidth = 112.dp
    }
}

class PillWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PillWidget()
}
