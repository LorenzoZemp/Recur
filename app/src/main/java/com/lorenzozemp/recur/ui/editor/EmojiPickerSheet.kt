package com.lorenzozemp.recur.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.emoji.EmojiCategory
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType

/**
 * Chooses an emoji by category. The choice is only pending while the sheet
 * is open; nothing changes on the editor until Done.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmojiPickerContent(
    initialSelection: String,
    onCancel: () -> Unit,
    onDone: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pending by rememberSaveable { mutableStateOf(initialSelection) }
    var category by rememberSaveable { mutableStateOf(EmojiCategory.All) }
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = RecurDimens.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
            }
            Text(
                stringResource(R.string.emoji_picker_title),
                style = RecurType.titleMediumEmphasized,
                modifier = Modifier.weight(1f).padding(start = RecurDimens.space2).semantics { heading() },
            )
            Button(onClick = { onDone(pending) }, modifier = Modifier.padding(end = RecurDimens.space4)) {
                Text(stringResource(R.string.action_done))
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = RecurDimens.space6, vertical = RecurDimens.space3),
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
        ) {
            items(EmojiCategory.entries, key = { it.name }) { option ->
                val isSelected = option == category
                FilterChip(
                    selected = isSelected,
                    onClick = { category = option },
                    label = { Text(stringResource(option.titleRes)) },
                    // A filled chip with a tick says "selected" without relying on colour alone.
                    leadingIcon = if (isSelected) {
                        { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.secondaryContainer,
                        selectedLabelColor = colors.onSecondaryContainer,
                        selectedLeadingIconColor = colors.onSecondaryContainer,
                        labelColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }

        val glyphSize = with(LocalDensity.current) { 32.dp.toSp() }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(
                start = RecurDimens.space6, end = RecurDimens.space6,
                top = RecurDimens.space3, bottom = RecurDimens.space8,
            ),
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
            verticalArrangement = Arrangement.spacedBy(RecurDimens.space3),
        ) {
            items(category.options, key = { it.id }) { option ->
                val isSelected = option.glyph == pending
                val name = stringResource(option.nameRes)
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(RecurDimens.radiusCell))
                        .background(if (isSelected) colors.secondaryContainer else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton) { pending = option.glyph }
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(option.glyph, fontSize = glyphSize, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}
