package com.lorenzozemp.recur.ui.paper

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.RecurDimens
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
}

/**
 * The floating pill that moves between the four destinations, with the add
 * button docked beside it. It never hides on scroll because it is the only
 * way between screens.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NavigationToolbar(
    selected: RecurTab,
    onSelect: (RecurTab) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Narrow phones cannot fit a label beside four icons and the add button.
        val showLabel = maxWidth >= LabelMinWidth
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = colors.surfaceContainerLow,
                    toolbarContentColor = colors.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(horizontal = RecurDimens.space3),
                expandedShadowElevation = FloatingToolbarDefaults.ContainerExpandedElevationWithFab,
            ) {
                for (tab in RecurTab.entries) {
                    ToolbarDestination(
                        tab = tab,
                        isSelected = tab == selected,
                        showLabel = showLabel,
                        onClick = {
                            if (tab != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(tab)
                        },
                    )
                }
            }
            // The pill slides back to the centre as the add button leaves.
            AnimatedVisibility(
                visible = selected.showsAdd,
                enter = expandHorizontally(motion.fastSpatialSpec(), clip = false) +
                    scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = shrinkHorizontally(motion.fastSpatialSpec(), clip = false) +
                    scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                AddFab(onAdd, Modifier.padding(start = RecurDimens.space3).size(RecurDimens.toolbar))
            }
        }
    }
}

// Below this width the selected destination stays icon-only.
private val LabelMinWidth = 400.dp

/** One destination in the toolbar. The selected one grows a tonal pill with its name. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolbarDestination(tab: RecurTab, isSelected: Boolean, showLabel: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val label = stringResource(tab.labelRes)
    val interactions = remember { MutableInteractionSource() }
    val pill by animateColorAsState(
        targetValue = if (isSelected) colors.secondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffectsSpec(),
        label = "destination pill",
    )
    // A long press shows the name, for the destinations whose label is hidden.
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        // The touch target is taller than the pill, so the ripple is drawn by
        // the pill instead. Drawn here it would show as a square.
        Box(
            modifier = Modifier
                .height(RecurDimens.tapMin)
                .selectable(
                    selected = isSelected,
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
                    .height(RecurDimens.toolbarItem)
                    .widthIn(min = RecurDimens.tapMin)
                    .clip(CircleShape)
                    .background(pill)
                    .indication(interactions, ripple())
                    .padding(horizontal = RecurDimens.space4),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (isSelected) tab.selectedIcon else tab.icon),
                    contentDescription = null,
                    tint = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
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

/**
 * The same four destinations down the side, for tablets, unfolded phones and
 * landscape. The add button moves to the bottom corner on these layouts.
 */
@Composable
fun RecurNavigationRail(selected: RecurTab, onSelect: (RecurTab) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    NavigationRail(modifier = modifier, containerColor = colors.surfaceContainer) {
        // Centred vertically, where a thumb holding the edge of a tablet rests.
        Spacer(Modifier.weight(1f))
        for (tab in RecurTab.entries) {
            val isSelected = tab == selected
            NavigationRailItem(
                selected = isSelected,
                onClick = {
                    if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(tab)
                },
                icon = { Icon(painterResource(if (isSelected) tab.selectedIcon else tab.icon), contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = colors.secondaryContainer,
                    selectedIconColor = colors.onSecondaryContainer,
                    selectedTextColor = colors.onSurface,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * The add button. It sits beside the toolbar on phones and in the bottom
 * corner on wide layouts, and swells into a six-sided cookie while pressed.
 */
@Composable
fun AddFab(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val interactions = remember { MutableInteractionSource() }
    val morph = remember { Animatable(0f) }
    LaunchedEffect(interactions) {
        var pressIn: Job? = null
        interactions.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressIn = launch { morph.animateTo(1f, spec) }
                // Waits for the cookie to finish forming, so a quick tap still shows it.
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    pressIn?.join()
                    morph.animateTo(0f, spec)
                }
            }
        }
    }
    FloatingActionButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onAdd()
        },
        modifier = modifier,
        shape = CookieMorphShape(morph.value),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interactions,
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.action_add_subscription))
    }
}

// Working out how one outline bends into the other is costly, so it is done once.
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SquareToCookie by lazy {
    val square = RoundedPolygon.rectangle(width = 1f, height = 1f, rounding = CornerRounding(0.3f), centerX = 0.5f, centerY = 0.5f)
    Morph(square, MaterialShapes.Cookie6Sided)
}

/** The add button's outline: a rounded square at 0, a six-sided cookie at 1. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class CookieMorphShape(private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        // The morph is drawn in a 1 by 1 box, so it is stretched to the button and re-centred.
        val path = SquareToCookie.toPath(progress)
        path.transform(Matrix().apply { scale(x = size.width, y = size.height) })
        path.translate(size.center - path.getBounds().center)
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is CookieMorphShape && other.progress == progress
    override fun hashCode() = progress.hashCode()
}
