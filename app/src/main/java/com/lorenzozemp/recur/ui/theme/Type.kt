package com.lorenzozemp.recur.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lorenzozemp.recur.R

// Google Sans Flex is one variable font file. Each weight we use is declared
// separately so Compose sets the font's own "wght" axis instead of faking bold.
private val weights = listOf(400, 500, 600, 700)

private fun flexFamily(roundness: Float) = FontFamily(
    weights.map { weight ->
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("ROND", roundness),
            ),
        )
    }
)

/** The app's text face. */
val RecurSans = flexFamily(roundness = 0f)

/** The same face with fully rounded terminals, used only for money figures. */
val RecurSansRounded = flexFamily(roundness = 100f)

/** How many narrower faces [SquashedSans] has besides the one at rest. */
const val SquashSteps = 6

/**
 * Google Sans Flex pressed narrower along its own width axis, for the swipe
 * action's label as it's squeezed into its icon. Index 0 is [RecurSans] at
 * rest; each step after it is narrower and heavier, like ink pushed together,
 * down to the font's narrowest width, 25, at weight 800.
 *
 * Kept to a few fixed steps because every new axis value is a new typeface to
 * load, and Compose only keeps 16 of them cached. Scaling covers the
 * difference between steps.
 */
val SquashedSans: List<FontFamily> = listOf(RecurSans) + (1..SquashSteps).map { step ->
    val squash = step / SquashSteps.toFloat()
    FontFamily(
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600 + (200 * squash).toInt()),
                FontVariation.width(100f - 75f * squash),
                FontVariation.Setting("ROND", 0f),
            ),
        )
    )
}

/** Lines digits up in columns so amounts don't jiggle as they change. */
private const val TabularFigures = "tnum"

/**
 * The named text styles from the design system. Sizes are in sp, so they
 * follow the person's font-size setting.
 */
object RecurType {
    /** The one hero amount per screen. */
    val displayMedium = TextStyle(
        fontFamily = RecurSansRounded, fontWeight = FontWeight.Bold,
        fontSize = 48.sp, lineHeight = 56.sp, letterSpacing = (-0.5).sp,
        fontFeatureSettings = TabularFigures,
    )
    /** Calendar footer totals. */
    val headlineSmallEmphasized = TextStyle(
        fontFamily = RecurSansRounded, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 32.sp,
        fontFeatureSettings = TabularFigures,
    )
    /** Expanded screen title. */
    val headlineLargeEmphasized = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 40.sp,
    )
    /** Section heads, month title, collapsed app bar, detail sheet name. */
    val titleLargeEmphasized = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp,
    )
    /** Row titles. */
    val titleMedium = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.Medium,
        fontSize = 16.sp, lineHeight = 24.sp,
    )
    /** Editor title bar. */
    val titleMediumEmphasized = titleMedium.copy(fontWeight = FontWeight.SemiBold)
    /** Form values, detail rows. */
    val bodyLarge = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp,
    )
    /** [bodyLarge] with tabular figures: prices in rows, calendar numerals. */
    val bodyLargeTabular = bodyLarge.copy(fontFeatureSettings = TabularFigures)
    /** Secondary lines under a title. */
    val bodyMedium = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp,
    )
    val bodyMediumTabular = bodyMedium.copy(fontFeatureSettings = TabularFigures)
    /** Share lines, validation messages, the settings signature. */
    val bodySmall = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp,
    )
    /** Button labels and group labels above cards. */
    val labelLargeEmphasized = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp,
    )
    /** Eyebrows above a hero, weekday header. */
    val labelMediumEmphasized = TextStyle(
        fontFamily = RecurSans, fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp, lineHeight = 16.sp,
    )
    val labelMedium = labelMediumEmphasized.copy(fontWeight = FontWeight.Medium)
}

// Material components (buttons, menus, dialogs, pickers) read their text styles
// from MaterialTheme, so the stock scale is re-pointed at the same face.
internal val RecurTypography: Typography = Typography().run {
    fun TextStyle.flex() = copy(fontFamily = RecurSans)
    copy(
        displayLarge = displayLarge.flex(),
        displayMedium = RecurType.displayMedium,
        displaySmall = displaySmall.flex(),
        headlineLarge = RecurType.headlineLargeEmphasized,
        headlineMedium = headlineMedium.flex(),
        headlineSmall = headlineSmall.flex(),
        titleLarge = RecurType.titleLargeEmphasized,
        titleMedium = RecurType.titleMedium,
        titleSmall = titleSmall.flex(),
        bodyLarge = RecurType.bodyLarge,
        bodyMedium = RecurType.bodyMedium,
        bodySmall = RecurType.bodySmall,
        labelLarge = RecurType.labelLargeEmphasized,
        labelMedium = RecurType.labelMedium,
        labelSmall = labelSmall.flex(),
    )
}
