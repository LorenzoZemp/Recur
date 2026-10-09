package com.lorenzozemp.recur.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.paper.GroupLabel
import com.lorenzozemp.recur.ui.paper.MenuValue
import com.lorenzozemp.recur.ui.paper.RecurSwitch
import com.lorenzozemp.recur.ui.paper.ScreenTitle
import com.lorenzozemp.recur.ui.paper.SegmentGroup
import com.lorenzozemp.recur.ui.paper.SegmentPosition
import com.lorenzozemp.recur.ui.paper.SegmentRow
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType

/** Everything Settings can ask the view model to do. */
class SettingsActions(
    val onSortOrder: (SubscriptionSortOrder) -> Unit,
    val onAppearance: (AppAppearance) -> Unit,
    val onWallpaperColors: (Boolean) -> Unit,
    val onToolbarSide: (ToolbarSide) -> Unit,
    /** Enabled, whether notification permission is granted, and whether Android would ask again. */
    val onReminders: (enabled: Boolean, permissionGranted: Boolean, canAskAgain: Boolean) -> Unit,
    val onDismissSystemSettingsOffer: () -> Unit,
    val onOpenPrivacy: () -> Unit,
)

/**
 * Preferences with their controls inline. There is only one place to go
 * from here (Privacy), so no row ever holds two tappable destinations.
 */
@Composable
fun SettingsScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    /** False on phones that never unfold, where the toolbar has no side to choose. */
    showToolbarSide: Boolean = false,
) {
    val preferences = state.preferences
    val onRemindersSwitch = rememberReminderSwitchHandler(actions.onReminders)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = RecurDimens.space6),
    ) {
        ScreenTitle(stringResource(R.string.settings_title), Modifier.padding(bottom = RecurDimens.space3))

        GroupLabel(stringResource(R.string.settings_preferences))
        SegmentGroup {
            SegmentRow(SegmentPosition.First, leadingIcon = R.drawable.ic_swap_vert) {
                RowTitle(stringResource(R.string.settings_sort_by), Modifier.weight(1f))
                MenuValue(
                    label = stringResource(R.string.settings_sort_by),
                    selected = preferences.sortOrder,
                    options = SubscriptionSortOrder.entries,
                    titleRes = { it.titleRes },
                    onSelect = actions.onSortOrder,
                )
            }
            ChoiceRow(
                icon = R.drawable.ic_contrast,
                label = stringResource(R.string.settings_appearance),
                options = AppAppearance.entries,
                selected = preferences.appearance,
                titleRes = { it.titleRes },
                onSelect = actions.onAppearance,
            )
            SegmentRow(SegmentPosition.Middle, minHeight = RecurDimens.rowSubscription, leadingIcon = R.drawable.ic_palette) {
                RowTitle(
                    stringResource(R.string.settings_wallpaper_colors),
                    Modifier.weight(1f),
                    supporting = stringResource(R.string.settings_wallpaper_colors_note),
                )
                RecurSwitch(
                    checked = preferences.useWallpaperColors,
                    onCheckedChange = actions.onWallpaperColors,
                    label = stringResource(R.string.settings_wallpaper_colors),
                )
            }
            if (showToolbarSide) {
                ChoiceRow(
                    icon = R.drawable.ic_swap_horiz,
                    label = stringResource(R.string.settings_toolbar_side),
                    supporting = stringResource(R.string.settings_toolbar_side_note),
                    options = ToolbarSide.entries,
                    selected = preferences.toolbarSide,
                    titleRes = { it.titleRes },
                    onSelect = actions.onToolbarSide,
                )
            }
            SegmentRow(SegmentPosition.Last, minHeight = RecurDimens.rowSubscription, leadingIcon = R.drawable.ic_notifications) {
                RowTitle(
                    stringResource(R.string.settings_reminders),
                    Modifier.weight(1f),
                    supporting = stringResource(R.string.settings_reminders_note),
                )
                RecurSwitch(
                    checked = state.reminders.isOn,
                    onCheckedChange = onRemindersSwitch,
                    label = stringResource(R.string.settings_reminders),
                    // Held still while permission and scheduling are being sorted out.
                    enabled = !state.reminders.isChanging,
                )
            }
        }

        GroupLabel(stringResource(R.string.settings_about), Modifier.padding(top = RecurDimens.space7))
        SegmentRow(
            SegmentPosition.Only,
            minHeight = RecurDimens.rowSubscription,
            leadingIcon = R.drawable.ic_front_hand,
            onClick = actions.onOpenPrivacy,
        ) {
            RowTitle(
                stringResource(R.string.settings_stored_on_device),
                Modifier.weight(1f),
                supporting = stringResource(R.string.settings_no_account),
            )
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            stringResource(R.string.settings_signature, appVersion()),
            style = RecurType.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = RecurDimens.space7),
        )
    }

    if (state.reminders.offerSystemSettings) {
        NotificationsOffDialog(actions.onDismissSystemSettingsOffer)
    }
}

/**
 * Turning reminders on needs notification permission first. Android shows
 * its prompt at most twice; after that only system settings can grant it,
 * which is what "can ask again" being false means.
 */
@Composable
private fun rememberReminderSwitchHandler(
    onReminders: (enabled: Boolean, permissionGranted: Boolean, canAskAgain: Boolean) -> Unit,
): (Boolean) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = Manifest.permission.POST_NOTIFICATIONS
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val canAskAgain = activity?.shouldShowRequestPermissionRationale(permission) == true
        onReminders(true, granted, canAskAgain)
    }
    return { enabled ->
        val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        when {
            !enabled -> onReminders(false, true, true)
            granted -> onReminders(true, true, true)
            else -> launcher.launch(permission)
        }
    }
}

@Composable
private fun RowTitle(title: String, modifier: Modifier = Modifier, supporting: String? = null) {
    Column(modifier = modifier) {
        Text(title, style = RecurType.titleMedium)
        if (supporting != null) {
            Text(supporting, style = RecurType.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A few choices that fit on one line, so they are buttons side by side rather than a menu. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ChoiceRow(
    icon: Int,
    label: String,
    options: List<T>,
    selected: T,
    titleRes: (T) -> Int,
    onSelect: (T) -> Unit,
    supporting: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clipSegment()
            .padding(horizontal = RecurDimens.space5, vertical = RecurDimens.space4),
        verticalArrangement = Arrangement.spacedBy(RecurDimens.space3),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = colors.primary)
            RowTitle(label, supporting = supporting)
        }
        Row(
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, option ->
                ToggleButton(
                    checked = option == selected,
                    onCheckedChange = { if (it) onSelect(option) },
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = colors.surfaceContainerHigh,
                        // on-surface, not the muted variant: that is only 4.4:1 on this fill.
                        contentColor = colors.onSurface,
                        checkedContainerColor = colors.primary,
                        checkedContentColor = colors.onPrimary,
                    ),
                ) {
                    Text(stringResource(titleRes(option)), style = RecurType.labelLargeEmphasized, maxLines = 1)
                }
            }
        }
    }
}

/** The middle-segment background, for a row whose content is laid out by hand. */
@Composable
private fun Modifier.clipSegment(): Modifier = this
    .clip(RoundedCornerShape(RecurDimens.radiusSeam))
    .background(MaterialTheme.colorScheme.surfaceContainerLow)

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
}

/** Shown after a refusal Android won't ask about again, since only system settings can undo it. */
@Composable
private fun NotificationsOffDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_off_title)) },
        text = { Text(stringResource(R.string.notifications_off_message)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }) { Text(stringResource(R.string.notifications_open_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val SubscriptionSortOrder.titleRes: Int
    get() = when (this) {
        SubscriptionSortOrder.NextPayment -> R.string.sort_next_payment
        SubscriptionSortOrder.OldestFirst -> R.string.sort_oldest_first
        SubscriptionSortOrder.PriceDescending -> R.string.sort_price_descending
        SubscriptionSortOrder.PriceAscending -> R.string.sort_price_ascending
        SubscriptionSortOrder.NameAscending -> R.string.sort_name_ascending
        SubscriptionSortOrder.NameDescending -> R.string.sort_name_descending
    }

private val AppAppearance.titleRes: Int
    get() = when (this) {
        AppAppearance.System -> R.string.appearance_system
        AppAppearance.Light -> R.string.appearance_light
        AppAppearance.Dark -> R.string.appearance_dark
    }

private val ToolbarSide.titleRes: Int
    get() = when (this) {
        ToolbarSide.Left -> R.string.toolbar_side_left
        ToolbarSide.Right -> R.string.toolbar_side_right
    }
