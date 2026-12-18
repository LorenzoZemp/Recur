package com.lorenzozemp.recur.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.emoji.EmojiCategory
import com.lorenzozemp.recur.ui.paper.GlassDefaults
import com.lorenzozemp.recur.ui.paper.glassBorder
import com.lorenzozemp.recur.ui.paper.glassShadow
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Emoji per row in the picker. */
private const val PICKER_COLUMNS = 6

/** The circle behind the selected emoji; a little larger than the 48dp touch target. */
private val SelectedCircle = 52.dp

/** Where each category's heading sits in the grid: a heading, then its emoji, and so on. */
private val HeadingIndex: List<Int> = run {
    var next = 0
    EmojiCategory.entries.map { category -> next.also { next += 1 + category.options.size } }
}

/**
 * Every emoji in one list, grouped under category headings. Tapping one
 * calls [onPick] straight away; the chips along the top jump to a category.
 *
 * [onJump] runs when a chip is tapped, so the sheet can open fully: at half
 * height the later categories sit below the bottom of the screen. It returns
 * once the sheet has finished opening.
 */
@Composable
fun EmojiPickerContent(
    selection: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onJump: suspend () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // Always opens at the first category, Entertainment, with its chip chosen.
    val grid = rememberLazyGridState()
    val chips = rememberLazyListState()
    // The last categories can't scroll all the way to the top, so a tapped
    // chip stays chosen until the list is dragged by hand.
    var tapped by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(grid) {
        grid.interactionSource.interactions.collect { if (it is DragInteraction.Start) tapped = null }
    }
    val current by remember {
        derivedStateOf {
            tapped ?: if (!grid.canScrollForward) EmojiCategory.entries.lastIndex
            else HeadingIndex.indexOfLast { it <= grid.firstVisibleItemIndex }.coerceAtLeast(0)
        }
    }
    // Keep the chosen chip on screen as the list moves through categories.
    LaunchedEffect(current) { chips.animateScrollToItem(current) }

    val chipGlass = GlassDefaults.style(tint = GlassDefaults.raisedTint(), opaque = true)
    val chipShape = FilterChipDefaults.shape
    val unselectedBorder = glassBorder(chipGlass.hairlineColor)
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = chipGlass.tint,
        selectedContainerColor = colors.secondaryContainer,
        selectedLabelColor = colors.onSecondaryContainer,
        selectedLeadingIconColor = colors.onSecondaryContainer,
        labelColor = colors.onSurfaceVariant,
    )
    val title = stringResource(R.string.emoji_picker_title)
    Column(modifier = modifier.fillMaxWidth().semantics { paneTitle = title }) {
        LazyRow(
            state = chips,
            contentPadding = PaddingValues(horizontal = RecurDimens.space6, vertical = RecurDimens.space3),
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
        ) {
            itemsIndexed(
                EmojiCategory.entries,
                key = { _, category -> category.name },
                contentType = { _, _ -> "category_chip" },
            ) { index, category ->
                CategoryChip(
                    titleRes = category.titleRes,
                    isSelectedProvider = { index == current },
                    chipShape = chipShape,
                    unselectedBorder = unselectedBorder,
                    chipColors = chipColors,
                    onClick = {
                        tapped = index
                        scope.launch {
                            // Open the sheet and scroll together, as one movement.
                            coroutineScope {
                                launch { onJump() }
                                launch { grid.animateScrollToItem(HeadingIndex[index]) }
                            }
                            // The list gets shorter as the sheet reaches full height, so a
                            // scroll that ended first stops short and leaves the last row
                            // under the gesture bar. Finish it now the sheet has settled.
                            grid.animateScrollToItem(HeadingIndex[index])
                        }
                    },
                )
            }
        }

        val glyphSize = with(LocalDensity.current) { 28.dp.toSp() }
        val emojiRipple = ripple(bounded = false, radius = SelectedCircle / 2)
        // The grid scrolls behind the gesture bar; this lets the last row clear it.
        val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyVerticalGrid(
            columns = GridCells.Fixed(PICKER_COLUMNS),
            state = grid,
            contentPadding = PaddingValues(
                start = RecurDimens.space4, end = RecurDimens.space4, bottom = navigationBar + RecurDimens.space8,
            ),
            verticalArrangement = Arrangement.spacedBy(RecurDimens.space2),
        ) {
            EmojiCategory.entries.forEach { category ->
                item(
                    key = "heading-${category.name}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "heading",
                ) {
                    Text(
                        text = stringResource(category.titleRes),
                        style = RecurType.labelLargeEmphasized,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = RecurDimens.space3, top = RecurDimens.space4, bottom = RecurDimens.space2)
                            .semantics { heading() },
                    )
                }
                items(category.options, key = { it.id }, contentType = { "emoji" }) { option ->
                    val isSelected = option.glyph == selection
                    val name = stringResource(option.nameRes)
                    Box(
                        modifier = Modifier
                            .height(SelectedCircle)
                            .selectable(
                                selected = isSelected,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = emojiRipple,
                                role = Role.RadioButton,
                            ) { onPick(option.glyph) }
                            .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Box(Modifier.size(SelectedCircle).background(colors.secondaryContainer, CircleShape))
                        }
                        Text(option.glyph, fontSize = glyphSize, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    titleRes: Int,
    isSelectedProvider: () -> Boolean,
    chipShape: Shape,
    unselectedBorder: BorderStroke,
    chipColors: SelectableChipColors,
    onClick: () -> Unit,
) {
    val isSelected = isSelectedProvider()
    // Glass chips: there's nothing moving behind them in the sheet, so the tint
    // is solid, lifted off the sheet by the lit hairline and a soft shadow. The
    // chosen chip is solid secondary container and casts the same shadow.
    FilterChip(
        modifier = Modifier.glassShadow(chipShape),
        shape = chipShape,
        border = if (isSelected) null else unselectedBorder,
        selected = isSelected,
        onClick = onClick,
        label = { Text(stringResource(titleRes)) },
        // A filled chip with a tick says "selected" without relying on colour alone.
        leadingIcon = if (isSelected) {
            { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
        colors = chipColors,
    )
}
