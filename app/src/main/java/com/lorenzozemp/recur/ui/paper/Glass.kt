package com.lorenzozemp.recur.ui.paper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.ui.theme.LocalRecurDarkTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Glass is Recur's control layer: everything floating over the paper and acting on it. It is
// Material frost (a blur under a ~75% tint), lit from the upper left by a hairline edge. The
// paper marks itself as the source with glassContent(); controls floating over it use glass().

/**
 * True when glass should be a solid tint: at medium or high system contrast, where text must
 * not depend on what scrolls behind it. Set by RecurTheme.
 */
val LocalOpaqueGlass = staticCompositionLocalOf { false }

/** Links the paper behind the glass to the glass that blurs it. */
@Stable
class GlassState internal constructor(internal val haze: HazeState)

@Composable
fun rememberGlassState(): GlassState {
    val haze = rememberHazeState()
    return remember(haze) { GlassState(haze) }
}

/** The glass of the main window, provided by RecurApp. Null where there is nothing to blur. */
val LocalGlassState = staticCompositionLocalOf<GlassState?> { null }

/**
 * Marks this as what the glass of [state] blurs. It must be drawn opaque (the paper is), or the
 * blur turns see-through and sharp text ghosts through the tint.
 */
fun Modifier.glassContent(state: GlassState): Modifier = hazeSource(state.haze)

/** Which edges catch the light: glass meeting the screen's edge lights only its free edges. */
enum class GlassRim {
    /** Floating glass: the hairline catches the top-left edge and fades across the shape. */
    Full,

    /** Glass rising from the bottom edge, like a sheet: the hairline runs along its top only. */
    Top,
}

@Immutable
class GlassStyle internal constructor(
    val tint: Color,
    val hairlineColor: Color,
    internal val opaque: Boolean,
    internal val blur: HazeBlurStyle,
)

private val SaturationEffect = HazeColorEffect.colorFilter(
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) }),
)
private val EmptyBlurStyle: HazeBlurStyle = HazeBlurStyle

object GlassDefaults {
    /**
     * @param tint the glass colour, shown at about 75% over the blur. Surface container low by
     *   default (high in dark theme); the add button passes its primary container.
     * @param opaque forces a solid tint, for glass in its own window (menus, sheets) where
     *   there is no paper underneath to blur.
     */
    @Composable
    fun style(tint: Color = defaultTint(), opaque: Boolean = false): GlassStyle {
        val dark = LocalRecurDarkTheme.current
        val solid = opaque || LocalOpaqueGlass.current
        return remember(tint, dark, solid) {
            GlassStyle(
                tint = tint,
                hairlineColor = hairlineColor(dark),
                opaque = solid,
                blur = if (solid) EmptyBlurStyle else frost(tint),
            )
        }
    }

    /**
     * Lighter than the paper in light theme and a step above it in dark, so the glass lifts off
     * the page and the selected destination's secondary container still stands out on it.
     */
    @Composable
    fun defaultTint(): Color {
        val colors = MaterialTheme.colorScheme
        return if (LocalRecurDarkTheme.current) colors.surfaceContainerHigh else colors.surfaceContainerLow
    }

    /**
     * For glass sitting on a glass-tinted sheet, like the emoji chips: a step lighter than the sheet in light theme and a step darker in dark, where
     * anything lighter would match the selected secondary container.
     */
    @Composable
    fun raisedTint(): Color {
        val colors = MaterialTheme.colorScheme
        return if (LocalRecurDarkTheme.current) colors.surfaceContainer else colors.surfaceContainerLowest
    }

    // White reads as light on any tint; dark theme needs far less of it to show.
    internal fun hairlineColor(dark: Boolean) = Color.White.copy(alpha = if (dark) 0.14f else 0.85f)

    // Blur, then lift the colour a little so what's behind shows through as colour, not grey.
    internal fun frost(tint: Color, tintAlpha: Float = 0.75f): HazeBlurStyle {
        val effects = listOf(
            SaturationEffect,
            HazeColorEffect.tint(tint.copy(alpha = tintAlpha)),
        )
        val fallback = HazeColorEffect.tint(tint)
        return HazeBlurStyle {
            blurRadius(24.dp)
            // Haze adds grain by default; at its blur's reduced resolution it scales up to blotches.
            noiseFactor(0f)
            colorEffects(effects)
            fallbackColorEffect(fallback)
        }
    }
}

// The light comes from the upper left, about 20° off vertical.
private val LightAngle = Math.toRadians(20.0)
private val HairlineWidth = 1.dp

/**
 * Draws this element as glass over the paper of [state], clipped to [shape]. With no [state]
 * (glass in its own window) it is drawn as solid tint with the same hairline.
 *
 * @param lifted floating glass casts a faint shadow away from the light. Glass meeting the
 *   screen's edge, or over a dim, casts none.
 */
fun Modifier.glass(
    state: GlassState?,
    style: GlassStyle,
    shape: Shape,
    rim: GlassRim = GlassRim.Full,
    lifted: Boolean = true,
): Modifier {
    var modifier = this
    if (lifted) modifier = modifier.glassShadow(shape)
    modifier = modifier.clip(shape)
    modifier = if (style.opaque || state == null) {
        modifier.background(style.tint)
    } else {
        modifier.hazeBlur(HazeInput.Sources(state.haze), style.blur)
    }
    return modifier.glassHairline(shape, style.hairlineColor, rim)
}

/** The faint shadow of anything floating in the control layer, falling down and slightly right. */
fun Modifier.glassShadow(shape: Shape): Modifier =
    dropShadow(shape, Shadow(radius = 12.dp, offset = DpOffset(1.dp, 3.dp), alpha = 0.07f))

/**
 * A 1dp edge of light, full strength where the light lands and fading across the shape. The
 * stroke straddles the outline, so it's drawn twice as wide and the clip keeps the inner half.
 */
fun Modifier.glassHairline(shape: Shape, color: Color, rim: GlassRim = GlassRim.Full): Modifier =
    this then GlassHairlineElement(shape, color, rim)

private data class GlassHairlineElement(
    val shape: Shape,
    val color: Color,
    val rim: GlassRim,
) : ModifierNodeElement<GlassHairlineNode>() {
    override fun create() = GlassHairlineNode(shape, color, rim)

    override fun update(node: GlassHairlineNode) {
        node.update(shape, color, rim)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glassHairline"
        properties["shape"] = shape
        properties["color"] = color
        properties["rim"] = rim
    }
}

private class GlassHairlineNode(
    private var shape: Shape,
    private var color: Color,
    private var rim: GlassRim,
) : Modifier.Node(), DrawModifierNode {
    private var cachedOutline: Outline? = null
    private var cachedBrush: Brush? = null
    private var cachedStroke: Stroke? = null

    private var lastSize = Size.Unspecified
    private var lastLayoutDirection: LayoutDirection? = null
    private var lastDensity = Float.NaN
    private var lastFontScale = Float.NaN
    private var lastShape: Shape? = null
    private var lastColor = Color.Unspecified
    private var lastRim: GlassRim? = null

    fun update(shape: Shape, color: Color, rim: GlassRim) {
        this.shape = shape
        this.color = color
        this.rim = rim
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (size.isEmpty()) return

        val densityChanged = lastDensity != density || lastFontScale != fontScale
        val sizeOrDirChanged = lastSize != size || lastLayoutDirection != layoutDirection

        if (cachedOutline == null || lastShape != shape || sizeOrDirChanged || densityChanged) {
            cachedOutline = shape.createOutline(size, layoutDirection, this)
            lastShape = shape
            lastSize = size
            lastLayoutDirection = layoutDirection
        }
        if (cachedBrush == null || lastColor != color || lastRim != rim || densityChanged) {
            cachedBrush = hairlineBrush(color, rim, TopRimFade.toPx())
            lastColor = color
            lastRim = rim
        }
        if (cachedStroke == null || densityChanged) {
            cachedStroke = Stroke(width = HairlineWidth.toPx() * 2)
        }
        lastDensity = density
        lastFontScale = fontScale

        drawOutline(cachedOutline!!, cachedBrush!!, style = cachedStroke!!)
    }
}

/**
 * The hairline's light as a brush that fits whatever it paints, for components that take a
 * border, like menus: lit at the top-left and gone 70% of the way along the light.
 */
fun hairlineBrush(color: Color, rim: GlassRim, topFadePx: Float): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val end = when (rim) {
            GlassRim.Full -> {
                val dx = sin(LightAngle).toFloat()
                val dy = cos(LightAngle).toFloat()
                val reach = (abs(size.width * dx) + abs(size.height * dy)) * 0.7f
                Offset(dx * reach, dy * reach)
            }
            // Straight down and gone within 24dp, so only the top edge shows.
            GlassRim.Top -> Offset(0f, topFadePx.coerceAtMost(size.height))
        }
        return LinearGradientShader(Offset.Zero, end, listOf(color, color.copy(alpha = 0f)))
    }
}

/** The 1dp hairline as a border, for components that draw their own container. */
@Composable
fun glassBorder(color: Color, rim: GlassRim = GlassRim.Full): BorderStroke {
    val topFade = with(LocalDensity.current) { TopRimFade.toPx() }
    return remember(color, rim, topFade) { BorderStroke(HairlineWidth, hairlineBrush(color, rim, topFade)) }
}

private val TopRimFade = 24.dp
