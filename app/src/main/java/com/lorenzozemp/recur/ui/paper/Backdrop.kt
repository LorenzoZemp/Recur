package com.lorenzozemp.recur.ui.paper

import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.lorenzozemp.recur.ui.theme.LocalRecurDarkTheme

// Sheets, menus and dialogs open in windows of their own, where Haze can't see the app. Android
// can still blur the whole screen behind such a window, which is what dialogs and full-height
// sheets want: a blurred backdrop with a light dim.

object BackdropDefaults {
    /** The dim over the backdrop: a light veil of paper in light theme, of dark in dark theme. */
    @Composable
    fun dim(): Color =
        if (LocalRecurDarkTheme.current) Color.Black.copy(alpha = 0.4f)
        else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f)

    /** How strongly a window can dim what's behind it. Windows can only dim towards black. */
    @Composable
    fun windowDimAmount(): Float = if (LocalRecurDarkTheme.current) 0.4f else 0.12f
}

private val BackdropBlur = 24.dp

/**
 * Blurs the screen behind the dialog or sheet window this is composed in, easing the blur in as
 * the window opens. Does nothing where the system has window blurs turned off (battery saver,
 * some devices) or at raised contrast, leaving just the dim.
 *
 * @param windowDim also dims the window towards black, for dialogs, which draw no scrim of their
 *   own. Sheets pass null and dim with their scrim instead.
 */
@Composable
fun BlurBehindWindow(windowDim: Float? = null) {
    val view = LocalView.current
    val window = remember(view) { view.dialogWindow() } ?: return
    if (LocalOpaqueGlass.current) return
    val radius = with(LocalDensity.current) { BackdropBlur.roundToPx() }
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val animate = animationsEnabled()

    SideEffect(window, windowDim) {
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        if (windowDim != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(windowDim)
        }
    }
    LaunchedEffect(window) {
        if (!window.windowManager.isCrossWindowBlurEnabled) return@LaunchedEffect
        if (!animate) {
            window.attributes = window.attributes.apply { blurBehindRadius = radius }
            return@LaunchedEffect
        }
        val shown = Animatable(0f)
        var lastPx = -1
        shown.animateTo(1f, spec) {
            val px = (radius * value).toInt()
            if (px != lastPx) {
                lastPx = px
                window.attributes = window.attributes.apply { blurBehindRadius = px }
            }
        }
    }
}

// The view a dialog's content is composed into sits under a layout that knows its window.
private fun View.dialogWindow(): android.view.Window? {
    var current: Any? = this
    while (current is View) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent
    }
    return null
}
