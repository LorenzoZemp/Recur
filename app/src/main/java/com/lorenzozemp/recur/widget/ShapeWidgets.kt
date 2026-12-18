@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.lorenzozemp.recur.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt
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
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.lorenzozemp.recur.R

// Two widgets that exist mostly to be fun: the same numbers as the Payments
// widget, inside a Material shape instead of a rounded rectangle.

/**
 * A widget whose background is a Material shape.
 *
 * Glance can only round a widget's corners evenly, so the shape is drawn
 * once as a white picture and tinted with the paper colour. That way light,
 * dark and wallpaper colours all work without drawing it again.
 */
abstract class ShapeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    // The widget picker draws its preview at this size.
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 180.dp)))

    protected abstract val shape: RoundedPolygon

    @Composable
    internal abstract fun ShapeContent(context: Context, data: WidgetSource, side: Dp)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = loadWidgetSource(context)
        val shapeCache = HashMap<Pair<RoundedPolygon, Int>, Bitmap>()
        val pictureCache = TextPictureCache(context)
        provideContent {
            val data = source()
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) { Shaped(context, data, shapeCache) }
            }
        }
    }

    /** The picture shown in the widget picker, drawn from sample data. */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val data = previewWidgetSource(context)
        val shapeCache = HashMap<Pair<RoundedPolygon, Int>, Bitmap>()
        val pictureCache = TextPictureCache(context)
        provideContent {
            CompositionLocalProvider(LocalTextPictureCache provides pictureCache) {
                RecurWidgetTheme(context, data.preferences) { Shaped(context, data, shapeCache) }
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
    private fun Shaped(
        context: Context,
        data: WidgetSource,
        shapeCache: HashMap<Pair<RoundedPolygon, Int>, Bitmap>,
    ) {
        val size = LocalSize.current
        // The shape stays square, as large as the smaller side allows.
        val side = minOf(size.width, size.height)
        val capPixels = sqrt((calculateWidgetMemoryCapBytes(context) / 8L).toDouble()).toInt().coerceAtLeast(64)
        val maxPixels = minOf(MaxPixels, capPixels)
        val pixels = (side.value * context.resources.displayMetrics.density).toInt().coerceIn(64, maxPixels)
        val bitmap = shapeCache.getOrPut(shape to pixels) { shapeBitmap(shape, pixels) }
        Box(
            modifier = GlanceModifier.fillMaxSize().clickable(openApp(context)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(bitmap),
                // Decorative: the text on top is what gets read out.
                contentDescription = null,
                colorFilter = ColorFilter.tint(LocalWidgetColors.current.container),
                modifier = GlanceModifier.size(side),
            )
            ShapeContent(context, data, side)
        }
    }

    private companion object {
        // A widget's pictures travel to the launcher, which limits their size.
        const val MaxPixels = 480
    }
}

/** "Left this month" and the total, under an arch. */
class ArchWidget : ShapeWidget() {
    override val shape: RoundedPolygon get() = MaterialShapes.Arch

    @Composable
    override fun ShapeContent(context: Context, data: WidgetSource, side: Dp) {
        val colors = LocalWidgetColors.current
        val summary = remember(data) { data.summary(upcomingLimit = 0) }
        // The arch narrows towards the top, so the text sits a little low and stays narrow.
        val textWidth = side * 0.68f
        Column(
            modifier = GlanceModifier.width(textWidth).padding(top = side * 0.12f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WidgetText(context.getString(R.string.widget_left_this_month), 12f, colors.dim, cut = Cut.Emphasis, maxWidth = textWidth, shrinkToFit = true)
            Spacer(GlanceModifier.height(4.dp))
            if (summary.hasSubscriptions) {
                Picture(
                    amountPicture(
                        context,
                        data.money,
                        summary.total,
                        textWidth,
                        largest = 44f,
                        smallestWithCents = 30f,
                        cache = LocalTextPictureCache.current,
                    ),
                    colors.ink,
                )
                Spacer(GlanceModifier.height(4.dp))
                WidgetText(data.paymentCountLabel(context, summary), 12f, colors.dim, maxWidth = textWidth, shrinkToFit = true)
            } else {
                AddInRecur(context, textWidth)
            }
        }
    }
}

/** A big count of the payments still to come this month, in an eight-leaf clover. */
class CloverWidget : ShapeWidget() {
    override val shape: RoundedPolygon get() = MaterialShapes.Clover8Leaf

    @Composable
    override fun ShapeContent(context: Context, data: WidgetSource, side: Dp) {
        val colors = LocalWidgetColors.current
        val summary = remember(data) { data.summary(upcomingLimit = 0) }
        val textWidth = side * 0.62f
        Column(modifier = GlanceModifier.width(textWidth), horizontalAlignment = Alignment.CenterHorizontally) {
            if (summary.hasSubscriptions) {
                WidgetText(summary.paymentCount.toString(), 56f, colors.ink, cut = Cut.Figure)
                WidgetText(
                    context.resources.getQuantityString(R.plurals.widget_payments_left, summary.paymentCount),
                    12f, colors.dim, cut = Cut.Emphasis, maxWidth = textWidth,
                )
                WidgetText(context.getString(R.string.widget_this_month), 12f, colors.dim, maxWidth = textWidth)
            } else {
                AddInRecur(context, textWidth)
            }
        }
    }
}

@Composable
private fun AddInRecur(context: Context, width: Dp) {
    WidgetText(
        context.getString(R.string.widget_add_in_recur), 16f, LocalWidgetColors.current.ink,
        cut = Cut.Figure, maxWidth = width, maxLines = 3, centered = true,
    )
}

class ArchWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ArchWidget()
}

class CloverWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CloverWidget()
}

/** Draws a Material shape in white, filling a square picture [pixels] wide. */
private fun shapeBitmap(shape: RoundedPolygon, pixels: Int): Bitmap {
    val path = shape.toPath()
    // Material shapes are defined on a tiny square; stretch this one to the picture.
    val bounds = RectF().also { path.computeBounds(it, true) }
    val target = RectF(0f, 0f, pixels.toFloat(), pixels.toFloat())
    path.transform(Matrix().apply { setRectToRect(bounds, target, Matrix.ScaleToFit.CENTER) })
    val bitmap = createBitmap(pixels, pixels)
    Canvas(bitmap).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    return bitmap
}
