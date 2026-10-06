package com.lorenzozemp.recur.ui.paper

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType

/** The current choice in a row, in the accent colour, opening a menu of the others. */
@Composable
fun <T> MenuValue(
    label: String,
    selected: T,
    options: List<T>,
    @StringRes titleRes: (T) -> Int,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    var isOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val selectedTitle = stringResource(titleRes(selected))
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(RecurDimens.radiusChip))
                .clickable(enabled = enabled, role = Role.DropdownList) { isOpen = true }
                .heightIn(min = 40.dp)
                .padding(start = RecurDimens.space3)
                .alpha(if (enabled) 1f else 0.38f)
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    stateDescription = selectedTitle
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(selectedTitle, style = RecurType.titleMedium, color = colors.primary)
            Icon(painterResource(R.drawable.ic_arrow_drop_down), contentDescription = null, tint = colors.primary)
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            containerColor = colors.surfaceContainerHigh,
        ) {
            for (option in options) {
                DropdownMenuItem(
                    text = { Text(stringResource(titleRes(option)), style = RecurType.bodyLarge) },
                    onClick = { isOpen = false; onSelect(option) },
                    trailingIcon = if (option == selected) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.primary) }
                    } else null,
                )
            }
        }
    }
}


/** Recur's switch: olive when on, with a tick in the thumb so "on" isn't told by colour alone. */
@Composable
fun RecurSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier.semantics { contentDescription = label },
        thumbContent = if (checked) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        } else null,
    )
}
