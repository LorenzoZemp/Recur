package com.lorenzozemp.recur.ui.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.BillingSchedule
import com.lorenzozemp.recur.domain.PaymentFrequency
import com.lorenzozemp.recur.domain.ReminderTime
import com.lorenzozemp.recur.domain.RenewalReminderTiming
import com.lorenzozemp.recur.domain.SubscriptionDraft
import com.lorenzozemp.recur.domain.SubscriptionDraftError
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.EditorState
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.messageRes
import com.lorenzozemp.recur.ui.paper.EmojiHero
import com.lorenzozemp.recur.ui.paper.GroupLabel
import com.lorenzozemp.recur.ui.paper.SegmentGroup
import com.lorenzozemp.recur.ui.paper.SegmentPosition
import com.lorenzozemp.recur.ui.paper.SegmentRow
import com.lorenzozemp.recur.ui.paper.ValidationMessage
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import com.lorenzozemp.recur.ui.titleRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Everything the editor can ask the view model to do. */
class EditorActions(
    val onClose: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onChangeEmoji: () -> Unit,
    val onName: (String) -> Unit,
    val onPrice: (String) -> Unit,
    val onStartDate: (LocalDate) -> Unit,
    val onFrequency: (PaymentFrequency) -> Unit,
    val onReminderTiming: (RenewalReminderTiming) -> Unit,
    val onReminderTime: (ReminderTime) -> Unit,
)

/** The add and edit form. The draft lives in the view model; this only draws it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditorSheetContent(
    editor: EditorState,
    state: RecurUiState,
    actions: EditorActions,
    modifier: Modifier = Modifier,
) {
    val locale = state.environment.locale
    val dates = remember(locale) { DateFormats(locale) }
    val draft = editor.draft
    val validation = draft.validation(locale)
    val focus = LocalFocusManager.current
    val quiet = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxSize()
            // A tap on the paper between groups puts the keyboard away.
            .clickable(interactionSource = quiet, indication = null) { focus.clearFocus() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = RecurDimens.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close))
            }
            Text(
                stringResource(if (editor.isNew) R.string.editor_add_title else R.string.editor_edit_title),
                style = RecurType.titleMediumEmphasized,
                modifier = Modifier.weight(1f).padding(start = RecurDimens.space2).semantics { heading() },
            )
            Button(
                onClick = { focus.clearFocus(); actions.onSave() },
                enabled = !editor.isSaving,
                modifier = Modifier.padding(end = RecurDimens.space4),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = RecurDimens.space6)
                .padding(bottom = RecurDimens.space8),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = RecurDimens.space4),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RecurDimens.space3),
            ) {
                EmojiHero(draft.emoji, description = stringResource(R.string.editor_icon_description, draft.emoji))
                OutlinedButton(onClick = actions.onChangeEmoji) { Text(stringResource(R.string.action_change)) }
            }
            ErrorFor(validation.emojiError, editor.showErrors)

            SegmentRow(SegmentPosition.Only) {
                Text(stringResource(R.string.editor_name), style = RecurType.titleMedium)
                DraftTextField(
                    value = draft.name,
                    onValueChange = actions.onName,
                    label = stringResource(R.string.editor_name),
                    placeholder = "Netflix",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.weight(1f),
                )
            }
            ErrorFor(validation.nameError, editor.showErrors)

            GroupLabel(stringResource(R.string.editor_billing_details), Modifier.padding(top = RecurDimens.space7))
            SegmentGroup {
                val priceLabel = stringResource(R.string.editor_price, state.money.currency.currencyCode)
                SegmentRow(SegmentPosition.First) {
                    Text(priceLabel, style = RecurType.titleMedium)
                    DraftTextField(
                        value = draft.priceText,
                        onValueChange = actions.onPrice,
                        label = priceLabel,
                        placeholder = state.money.pricePlaceholder,
                        tabular = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.weight(1f),
                    )
                }
                SegmentRow(SegmentPosition.Middle) {
                    Text(stringResource(R.string.editor_start_date), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
                    StartDateValue(draft.startDate, dates, actions.onStartDate)
                }
                SegmentRow(SegmentPosition.Last) {
                    Text(stringResource(R.string.editor_frequency), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
                    MenuValue(
                        label = stringResource(R.string.editor_frequency),
                        selected = draft.frequency,
                        options = PaymentFrequency.entries,
                        titleRes = { it.titleRes },
                        onSelect = actions.onFrequency,
                    )
                }
            }
            ErrorFor(validation.priceError, editor.showErrors)

            GroupLabel(stringResource(R.string.editor_reminder), Modifier.padding(top = RecurDimens.space7))
            ReminderGroup(draft, state.preferences.remindersEnabled, dates, actions)

            GroupLabel(stringResource(R.string.editor_next_payment), Modifier.padding(top = RecurDimens.space7))
            SegmentRow(SegmentPosition.Only, leadingIcon = R.drawable.ic_calendar_month) {
                val next = BillingSchedule.nextPaymentDate(draft.startDate, draft.frequency, state.today)
                Text(
                    stringResource(R.string.editor_next_payment_sentence, dates.full(next)),
                    style = RecurType.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!editor.isNew) {
                TextButton(
                    onClick = actions.onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = RecurDimens.space7),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.action_delete_subscription), Modifier.padding(start = RecurDimens.space3))
                }
            }
        }
    }
}

@Composable
private fun ErrorFor(error: SubscriptionDraftError?, show: Boolean) {
    if (error == null || !show) return
    val text = when (error) {
        SubscriptionDraftError.NameTooLong -> stringResource(error.messageRes, SubscriptionDraft.MAX_NAME_LENGTH)
        SubscriptionDraftError.PriceOutOfRange -> stringResource(error.messageRes, "9,999")
        else -> stringResource(error.messageRes)
    }
    ValidationMessage(text)
}

/** The per-subscription reminder choices. They stay editable only while reminders are on in Settings. */
@Composable
private fun ReminderGroup(
    draft: SubscriptionDraft,
    remindersEnabled: Boolean,
    dates: DateFormats,
    actions: EditorActions,
) {
    SegmentGroup {
        SegmentRow(SegmentPosition.First) {
            Text(stringResource(R.string.editor_remind_me), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
            MenuValue(
                label = stringResource(R.string.editor_remind_me),
                selected = draft.reminderTiming,
                options = RenewalReminderTiming.entries,
                titleRes = { it.titleRes },
                onSelect = actions.onReminderTiming,
                enabled = remindersEnabled,
            )
        }
        SegmentRow(if (remindersEnabled) SegmentPosition.Last else SegmentPosition.Middle) {
            Text(stringResource(R.string.editor_reminder_time), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
            ReminderTimeValue(
                time = draft.reminderTime,
                dates = dates,
                onChange = actions.onReminderTime,
                // A time means nothing while this subscription's reminder is off.
                enabled = remindersEnabled && draft.reminderTiming != RenewalReminderTiming.Off,
            )
        }
        if (!remindersEnabled) {
            SegmentRow(SegmentPosition.Last) {
                Text(
                    stringResource(R.string.editor_reminders_off_note),
                    style = RecurType.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A right-aligned text field inside a row.
 *
 * It keeps its own cursor position and only takes the text back from the
 * draft when the two differ, which happens when the view model tidies what
 * was typed (collapsing a pasted line break, trimming to the length limit).
 */
@Composable
private fun DraftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier = Modifier,
    tabular: Boolean = false,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    val colors = MaterialTheme.colorScheme
    val style = (if (tabular) RecurType.bodyLargeTabular else RecurType.bodyLarge)
        .copy(color = colors.onSurface, textAlign = TextAlign.End)

    BasicTextField(
        value = field,
        onValueChange = {
            field = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier.heightIn(min = 40.dp).semantics { contentDescription = label },
        textStyle = style,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.fillMaxWidth()) {
                if (field.text.isEmpty()) {
                    Text(placeholder, style = style.copy(color = colors.onSurfaceVariant.copy(alpha = 0.6f)))
                }
                inner()
            }
        },
    )
}

/** The current choice in a row, in the accent colour, opening a menu of the others. */
@Composable
private fun <T> MenuValue(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartDateValue(date: LocalDate, dates: DateFormats, onChange: (LocalDate) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    ValueButton(dates.full(date), stringResource(R.string.editor_start_date)) { isOpen = true }
    if (!isOpen) return

    // The picker works in UTC milliseconds; a calendar day converts both ways without a time zone.
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let {
                    onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                isOpen = false
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = picker)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeValue(time: ReminderTime, dates: DateFormats, onChange: (ReminderTime) -> Unit, enabled: Boolean) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    ValueButton(dates.time(time), stringResource(R.string.editor_reminder_time), enabled) { isOpen = true }
    if (!isOpen) return

    val picker = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
    TimePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton(onClick = {
                onChange(ReminderTime(picker.hour, picker.minute))
                isOpen = false
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(R.string.editor_reminder_time)) },
    ) {
        TimePicker(state = picker)
    }
}

/** A tappable value at the end of a row, such as a date or a time. */
@Composable
private fun ValueButton(text: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(RecurDimens.radiusChip))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .widthIn(min = RecurDimens.tapMin)
            .padding(horizontal = RecurDimens.space3)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                stateDescription = text
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = RecurType.titleMedium, color = colors.primary)
    }
}

/** Asks before throwing away a draft that has changed. */
@Composable
fun DiscardChangesDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text(stringResource(R.string.editor_discard_title)) },
        text = { Text(stringResource(R.string.editor_discard_message)) },
        confirmButton = {
            TextButton(
                onClick = onDiscard,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.editor_discard_confirm)) }
        },
        dismissButton = { TextButton(onClick = onKeepEditing) { Text(stringResource(R.string.editor_discard_keep)) } },
    )
}
