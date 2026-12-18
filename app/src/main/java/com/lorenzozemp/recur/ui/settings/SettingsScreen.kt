package com.lorenzozemp.recur.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lorenzozemp.recur.ui.paper.BackdropDefaults
import com.lorenzozemp.recur.ui.paper.BlurBehindWindow
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.data.AppAppearance
import com.lorenzozemp.recur.data.ToolbarSide
import com.lorenzozemp.recur.domain.CurrencyChoices
import com.lorenzozemp.recur.domain.MoneyFormatter
import com.lorenzozemp.recur.domain.SubscriptionSortOrder
import com.lorenzozemp.recur.ui.PaperSheet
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Everything Settings can ask the view model to do. */
class SettingsActions(
    val onSortOrder: (SubscriptionSortOrder) -> Unit,
    val onAppearance: (AppAppearance) -> Unit,
    val onWallpaperColors: (Boolean) -> Unit,
    val onToolbarSide: (ToolbarSide) -> Unit,
    /** A currency code, or null for "Auto". */
    val onCurrency: (String?) -> Unit,
    /** Enabled, whether notification permission is granted, and whether Android would ask again. */
    val onReminders: (enabled: Boolean, permissionGranted: Boolean, canAskAgain: Boolean) -> Unit,
    val onDismissSystemSettingsOffer: () -> Unit,
    val onOpenPrivacy: () -> Unit,
    /** Opens Google Play's purchase sheet for a beer over this activity. */
    val onBuyBeer: (Activity) -> Unit,
)

/**
 * Preferences with their controls inline. Privacy is the only screen to go
 * to from here; the beer row opens Google Play's sheet instead. No row ever
 * holds two tappable destinations.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    /** False on phones that never unfold, where the toolbar has no side to choose. */
    showToolbarSide: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
) {
    val preferences = state.preferences
    val onRemindersSwitch = rememberReminderSwitchHandler(actions.onReminders)
    var isPickingCurrency by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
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
            val currencyLabel = stringResource(R.string.settings_currency)
            val currencyValue = preferences.currencyCode ?: stringResource(R.string.currency_auto)
            SegmentRow(
                SegmentPosition.Middle,
                onClick = { isPickingCurrency = true },
                modifier = Modifier.semantics { stateDescription = currencyValue },
            ) {
                // The currency's own symbol stands where the other rows have an icon.
                Box(Modifier.size(24.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                    Text(
                        CurrencyChoices.iconSymbol(state.money.currency),
                        style = RecurType.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                RowTitle(currencyLabel, Modifier.weight(1f))
                // Grouped so the value sits against its arrow, like "Sort by" above.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(currencyValue, style = RecurType.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Icon(
                        painterResource(R.drawable.ic_arrow_drop_down),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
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
        // The beer row only appears where Google Play can sell one.
        val tipPrice = state.tipPrice
        SegmentGroup {
            SegmentRow(
                if (tipPrice == null) SegmentPosition.Only else SegmentPosition.First,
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
            if (tipPrice != null) {
                val activity = LocalActivity.current
                SegmentRow(
                    SegmentPosition.Last,
                    minHeight = RecurDimens.rowSubscription,
                    leadingIcon = R.drawable.ic_sports_bar,
                    onClick = { activity?.let(actions.onBuyBeer) },
                ) {
                    RowTitle(
                        stringResource(R.string.settings_tip_title),
                        Modifier.weight(1f),
                        supporting = stringResource(R.string.settings_tip_note),
                    )
                    Text(tipPrice, style = RecurType.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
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

    if (isPickingCurrency) {
        val sheetState = rememberBottomSheetState(SheetValue.Hidden)
        PaperSheet(
            onDismissRequest = { isPickingCurrency = false },
            sheetState = sheetState,
            fullHeight = false,
        ) {
            CurrencyPickerContent(
                locale = state.environment.locale,
                selectedCode = preferences.currencyCode,
                // The sheet stays open after a pick; swiping it down closes it.
                onPick = actions.onCurrency,
            )
        }
    }
}

private data class CurrencyRowModel(
    val code: String,
    val symbol: String,
    val name: String,
)

/**
 * "Auto" first, then every currency Recur offers by name. Tapping one
 * applies it straight away and leaves the sheet open.
 */
@Composable
private fun CurrencyPickerContent(locale: Locale, selectedCode: String?, onPick: (String?) -> Unit) {
    val autoName = stringResource(R.string.currency_auto)
    val autoModel = remember(locale, autoName) {
        val regional = MoneyFormatter.currencyFor(locale)
        CurrencyRowModel(
            code = regional.currencyCode,
            symbol = CurrencyChoices.symbol(regional, locale),
            name = autoName,
        )
    }
    val currencies = remember(locale) {
        CurrencyChoices.sortedByName(locale).map { currency ->
            CurrencyRowModel(
                code = currency.currencyCode,
                symbol = CurrencyChoices.symbol(currency, locale),
                name = currency.getDisplayName(locale),
            )
        }
    }
    val title = stringResource(R.string.settings_currency)
    // The list scrolls behind the gesture bar; this lets the last row clear it.
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier.fillMaxWidth().semantics { paneTitle = title },
        contentPadding = PaddingValues(bottom = navigationBar + RecurDimens.space5),
    ) {
        item(key = "auto", contentType = "currency") {
            CurrencyRow(
                symbol = autoModel.symbol,
                name = autoModel.name,
                // Shows what Auto currently means on this phone.
                code = autoModel.code,
                isSelected = selectedCode == null,
                onClick = { onPick(null) },
            )
        }
        items(currencies, key = { it.code }, contentType = { "currency" }) { model ->
            CurrencyRow(
                symbol = model.symbol,
                name = model.name,
                code = model.code,
                isSelected = model.code == selectedCode,
                onClick = { onPick(model.code) },
            )
        }
    }
}

@Composable
private fun CurrencyRow(symbol: String, name: String, code: String, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = RecurDimens.rowSettings)
            .padding(horizontal = RecurDimens.space7),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A fixed column, wide enough for "CHF", so the names line up.
        Text(
            symbol,
            style = RecurType.titleMediumEmphasized,
            color = colors.primary,
            maxLines = 1,
            modifier = Modifier.width(44.dp + RecurDimens.space4),
        )
        Text(name, style = RecurType.bodyLarge, modifier = Modifier.weight(1f).padding(end = RecurDimens.space4))
        Text(code, style = RecurType.bodyLarge, color = colors.onSurfaceVariant)
        // The tick takes no room until its row is picked, so the codes sit at
        // the edge and the chosen one slides left as its tick grows in.
        AnimatedVisibility(
            visible = isSelected,
            enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
            exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.padding(start = RecurDimens.space4),
            )
        }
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
            .clip(SeamShape)
            .background(colors.surfaceContainerLow)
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

/** The middle-segment shape, for a row whose content is laid out by hand. */
private val SeamShape = RoundedCornerShape(RecurDimens.radiusSeam)

@Volatile
private var cachedAppVersion: String? = null

@Composable
private fun appVersion(): String {
    cachedAppVersion?.let { return it }
    val context = LocalContext.current
    val version by produceState(initialValue = "", context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }.getOrDefault("").also { cachedAppVersion = it }
        }
    }
    return version
}

/** Shown after a refusal Android won't ask about again, since only system settings can undo it. */
@Composable
private fun NotificationsOffDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
            Text(stringResource(R.string.notifications_off_title))
        },
        text = { Text(stringResource(R.string.notifications_off_message)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    )
                }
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
