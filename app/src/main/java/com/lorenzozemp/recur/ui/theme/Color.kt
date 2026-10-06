package com.lorenzozemp.recur.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Every value below comes from the Recur Android design system's tokens.json.
// Role names match Compose's ColorScheme, so screens ask for a role
// (colorScheme.primary) and never for a hex value.

internal val RecurLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF5E6A48),
    onPrimary = Color(0xFFFBF5EA),
    primaryContainer = Color(0xFFDCE7BF),
    onPrimaryContainer = Color(0xFF3B4722),
    inversePrimary = Color(0xFFADBD89),
    secondary = Color(0xFF6B6452),
    onSecondary = Color(0xFFFBF5EA),
    secondaryContainer = Color(0xFFE9DFCB),
    onSecondaryContainer = Color(0xFF4A4435),
    tertiary = Color(0xFF8E5235),
    onTertiary = Color(0xFFFBF5EA),
    tertiaryContainer = Color(0xFFF8DCCB),
    onTertiaryContainer = Color(0xFF5E3520),
    background = Color(0xFFF1E8D8),
    onBackground = Color(0xFF241F19),
    surface = Color(0xFFF1E8D8),
    onSurface = Color(0xFF241F19),
    surfaceVariant = Color(0xFFDED2BC),
    onSurfaceVariant = Color(0xFF6B6154),
    // Paper is flat: no tonal tint is ever mixed into a raised surface.
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF3A342C),
    inverseOnSurface = Color(0xFFF8F0E2),
    error = Color(0xFFA83A2A),
    onError = Color(0xFFFBF5EA),
    errorContainer = Color(0xFFF9DAD3),
    onErrorContainer = Color(0xFF6B1D12),
    outline = Color(0xFF8C8172),
    outlineVariant = Color(0xFFD6CBB8),
    scrim = Color(0xFF241F19),
    surfaceBright = Color(0xFFFFFBF3),
    surfaceDim = Color(0xFFDED2BC),
    surfaceContainerLowest = Color(0xFFFFFBF3),
    surfaceContainerLow = Color(0xFFFBF5EA),
    surfaceContainer = Color(0xFFEBE1CF),
    surfaceContainerHigh = Color(0xFFE5DAC6),
    surfaceContainerHighest = Color(0xFFDED2BC),
)

internal val RecurDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFADBD89),
    onPrimary = Color(0xFF15120E),
    primaryContainer = Color(0xFF3F4A29),
    onPrimaryContainer = Color(0xFFD3E2B0),
    inversePrimary = Color(0xFF5E6A48),
    secondary = Color(0xFFD0C7B2),
    onSecondary = Color(0xFF363023),
    secondaryContainer = Color(0xFF3A3528),
    onSecondaryContainer = Color(0xFFECE3CD),
    tertiary = Color(0xFFE8B596),
    onTertiary = Color(0xFF4A2815),
    tertiaryContainer = Color(0xFF6E452D),
    onTertiaryContainer = Color(0xFFFBDCC9),
    background = Color(0xFF15120E),
    onBackground = Color(0xFFF4EDDF),
    surface = Color(0xFF15120E),
    onSurface = Color(0xFFF4EDDF),
    surfaceVariant = Color(0xFF383228),
    onSurfaceVariant = Color(0xFFB9AE9D),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFF4EDDF),
    inverseOnSurface = Color(0xFF2B261F),
    error = Color(0xFFF2B8AB),
    onError = Color(0xFF5C1A10),
    errorContainer = Color(0xFF7C2A1D),
    onErrorContainer = Color(0xFFFBDAD3),
    outline = Color(0xFF8F8576),
    outlineVariant = Color(0xFF473F34),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF383228),
    surfaceDim = Color(0xFF0F0D0A),
    surfaceContainerLowest = Color(0xFF0F0D0A),
    surfaceContainerLow = Color(0xFF211D17),
    surfaceContainer = Color(0xFF27221B),
    surfaceContainerHigh = Color(0xFF2E2921),
    surfaceContainerHighest = Color(0xFF383228),
)

/** The few Recur colours that have no slot in Material's [ColorScheme]. */
@Immutable
data class RecurExtraColors(
    /** State layer on a pressed row: primary at 12%. */
    val statePress: Color,
    /** Calendar days outside the displayed month. Deliberately low contrast. */
    val textFaint: Color,
)

internal val RecurLightExtraColors = RecurExtraColors(
    statePress = Color(0x1F5E6A48),
    textFaint = Color(0x736B6154),
)

internal val RecurDarkExtraColors = RecurExtraColors(
    statePress = Color(0x1FADBD89),
    textFaint = Color(0x73B9AE9D),
)

val LocalRecurExtraColors = staticCompositionLocalOf { RecurLightExtraColors }
