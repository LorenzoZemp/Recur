package com.lorenzozemp.recur

import android.appwidget.AppWidgetProviderInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.composeForPreview
import androidx.lifecycle.lifecycleScope
import com.lorenzozemp.recur.widget.ArchWidget
import com.lorenzozemp.recur.widget.CalendarWidget
import com.lorenzozemp.recur.widget.CloverWidget
import com.lorenzozemp.recur.widget.PaymentsWidget
import com.lorenzozemp.recur.widget.PillWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Draws each widget's picker preview to a PNG, in light and dark, for the
 * fallback pictures in `res/drawable-nodpi` and `res/drawable-night-nodpi`.
 * The widget picker shows those on Android 14 and older, and on newer
 * versions until Recur has been opened once.
 *
 * Glance only rounds corners when the view is drawn on screen, so each
 * preview is shown in this window and copied off it twice, over black and
 * over white; the difference between the two gives the exact transparency.
 *
 * This file lives in the debug source set, so it is not part of a release
 * build. Run it on the Pixel emulator (3x density) with:
 * adb shell am start -W -n com.lorenzozemp.recur/.DebugRenderPreviewsActivity
 * Wait for "RecurPreviews: done" in logcat, then pull
 * /sdcard/Android/data/com.lorenzozemp.recur/files/previews/ (light/ and dark/).
 */
@OptIn(ExperimentalGlanceApi::class)
class DebugRenderPreviewsActivity : ComponentActivity() {
    private val widgets = listOf(
        "payments" to PaymentsWidget(), "pill" to PillWidget(), "arch" to ArchWidget(),
        "clover" to CloverWidget(), "calendar" to CalendarWidget(),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val stage = FrameLayout(this)
        setContentView(stage)
        lifecycleScope.launch {
            val root = File(getExternalFilesDir(null), "previews")
            for (dark in listOf(false, true)) {
                val folder = File(root, if (dark) "dark" else "light").apply { mkdirs() }
                val themed = themedContext(dark)
                for ((name, widget) in widgets) {
                    val views = widget.composeForPreview(themed, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
                    val size = (widget.previewSizeMode as SizeMode.Responsive).sizes.first()
                    val density = resources.displayMetrics.density
                    val width = (size.width.value * density).roundToInt()
                    val height = (size.height.value * density).roundToInt()
                    val overBlack = capture(stage, views, themed, width, height, Color.BLACK)
                    val overWhite = capture(stage, views, themed, width, height, Color.WHITE)
                    File(folder, "widget_preview_$name.png").outputStream().use {
                        matte(overBlack, overWhite).compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
            Log.i("RecurPreviews", "done: ${root.absolutePath}")
            finish()
        }
    }

    /** A context in light or dark, so the widget's day/night colours resolve to one of them. */
    private fun themedContext(dark: Boolean) = createConfigurationContext(
        Configuration(resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        },
    )

    private suspend fun capture(
        stage: FrameLayout, views: RemoteViews, context: android.content.Context,
        width: Int, height: Int, background: Int,
    ): Bitmap {
        stage.removeAllViews()
        val holder = FrameLayout(this).apply { setBackgroundColor(background) }
        holder.addView(views.apply(context, holder), FrameLayout.LayoutParams(width, height))
        stage.addView(holder, FrameLayout.LayoutParams(width, height))
        // Long enough for layout and a couple of frames, including the drawn text pictures.
        delay(800)
        val location = IntArray(2).also { holder.getLocationInWindow(it) }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val source = Rect(location[0], location[1], location[0] + width, location[1] + height)
        return suspendCancellableCoroutine { done ->
            PixelCopy.request(window, source, bitmap, { done.resume(bitmap) }, Handler(Looper.getMainLooper()))
        }
    }

    /**
     * A pixel that is fully solid looks the same over black and white; one
     * that is see-through lets the background show, so the gap between the
     * two copies says how see-through it is, and the black copy gives its colour.
     */
    private fun matte(overBlack: Bitmap, overWhite: Bitmap): Bitmap {
        val width = overBlack.width
        val height = overBlack.height
        val black = IntArray(width * height).also { overBlack.getPixels(it, 0, width, 0, 0, width, height) }
        val white = IntArray(width * height).also { overWhite.getPixels(it, 0, width, 0, 0, width, height) }
        val out = IntArray(width * height)
        for (i in out.indices) {
            val b = black[i]
            val w = white[i]
            val gap = ((Color.red(w) - Color.red(b)) + (Color.green(w) - Color.green(b)) + (Color.blue(w) - Color.blue(b))) / 3
            val alpha = (255 - gap).coerceIn(0, 255)
            out[i] = if (alpha == 0) 0 else Color.argb(
                alpha,
                (Color.red(b) * 255 / alpha).coerceAtMost(255),
                (Color.green(b) * 255 / alpha).coerceAtMost(255),
                (Color.blue(b) * 255 / alpha).coerceAtMost(255),
            )
        }
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }
}
