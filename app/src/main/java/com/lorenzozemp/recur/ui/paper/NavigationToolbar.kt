package com.lorenzozemp.recur.ui.paper

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.RecurDimens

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
    Settings(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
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
    HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onAdd()
                },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.action_add_subscription),
                )
            }
        },
        modifier = modifier,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = colors.surfaceContainerLow,
            toolbarContentColor = colors.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = RecurDimens.space3),
    ) {
        for (tab in RecurTab.entries) {
            ToolbarDestination(
                tab = tab,
                isSelected = tab == selected,
                onClick = {
                    if (tab != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(tab)
                },
            )
        }
    }
}

/** One icon in the toolbar. The selected one widens onto a tonal pill with a filled icon. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolbarDestination(tab: RecurTab, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(tab.labelRes)
    val width by animateDpAsState(
        targetValue = if (isSelected) 56.dp else RecurDimens.tapMin,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "destination width",
    )
    // The icons have no visible label, so a long press shows the name.
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Box(
            modifier = Modifier
                .height(RecurDimens.tapMin)
                .width(width)
                .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .height(RecurDimens.toolbarItem)
                    .width(width)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (isSelected) tab.selectedIcon else tab.icon),
                    contentDescription = null,
                    tint = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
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

/** The add button on its own, used beside the rail on wide layouts. */
@Composable
fun AddFab(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    FloatingActionButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onAdd()
        },
        modifier = modifier,
        shape = RoundedCornerShape(RecurDimens.radiusCell),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.action_add_subscription))
    }
}
