package com.lorenzozemp.recur.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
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
import com.lorenzozemp.recur.ui.paper.BackdropDefaults
import com.lorenzozemp.recur.ui.paper.BlurBehindWindow
import com.lorenzozemp.recur.ui.paper.EmojiHero
import com.lorenzozemp.recur.ui.paper.GlassButton
import com.lorenzozemp.recur.ui.paper.GroupLabel
import com.lorenzozemp.recur.ui.paper.MenuValue
import com.lorenzozemp.recur.ui.paper.SegmentGroup
import com.lorenzozemp.recur.ui.paper.SegmentPosition
import com.lorenzozemp.recur.ui.paper.SegmentRow
import com.lorenzozemp.recur.ui.paper.ValidationMessage
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import com.lorenzozemp.recur.ui.titleRes
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private val FadeColors = listOf(Color.Transparent, Color.Black)

/** Everything the editor can ask the view model to do. */
class EditorActions(
    val onClose: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onChangeEmoji: () -> Unit,
    val onName: (String) -> Unit,
    val onPrice: (String) -> Unit,
    val onStartDate: (LocalDate) -> Unit,
    /** Null removes the end date. */
    val onEndDate: (LocalDate?) -> Unit,
    val onFrequency: (PaymentFrequency) -> Unit,
    val onReminderTiming: (RenewalReminderTiming) -> Unit,
    val onReminderTime: (ReminderTime) -> Unit,
)

/** The add and edit form. The draft lives in the view model; this only draws it. */
@Composable
fun EditorSheetContent(
    editor: EditorState,
    state: RecurUiState,
    actions: EditorActions,
    modifier: Modifier = Modifier,
    // Off while the emoji picker covers the hero, so nothing animates unseen.
    heroMorphing: Boolean = true,
) {
    val locale = state.environment.locale
    val dates = remember(locale) { DateFormats.forLocale(locale) }
    val draft = editor.draft
    val maxPrice = state.money.maxPrice
    val validation = remember(editor.showErrors, draft, locale, maxPrice) {
        if (editor.showErrors) draft.validation(locale, maxPrice) else null
    }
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
            // Glass tinted with the primary container, like the add button that opened this sheet.
            GlassButton(
                onClick = { focus.clearFocus(); actions.onSave() },
                enabled = !editor.isSaving,
                modifier = Modifier.padding(end = RecurDimens.space4),
                tint = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(stringResource(R.string.action_save))
            }
        }

        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fadingTopEdge(scroll)
                .verticalScroll(scroll)
                // The sheet runs to the bottom edge, so the last row needs room to
                // scroll clear of the gesture bar, or of the keyboard when it is up.
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = RecurDimens.space6)
                .padding(bottom = RecurDimens.space8),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = RecurDimens.space4),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RecurDimens.space3),
            ) {
                // The hero is the way into the emoji picker, so here it keeps moving to look alive.
                EmojiHero(
                    emoji = draft.emoji,
                    description = stringResource(R.string.editor_icon_description, draft.emoji),
                    morphing = heroMorphing,
                    onClick = actions.onChangeEmoji,
                    onClickLabel = stringResource(R.string.editor_change_icon),
                )
            }
            ErrorFor(validation?.emojiError, locale, maxPrice)

            SegmentRow(SegmentPosition.Only) {
                Text(stringResource(R.string.editor_name), style = RecurType.titleMedium)
                DraftTextField(
                    value = draft.name,
                    onValueChange = actions.onName,
                    tidy = { _, typed -> SubscriptionDraft.sanitizeNameInput(typed) },
                    label = stringResource(R.string.editor_name),
                    placeholder = stringResource(R.string.editor_name_placeholder),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.weight(1f),
                )
            }
            ErrorFor(validation?.nameError, locale, maxPrice)

            GroupLabel(stringResource(R.string.editor_billing_details), Modifier.padding(top = RecurDimens.space7))
            SegmentGroup {
                val priceLabel = stringResource(R.string.editor_price, state.money.currency.currencyCode)
                val pricePlaceholder = remember(locale, state.money.currency) { state.money.pricePlaceholder }
                SegmentRow(SegmentPosition.First) {
                    Text(priceLabel, style = RecurType.titleMedium)
                    DraftTextField(
                        value = draft.priceText,
                        onValueChange = actions.onPrice,
                        label = priceLabel,
                        placeholder = pricePlaceholder,
                        tabular = true,
                        tidy = state.money::limitPriceDecimals,
                        // Yen and won ask for a whole-number keypad. Gboard still shows a
                        // decimal key there, which is why tidy refuses it as well.
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (state.money.hasDecimals) KeyboardType.Decimal else KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.weight(1f),
                    )
                }
                SegmentRow(SegmentPosition.Middle) {
                    Text(stringResource(R.string.editor_start_date), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
                    StartDateValue(draft.startDate, dates, actions.onStartDate)
                }
                SegmentRow(SegmentPosition.Middle) {
                    Text(stringResource(R.string.editor_frequency), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
                    MenuValue(
                        label = stringResource(R.string.editor_frequency),
                        selected = draft.frequency,
                        options = PaymentFrequency.entries,
                        titleRes = { it.titleRes },
                        onSelect = actions.onFrequency,
                    )
                }
                SegmentRow(SegmentPosition.Last) {
                    Text(stringResource(R.string.editor_end_date), style = RecurType.titleMedium, modifier = Modifier.weight(1f))
                    EndDateValue(draft.endDate, draft.startDate, state.today, dates, actions.onEndDate)
                }
            }
            ErrorFor(validation?.priceError, locale, maxPrice)
            ErrorFor(validation?.endDateError, locale, maxPrice)

            GroupLabel(stringResource(R.string.editor_reminder), Modifier.padding(top = RecurDimens.space7))
            ReminderGroup(draft, state.preferences.remindersEnabled, dates, actions)

            GroupLabel(stringResource(R.string.editor_next_payment), Modifier.padding(top = RecurDimens.space7))
            SegmentRow(SegmentPosition.Only, leadingIcon = R.drawable.ic_calendar_month) {
                val next = remember(draft.startDate, draft.frequency, state.today, draft.endDate) {
                    BillingSchedule.nextPaymentDate(draft.startDate, draft.frequency, state.today, draft.endDate)
                }
                val isFinal = remember(next, draft.startDate, draft.frequency, draft.endDate) {
                    next != null && draft.endDate != null &&
                        next == BillingSchedule.finalPaymentDate(draft.startDate, draft.frequency, draft.endDate)
                }
                Text(
                    when {
                        next == null -> stringResource(R.string.editor_no_payments_left)
                        isFinal -> stringResource(R.string.editor_final_payment_sentence, dates.full(next))
                        else -> stringResource(R.string.editor_next_payment_sentence, dates.full(next))
                    },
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

/**
 * Fades the form out under the title row once it has been scrolled, so rows
 * slide away softly instead of being cut off in a hard line.
 */
private fun Modifier.fadingTopEdge(scroll: ScrollState) = this
    // Drawn to its own layer so the fade erases the form, not the sheet behind it.
    .graphicsLayer {
        compositingStrategy = if (scroll.value > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithCache {
        val maxHeight = 24.dp.toPx()
        val fadeBrush = Brush.verticalGradient(FadeColors, startY = 0f, endY = maxHeight)
        val rectSize = Size(size.width, maxHeight)
        onDrawWithContent {
            drawContent()
            // Grows with the first few pixels of scrolling, so nothing fades while the form is at rest.
            val scrollValue = scroll.value
            if (scrollValue > 0 && maxHeight > 0f) {
                val fraction = (scrollValue.toFloat() / maxHeight).coerceAtMost(1f)
                scale(scaleX = 1f, scaleY = fraction, pivot = Offset.Zero) {
                    drawRect(brush = fadeBrush, size = rectSize, blendMode = BlendMode.DstIn)
                }
            }
        }
    }

@Composable
private fun ErrorFor(error: SubscriptionDraftError?, locale: Locale, maxPrice: Double) {
    if (error == null) return
    val text = when (error) {
        SubscriptionDraftError.NameRequired -> stringResource(R.string.error_name_required)
        SubscriptionDraftError.NameTooLong -> pluralStringResource(
            R.plurals.error_name_too_long,
            SubscriptionDraft.MAX_NAME_LENGTH,
            SubscriptionDraft.MAX_NAME_LENGTH,
        )
        SubscriptionDraftError.InvalidPrice -> stringResource(R.string.error_invalid_price)
        // The limit depends on the currency, and is written the way the region groups its digits.
        SubscriptionDraftError.PriceOutOfRange -> {
            val formattedMax = remember(locale, maxPrice) {
                NumberFormat.getIntegerInstance(locale).format(maxPrice)
            }
            stringResource(R.string.error_price_out_of_range, formattedMax)
        }
        SubscriptionDraftError.InvalidEmoji -> stringResource(R.string.error_invalid_emoji)
        SubscriptionDraftError.EndBeforeStart -> stringResource(R.string.error_end_before_start)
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

private class EchoSync(var seen: String, val sent: ArrayDeque<String> = ArrayDeque())

/**
 * A right-aligned text field inside a row.
 *
 * It keeps its own text and cursor so fast typing is never lost, and applies
 * [tidy] to what is typed (collapsing a pasted line break, trimming to the
 * length limit) before showing it.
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
    /** Gets the text before and after an edit and returns what to show; returning the before text refuses the edit. */
    tidy: (previous: String, typed: String) -> String = { _, typed -> typed },
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // Typed text reaches the draft and comes back a frame later. Until then
    // `value` is behind the field, and copying it in would undo the newest
    // keystrokes. So the field only takes `value` when it has changed to
    // something the field didn't send itself, such as a different draft.
    val sync = remember { EchoSync(value) }
    LaunchedEffect(value) {
        if (value != sync.seen) {
            sync.seen = value
            val echo = sync.sent.lastIndexOf(value)
            if (echo >= 0) {
                repeat(echo + 1) { sync.sent.removeFirst() }
            } else if (field.text != value) {
                sync.sent.clear()
                field = TextFieldValue(value, TextRange(value.length))
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val style = (if (tabular) RecurType.bodyLargeTabular else RecurType.bodyLarge)
        .copy(color = colors.onSurface, textAlign = TextAlign.End)

    BasicTextField(
        value = field,
        onValueChange = {
            // Tidy here, before the text is shown, so the draft never has to correct the field.
            val tidied = tidy(field.text, it.text)
            val next = when (tidied) {
                it.text -> it
                // Refused, so the field stays exactly as it was, cursor included.
                field.text -> field
                else -> TextFieldValue(tidied, TextRange(tidied.length))
            }
            val changed = next.text != field.text
            field = next
            if (changed) {
                sync.sent.addLast(next.text)
                onValueChange(next.text)
            }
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
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    isOpen = false
                },
                enabled = picker.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
        DatePicker(state = picker)
    }
}

/**
 * The optional end date: "None" until one is picked. Days before the start
 * date can't be chosen, and Remove goes back to a payment with no end.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndDateValue(
    date: LocalDate?,
    startDate: LocalDate,
    today: LocalDate,
    dates: DateFormats,
    onChange: (LocalDate?) -> Unit,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.editor_end_date)
    ValueButton(date?.let(dates::full) ?: stringResource(R.string.editor_end_date_none), label) { isOpen = true }
    if (!isOpen) return

    fun LocalDate.toMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val earliest = startDate.toMillis()
    // An end date left behind by a later start date can't be picked any more, so it isn't shown as chosen.
    val current = date?.takeIf { it >= startDate }
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = current?.toMillis(),
        // With nothing to show, open on the month an end date is most likely to be near.
        initialDisplayedMonthMillis = (current ?: maxOf(startDate, today)).toMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= earliest
            override fun isSelectableYear(year: Int) = year >= startDate.year
        },
    )
    DatePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    isOpen = false
                },
                enabled = picker.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            // The dialog gives this slot room for one button, so the two share a row.
            Row {
                if (date != null) {
                    TextButton(onClick = { onChange(null); isOpen = false }) {
                        Text(stringResource(R.string.editor_end_date_remove))
                    }
                }
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    ) {
        BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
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
        BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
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
        title = {
            BlurBehindWindow(windowDim = BackdropDefaults.windowDimAmount())
            Text(stringResource(R.string.editor_discard_title))
        },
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
