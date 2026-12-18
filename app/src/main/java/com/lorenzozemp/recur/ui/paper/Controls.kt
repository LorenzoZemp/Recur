package com.lorenzozemp.recur.ui.paper

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipScope
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

private val MenuChipShape = RoundedCornerShape(RecurDimens.radiusChip)

/** The current choice in a row, in the accent colour, opening a menu of the others. */
@Composable
fun <T> MenuValue(
    label: String,
    selected: T,
    options: List<T>,
    titleRes: (T) -> Int,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    var isOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val selectedTitle = stringResource(titleRes(selected))
    Box {
        Row(
            modifier = Modifier
                .clip(MenuChipShape)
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
        // Glass in its own window: nothing behind it can blur, so the tint is solid, but it keeps
        // the lit hairline and soft shadow of the rest of the control layer.
        val glass = if (isOpen) GlassDefaults.style(opaque = true) else null
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            shape = MaterialTheme.shapes.large,
            containerColor = glass?.tint ?: Color.Unspecified,
            border = if (glass != null) glassBorder(glass.hairlineColor) else null,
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

/**
 * A snackbar as glass, floating above the toolbar. Material's own Snackbar draws a fixed shadow
 * that would show through the glass as a grey smudge, so this lays out the same pieces itself.
 */
@Composable
fun GlassSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(LocalGlassState.current, GlassDefaults.style(), shape)
            .heightIn(min = 48.dp)
            .padding(start = RecurDimens.space4, end = RecurDimens.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            data.visuals.message,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
        )
        data.visuals.actionLabel?.let { action ->
            TextButton(onClick = data::performAction) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = colors.primary)
            }
        }
    }
}

/**
 * A pill button drawn as solid glass, for buttons that sit in content rather than float over
 * it (Today, Save), so there is nothing moving behind them to blur.
 *
 * Material grows a button's layout to the 48dp touch target but draws its container, and its
 * press ripple, at the smaller visual size. Glass on the outer modifier would fill the whole
 * 48dp and not line up with the ripple, so the button is laid out at its visual size with the
 * glass on it, inside a box that keeps the 48dp of room. Touches just outside the pill still
 * reach it: Compose extends small targets to 48dp when hit testing.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = GlassDefaults.defaultTint(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val style = GlassDefaults.style(tint = tint, opaque = true)
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Button(
                onClick = onClick,
                modifier = Modifier.glass(null, style, CircleShape),
                enabled = enabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = contentColor,
                    disabledContainerColor = Color.Transparent,
                ),
                contentPadding = contentPadding,
                content = content,
            )
        }
    }
}

/**
 * A plain tooltip as glass, for the names shown when a toolbar icon is pressed and held. Like
 * the menus it opens in a window of its own, so its tint is solid, with the lit hairline and
 * the soft shadow. The popup window is only as big as what it draws, so a little clear padding
 * gives the shadow room to fall.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TooltipScope.GlassTooltip(text: String) {
    val glass = GlassDefaults.style(opaque = true)
    val shape = MaterialTheme.shapes.small
    PlainTooltip(
        modifier = Modifier
            .padding(TooltipShadowRoom)
            .glassShadow(shape)
            .clip(shape)
            .glassHairline(shape, glass.hairlineColor),
        shape = shape,
        containerColor = glass.tint,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(text)
    }
}

private val TooltipShadowRoom = 6.dp
