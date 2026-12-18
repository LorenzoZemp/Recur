package com.lorenzozemp.recur.ui.theme

import android.app.UiModeManager
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.ui.paper.LocalOpaqueGlass

private val RecurShapes = Shapes(
    extraSmall = RoundedCornerShape(RecurDimens.radiusSeam),
    small = RoundedCornerShape(RecurDimens.radiusChip),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(RecurDimens.radiusCell),
    extraLarge = RoundedCornerShape(RecurDimens.radiusSheet),
)

/** Whether the paper is currently the dark sheet, so PaperScreen can pick its tile. */
val LocalRecurDarkTheme = staticCompositionLocalOf { false }

/**
 * Recur's fixed brand theme on Material 3 Expressive.
 *
 * The paper and olive are the app's identity, so the colours only follow
 * the wallpaper when the person turns that on in Settings.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecurTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useWallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colorScheme = remember(context, useWallpaperColors, darkTheme, configuration) {
        when {
            // Opt-in only. The system builds this palette from the wallpaper.
            useWallpaperColors && darkTheme -> dynamicDarkColorScheme(context)
            useWallpaperColors -> dynamicLightColorScheme(context)
            darkTheme -> RecurDarkColors
            else -> RecurLightColors
        }
    }
    // At medium or high system contrast, glass turns solid so text never depends on what's behind it.
    val uiModeManager = remember(context) { context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager }
    var opaqueGlass by remember(uiModeManager) { mutableStateOf(uiModeManager.contrast >= 0.5f) }
    DisposableEffect(uiModeManager) {
        val listener = UiModeManager.ContrastChangeListener { contrast -> opaqueGlass = contrast >= 0.5f }
        uiModeManager.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { uiModeManager.removeContrastChangeListener(listener) }
    }
    val extraColors = when {
        useWallpaperColors -> RecurExtraColors(textFaint = colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
        darkTheme -> RecurDarkExtraColors
        else -> RecurLightExtraColors
    }
    CompositionLocalProvider(
        LocalRecurDarkTheme provides darkTheme,
        LocalOpaqueGlass provides opaqueGlass,
        LocalRecurExtraColors provides extraColors,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = RecurShapes,
            typography = RecurTypography,
            content = content,
        )
    }
}
