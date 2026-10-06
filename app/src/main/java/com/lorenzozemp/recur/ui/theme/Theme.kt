package com.lorenzozemp.recur.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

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
 * The colours do not follow the wallpaper: dynamic colour is an opt-in
 * setting added later, because the paper and olive are the app's identity.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecurTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalRecurDarkTheme provides darkTheme,
        LocalRecurExtraColors provides if (darkTheme) RecurDarkExtraColors else RecurLightExtraColors,
    ) {
        MaterialExpressiveTheme(
            colorScheme = if (darkTheme) RecurDarkColors else RecurLightColors,
            motionScheme = MotionScheme.expressive(),
            shapes = RecurShapes,
            typography = RecurTypography,
            content = content,
        )
    }
}
