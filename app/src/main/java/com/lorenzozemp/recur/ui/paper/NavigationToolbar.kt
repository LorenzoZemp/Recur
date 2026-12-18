package com.lorenzozemp.recur.ui.paper

import android.graphics.BlurMaskFilter
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalFloatingToolbar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.ui.NavigationLayout
import com.lorenzozemp.recur.ui.theme.RecurDimens
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The four destinations, in toolbar order. */
enum class RecurTab(
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    // The list glyph has no separate filled drawing, so it is used for both states.
    Home(R.string.tab_home, R.drawable.ic_list, R.drawable.ic_list),
    Spending(R.string.tab_spending, R.drawable.ic_bar_chart, R.drawable.ic_bar_chart_filled),
    Calendar(R.string.tab_calendar, R.drawable.ic_calendar_month, R.drawable.ic_calendar_month_filled),
    Settings(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled);

    /** Settings has nothing to add to, so the add button leaves while it is open. */
    val showsAdd: Boolean get() = this != Settings

    /** Spending and Calendar are empty pages until something is added, so they wait greyed out. */
    val needsSubscriptions: Boolean get() = this == Spending || this == Calendar
}

/**
 * The floating pill that moves between the four destinations, with the add
 * button docked to it. It never hides on scroll because it is the only way
 * between screens.
 *
 * On phones it lies centred along the bottom. On wide screens [layout] moves
 * it into the bottom corner on [side]: still lying down with its label when
 * the window is upright, stood on end with icons only when it is on its side.
 */
@Composable
fun NavigationToolbar(
    selected: RecurTab,
    onSelect: (RecurTab) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    hasSubscriptions: Boolean = true,
    layout: NavigationLayout = NavigationLayout.Centered,
    side: ToolbarSide = ToolbarSide.Right,
    showLabel: Boolean = LocalWindowInfo.current.containerDpSize.width >= LabelMinWidth,
) {
    val haptics = LocalHapticFeedback.current
    val select = remember(selected, onSelect, haptics) {
        { tab: RecurTab ->
            if (tab != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSelect(tab)
        }
    }
    when (layout) {
        // Narrow phones cannot fit a label beside four icons and the add button.
        NavigationLayout.Centered -> HorizontalToolbar(
            selected = selected,
            onSelect = select,
            onAdd = onAdd,
            hasSubscriptions = hasSubscriptions,
            showLabel = showLabel,
            addFirst = false,
            modifier = modifier,
        )
        NavigationLayout.HorizontalCorner -> {
            // The add button takes the corner. Left is a side of the screen, so in a
            // right-to-left language the corner on the left is the end of the row.
            val leftIsStart = LocalLayoutDirection.current == LayoutDirection.Ltr
            val addFirst = (side == ToolbarSide.Left) == leftIsStart
            HorizontalToolbar(selected, select, onAdd, hasSubscriptions, showLabel = true, addFirst = addFirst, modifier = modifier)
        }
        NavigationLayout.VerticalCorner -> VerticalToolbar(selected, select, onAdd, hasSubscriptions, side, modifier)
    }
}

// Below this width the selected destination stays icon-only.
internal val LabelMinWidth = 400.dp

/** The pill lying down, with the add button at one end. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HorizontalToolbar(
    selected: RecurTab,
    onSelect: (RecurTab) -> Unit,
    onAdd: () -> Unit,
    hasSubscriptions: Boolean,
    showLabel: Boolean,
    addFirst: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    // The pill slides into the space the add button leaves on Settings.
    val addButton: @Composable (Modifier) -> Unit = { padding ->
        AnimatedVisibility(
            visible = selected.showsAdd,
            enter = expandHorizontally(motion.fastSpatialSpec(), clip = false) +
                scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
            exit = shrinkHorizontally(motion.fastSpatialSpec(), clip = false) +
                scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            Box(padding) {
                AddFab(onAdd, Modifier.size(RecurDimens.toolbar))
            }
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (addFirst) addButton(Modifier.padding(end = RecurDimens.space3))
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier.toolbarGlass(),
            colors = toolbarColors(),
            contentPadding = PaddingValues(horizontal = RecurDimens.space3),
            // The glass casts its own faint shadow, away from the light.
            expandedShadowElevation = 0.dp,
        ) {
            for (tab in RecurTab.entries) {
                val enabled = hasSubscriptions || !tab.needsSubscriptions
                ToolbarDestination(tab, tab == selected, showLabel, TooltipAnchorPosition.Above, enabled) { onSelect(tab) }
            }
        }
        if (!addFirst) addButton(Modifier.padding(start = RecurDimens.space3))
    }
}

/** The pill stood on end with the add button under it, for wide windows on their side. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VerticalToolbar(
    selected: RecurTab,
    onSelect: (RecurTab) -> Unit,
    onAdd: () -> Unit,
    hasSubscriptions: Boolean,
    side: ToolbarSide,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    // Names appear on the side facing the content, where there is room for them.
    val tooltipSide = if (side == ToolbarSide.Left) TooltipAnchorPosition.Right else TooltipAnchorPosition.Left
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        VerticalFloatingToolbar(
            expanded = true,
            modifier = Modifier.toolbarGlass(),
            colors = toolbarColors(),
            contentPadding = PaddingValues(vertical = RecurDimens.space3),
            expandedShadowElevation = 0.dp,
        ) {
            for (tab in RecurTab.entries) {
                val enabled = hasSubscriptions || !tab.needsSubscriptions
                ToolbarDestination(tab, tab == selected, showLabel = false, tooltipSide, enabled, upright = true) { onSelect(tab) }
            }
        }
        // The pill settles into the corner as the add button leaves on Settings.
        AnimatedVisibility(
            visible = selected.showsAdd,
            enter = expandVertically(motion.fastSpatialSpec(), clip = false) +
                scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
            exit = shrinkVertically(motion.fastSpatialSpec(), clip = false) +
                scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            Box(Modifier.padding(top = RecurDimens.space3)) {
                AddFab(onAdd, Modifier.size(RecurDimens.toolbar))
            }
        }
    }
}

// The container is see-through so the glass behind it shows; the toolbar is a pill at any size.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun toolbarColors() = FloatingToolbarDefaults.standardFloatingToolbarColors(
    toolbarContainerColor = Color.Transparent,
    toolbarContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Modifier.toolbarGlass() = glass(LocalGlassState.current, GlassDefaults.style(), CircleShape)

/**
 * One destination in the toolbar. The selected one grows a tonal pill: wider
 * with its name when the toolbar lies down, taller when it is [upright].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolbarDestination(
    tab: RecurTab,
    isSelected: Boolean,
    showLabel: Boolean,
    tooltipPosition: TooltipAnchorPosition,
    enabled: Boolean = true,
    upright: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val label = stringResource(tab.labelRes)
    val interactions = remember { MutableInteractionSource() }
    val pillState = animateColorAsState(
        targetValue = if (isSelected) colors.secondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffectsSpec(),
        label = "destination pill",
    )
    val tintState = animateColorAsState(
        targetValue = when {
            isSelected -> colors.onSecondaryContainer
            enabled -> colors.onSurfaceVariant
            // Material's strength for anything switched off.
            else -> colors.onSurface.copy(alpha = 0.38f)
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "destination tint",
    )
    val uprightHeightState = if (upright) {
        animateDpAsState(
            targetValue = if (isSelected) UprightSelectedHeight else RecurDimens.toolbarItem,
            animationSpec = motion.fastSpatialSpec(),
            label = "destination height",
        )
    } else null
    // A long press shows the name, for the destinations whose label is hidden.
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(tooltipPosition),
        tooltip = { GlassTooltip(label) },
        state = rememberTooltipState(),
    ) {
        // The touch target is bigger than the pill, so the ripple is drawn by
        // the pill instead. Drawn here it would show as a square.
        Box(
            modifier = Modifier
                .then(
                    if (uprightHeightState != null) {
                        Modifier.layout { measurable, constraints ->
                            val fixedWidth = constraints.constrainWidth(RecurDimens.tapMin.roundToPx())
                            val fixedHeight = constraints.constrainHeight(
                                max(RecurDimens.tapMin, uprightHeightState.value).roundToPx(),
                            )
                            val placeable = measurable.measure(Constraints.fixed(fixedWidth, fixedHeight))
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    } else {
                        Modifier.height(RecurDimens.tapMin)
                    }
                )
                .selectable(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = interactions,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .then(
                        if (uprightHeightState != null) {
                            Modifier.layout { measurable, constraints ->
                                val fixedWidth = constraints.constrainWidth(RecurDimens.toolbarItem.roundToPx())
                                val fixedHeight = constraints.constrainHeight(uprightHeightState.value.roundToPx())
                                val placeable = measurable.measure(Constraints.fixed(fixedWidth, fixedHeight))
                                layout(placeable.width, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                        } else {
                            Modifier.height(RecurDimens.toolbarItem).widthIn(min = RecurDimens.tapMin)
                        }
                    )
                    .clip(CircleShape)
                    .drawBehind { drawRect(pillState.value) }
                    .indication(interactions, ripple())
                    .then(if (upright) Modifier else Modifier.padding(horizontal = RecurDimens.space4)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(if (isSelected) tab.selectedIcon else tab.icon),
                    tint = { tintState.value },
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                AnimatedVisibility(
                    visible = isSelected && showLabel,
                    enter = expandHorizontally(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = shrinkHorizontally(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) {
                    Text(
                        text = label,
                        // The destination already announces its name.
                        modifier = Modifier.padding(start = RecurDimens.space3, end = RecurDimens.space2).clearAndSetSemantics {},
                        color = colors.onSecondaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

// The selected destination's pill when the toolbar is upright; the others are a circle.
private val UprightSelectedHeight = 56.dp

/**
 * The add button, docked to the toolbar: primary-tinted glass that swells into
 * a six-sided cookie while pressed.
 */
@Composable
fun AddFab(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val currentSpec by rememberUpdatedState(MaterialTheme.motionScheme.fastSpatialSpec<Float>())
    val interactions = remember { MutableInteractionSource() }
    val morph = remember { Animatable(0f) }
    LaunchedEffect(interactions) {
        var pressIn: Job? = null
        interactions.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressIn = launch { morph.animateTo(1f, currentSpec) }
                // Waits for the cookie to finish forming, so a quick tap still shows it.
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    pressIn?.join()
                    morph.animateTo(0f, currentSpec)
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val style = GlassDefaults.style(tint = colors.primaryContainer)
    val glassState = LocalGlassState.current
    val cookieShape = remember(morph) { CookieMorphShape { morph.value } }
    Box(
        modifier = modifier
            .defaultMinSize(RecurDimens.toolbar, RecurDimens.toolbar)
            .drawWithCache {
                val path = Path()
                val matrix = Matrix()
                val shadowOffset = Offset(1.dp.toPx(), 3.dp.toPx())
                val shadowPaint = Paint().apply {
                    color = Color.Black.copy(alpha = 0.07f)
                    nativePaint.maskFilter = BlurMaskFilter(12.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                onDrawBehind {
                    fillCookiePath(morph.value, size, path, matrix)
                    drawIntoCanvas { canvas ->
                        canvas.save()
                        canvas.translate(shadowOffset.x, shadowOffset.y)
                        canvas.drawPath(path, shadowPaint)
                        canvas.restore()
                    }
                }
            }
            // Glass tinted with the primary container. Its blur, clip and hairline follow the cookie as it forms.
            .graphicsLayer {
                shape = cookieShape
                clip = true
            }
            .then(
                if (style.opaque || glassState == null) {
                    Modifier.background(style.tint)
                } else {
                    Modifier.hazeBlur(HazeInput.Sources(glassState.haze), style.blur)
                }
            )
            .drawWithCache {
                val path = Path()
                val matrix = Matrix()
                val hairlineBrush = hairlineBrush(style.hairlineColor, GlassRim.Full, 24.dp.toPx())
                val stroke = Stroke(width = 1.dp.toPx() * 2)
                onDrawWithContent {
                    drawContent()
                    fillCookiePath(morph.value, size, path, matrix)
                    drawPath(path, hairlineBrush, style = stroke)
                }
            }
            // Direct clickable with a stable ripple rather than Surface/FAB, so morphing the shape
            // doesn't recreate the ripple indication node on every frame of a press.
            .clickable(
                interactionSource = interactions,
                indication = ripple(color = colors.onPrimaryContainer),
                role = Role.Button,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onAdd()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_add),
            contentDescription = stringResource(R.string.action_add_subscription),
            tint = colors.onPrimaryContainer,
        )
    }
}

// Working out how one outline bends into the other is costly, so it is done once.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SquareToCookie by lazy {
    val square = RoundedPolygon.rectangle(width = 1f, height = 1f, rounding = CornerRounding(0.3f), centerX = 0.5f, centerY = 0.5f)
    Morph(square, MaterialShapes.Cookie6Sided)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun fillCookiePath(
    progress: Float,
    size: Size,
    path: Path,
    matrix: Matrix,
) {
    // The morph is drawn in a 1 by 1 box, so it is stretched to the button and re-centred.
    path.rewind()
    SquareToCookie.toPath(progress, path)
    matrix.reset()
    matrix.scale(x = size.width, y = size.height)
    path.transform(matrix)
    path.translate(size.center - path.getBounds().center)
}

/** The add button's outline: a rounded square at 0, a six-sided cookie at 1. */
private class CookieMorphShape(private val progress: () -> Float) : Shape {
    private val path = Path()
    private val matrix = Matrix()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        fillCookiePath(progress(), size, path, matrix)
        return Outline.Generic(path)
    }
}
