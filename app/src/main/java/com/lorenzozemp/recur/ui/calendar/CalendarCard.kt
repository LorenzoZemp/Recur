package com.lorenzozemp.recur.ui.calendar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.CalendarDay
import com.lorenzozemp.recur.domain.CalendarMonthSnapshot
import com.lorenzozemp.recur.ui.CalendarUiState
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.paper.animationsEnabled
import com.lorenzozemp.recur.ui.theme.LocalRecurExtraColors
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The month card. It has two states and can rest anywhere between them while
 * its handle is dragged:
 *
 * - expanded: the full grid of days, with the month's totals underneath
 * - minimised: a dot for each day beside the totals
 *
 * Both layouts are always measured, and a single progress value (0 = expanded,
 * 1 = minimised) decides the card's height and which one is visible. A drag
 * and an animated tap move that same value, so they look identical.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CalendarCard(
    calendar: CalendarUiState,
    monthTotal: String,
    dates: DateFormats,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onMinimizedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = calendar.snapshot
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val animate = animationsEnabled()
    val settleSpring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()

    val progress = remember { Animatable(if (calendar.isMinimized) 1f else 0f) }
    // How far the card's bottom edge travels between the two states, in pixels.
    var travel by remember { mutableFloatStateOf(1f) }

    // Follow the saved state when it changes from outside a drag: the handle
    // being tapped, a TalkBack action, or the state being restored.
    LaunchedEffect(calendar.isMinimized) {
        val target = if (calendar.isMinimized) 1f else 0f
        if (progress.targetValue != target) {
            if (animate) progress.animateTo(target, settleSpring) else progress.snapTo(target)
        }
    }

    fun settle(velocityPxPerSecond: Float) {
        // Dragging up (negative velocity) heads toward minimised.
        val flick = -velocityPxPerSecond / travel
        val target = when {
            abs(velocityPxPerSecond) > 600f -> if (flick > 0) 1f else 0f
            else -> if (progress.value >= 0.5f) 1f else 0f
        }
        scope.launch {
            // Starting the spring at the finger's speed makes a flick carry through.
            if (animate) progress.animateTo(target, settleSpring, initialVelocity = flick) else progress.snapTo(target)
        }
        onMinimizedChange(target == 1f)
    }

    // The half-way point decides which state takes taps and is read by TalkBack.
    // Through derivedStateOf, so dragging only recomposes when crossing 0.5 rather than every frame.
    val showsMinimized by remember { derivedStateOf { progress.value >= 0.5f } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RecurDimens.radiusCard))
            .background(colors.surfaceContainerLow)
            .padding(top = RecurDimens.space5, start = RecurDimens.space3, end = RecurDimens.space3),
    ) {
        MonthHeader(snapshot, dates, onPreviousMonth, onNextMonth)

        BlendedBody(
            progress = { progress.value },
            onTravelMeasured = { travel = it.coerceAtLeast(1f) },
            expanded = {
                ExpandedBody(
                    snapshot = snapshot,
                    selectedDate = calendar.selectedDate,
                    monthTotal = monthTotal,
                    dates = dates,
                    isActive = !showsMinimized,
                    onSelectDate = onSelectDate,
                )
            },
            minimized = {
                MinimizedBody(
                    snapshot = snapshot,
                    monthTotal = monthTotal,
                    dates = dates,
                    isActive = showsMinimized,
                    onExpand = { onMinimizedChange(false) },
                )
            },
        )

        CardHandle(
            isMinimized = showsMinimized,
            onToggle = { onMinimizedChange(!calendar.isMinimized) },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        // No animation here: the card sits exactly under the finger.
                        scope.launch { progress.snapTo((progress.value - delta / travel).coerceIn(-0.04f, 1.04f)) }
                    },
                    onDragStopped = { velocity -> settle(velocity) },
                ),
        )
    }
}

/**
 * Lays both states out on top of each other and gives the card a height
 * between theirs. The outgoing state fades early and the incoming one late,
 * so the two are never both readable at once.
 */
@Composable
private fun BlendedBody(
    progress: () -> Float,
    onTravelMeasured: (Float) -> Unit,
    expanded: @Composable () -> Unit,
    minimized: @Composable () -> Unit,
) {
    Layout(
        modifier = Modifier.clipToBounds(),
        content = {
            Box(Modifier.graphicsLayer { alpha = (1f - progress() / 0.4f).coerceIn(0f, 1f) }) { expanded() }
            Box(Modifier.graphicsLayer { alpha = ((progress() - 0.35f) / 0.65f).coerceIn(0f, 1f) }) { minimized() }
        },
    ) { measurables, constraints ->
        val natural = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        val expandedPlaceable = measurables[0].measure(natural)
        val minimizedPlaceable = measurables[1].measure(natural)
        onTravelMeasured((expandedPlaceable.height - minimizedPlaceable.height).toFloat())

        val fraction = progress()
        val height = expandedPlaceable.height + (minimizedPlaceable.height - expandedPlaceable.height) * fraction
        layout(constraints.maxWidth, height.roundToInt().coerceAtLeast(0)) {
            expandedPlaceable.place(0, 0)
            minimizedPlaceable.place(0, 0)
        }
    }
}

@Composable
private fun MonthHeader(
    snapshot: CalendarMonthSnapshot,
    dates: DateFormats,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = RecurDimens.space4, end = RecurDimens.space2, bottom = RecurDimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space2),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {
                    contentDescription = dates.monthYear(snapshot.month)
                    heading()
                },
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
        ) {
            Text(dates.monthName(snapshot.month), style = RecurType.titleLargeEmphasized, modifier = Modifier.alignByBaseline())
            Text(
                snapshot.month.year.toString(),
                style = RecurType.titleLargeEmphasized.copy(fontWeight = FontWeight.Normal),
                color = colors.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        FilledTonalIconButton(onClick = onPreviousMonth) {
            Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.calendar_previous_month))
        }
        FilledTonalIconButton(onClick = onNextMonth) {
            Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.calendar_next_month))
        }
    }
}

@Composable
private fun ExpandedBody(
    snapshot: CalendarMonthSnapshot,
    selectedDate: LocalDate?,
    monthTotal: String,
    dates: DateFormats,
    isActive: Boolean,
    onSelectDate: (LocalDate) -> Unit,
) {
    Column(modifier = if (isActive) Modifier else Modifier.clearAndSetSemantics { }) {
        WeekdayHeader(snapshot.weekdaySymbols)
        for (week in snapshot.days.chunked(7)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                for (day in week) {
                    DayCell(
                        day = day,
                        isSelected = day.isInDisplayedMonth && day.date == selectedDate,
                        dates = dates,
                        enabled = isActive,
                        onSelect = { onSelectDate(day.date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = RecurDimens.space4).padding(top = RecurDimens.space3),
        )
        MonthTotals(
            snapshot = snapshot,
            monthTotal = monthTotal,
            sideBySide = true,
            modifier = Modifier.padding(horizontal = RecurDimens.space4, vertical = RecurDimens.space4),
        )
    }
}

@Composable
private fun WeekdayHeader(symbols: List<String>, modifier: Modifier = Modifier) {
    // Decorative: every day cell already announces its full date.
    Row(modifier.fillMaxWidth().clearAndSetSemantics { }) {
        for (symbol in symbols) {
            Text(
                symbol,
                style = RecurType.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(vertical = RecurDimens.space2),
            )
        }
    }
}

/** One day: its number, and up to three dots for its payments (a count beyond that). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DayCell(
    day: CalendarDay,
    isSelected: Boolean,
    dates: DateFormats,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    // Selecting morphs the shape from a circle to a rounded square.
    val corner by animateDpAsState(
        targetValue = if (isSelected) RecurDimens.radiusCell else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "day corner",
    )
    val shape = RoundedCornerShape(corner)
    val contentColor = when {
        !day.isInDisplayedMonth -> LocalRecurExtraColors.current.textFaint
        isSelected -> colors.onPrimary
        else -> colors.onSurface
    }
    val markColor = if (isSelected) colors.onPrimary else colors.primary

    val date = dates.weekdayFull(day.date)
    val label = if (day.isToday) stringResource(R.string.calendar_today_label, date) else date
    val payments = if (day.paymentCount > 0) {
        pluralStringResource(R.plurals.payment_count, day.paymentCount, day.paymentCount)
    } else {
        stringResource(R.string.calendar_no_scheduled_payments)
    }

    Box(
        modifier = modifier.height(RecurDimens.calendarCell),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                // As wide as the column allows, up to a full 48dp square target.
                .fillMaxWidth()
                .widthIn(max = RecurDimens.calendarCell)
                .height(RecurDimens.calendarCell)
                .clip(shape)
                .background(if (isSelected) colors.primary else Color.Transparent)
                // Today is marked by a ring as well as by the selection, never by colour alone.
                .then(if (day.isToday && !isSelected) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                .then(
                    // Days from neighbouring months are shown for context only.
                    if (day.isInDisplayedMonth) {
                        Modifier
                            .selectable(selected = isSelected, enabled = enabled, role = Role.Button) {
                                if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect()
                            }
                            .clearAndSetSemantics {
                                contentDescription = label
                                stateDescription = payments
                                // Announced as "selected", so the choice isn't shown by colour alone.
                                selected = isSelected
                                role = Role.Button
                                onClick { onSelect(); true }
                            }
                    } else {
                        Modifier.clearAndSetSemantics { }
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                day.dayNumber.toString(),
                style = RecurType.bodyLargeTabular.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    lineHeight = 20.sp,
                ),
                color = contentColor,
            )
            Box(Modifier.height(8.dp), contentAlignment = Alignment.Center) {
                when {
                    day.paymentCount in 1..3 -> Row(horizontalArrangement = Arrangement.spacedBy(RecurDimens.space1)) {
                        repeat(day.paymentCount) {
                            Box(Modifier.size(RecurDimens.paymentDot).background(markColor, CircleShape))
                        }
                    }
                    day.paymentCount > 3 -> Text(
                        day.paymentCount.toString(),
                        style = RecurType.labelMediumEmphasized.copy(fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold),
                        color = markColor,
                    )
                }
            }
        }
    }
}

/** The compact state: a dot per day on the left, the month's totals on the right. */
@Composable
private fun MinimizedBody(
    snapshot: CalendarMonthSnapshot,
    monthTotal: String,
    dates: DateFormats,
    isActive: Boolean,
    onExpand: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val paymentDays = snapshot.paymentDays
    val overview = stringResource(R.string.calendar_overview)
    val expandLabel = stringResource(R.string.calendar_expand)
    val spokenDays = if (paymentDays.isEmpty()) {
        stringResource(R.string.calendar_no_payments_month)
    } else {
        stringResource(R.string.calendar_payments_on, paymentDays.joinToString(", ") { dates.dayMonthWide(it.date) })
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = RecurDimens.space4)
            .padding(bottom = RecurDimens.space3)
            .then(if (isActive) Modifier else Modifier.clearAndSetSemantics { }),
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(RecurDimens.radiusCell))
                .clickable(
                    enabled = isActive,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpand,
                )
                // One item for TalkBack: thirty separate dots would be noise.
                .clearAndSetSemantics {
                    contentDescription = overview
                    stateDescription = spokenDays
                    role = Role.Button
                    onClick(label = expandLabel) { onExpand(); true }
                },
        ) {
            WeekdayHeader(snapshot.weekdaySymbols)
            for (week in snapshot.days.chunked(7)) {
                Row(Modifier.fillMaxWidth()) {
                    for (day in week) MiniDay(day, Modifier.weight(1f))
                }
            }
        }
        VerticalDivider(color = colors.outlineVariant, modifier = Modifier.fillMaxHeight().padding(vertical = RecurDimens.space3))
        MonthTotals(snapshot, monthTotal, sideBySide = false, modifier = Modifier.weight(1f))
    }
}

/** A dot standing in for a day. Payment days are larger and olive; today gets a ring. */
@Composable
private fun MiniDay(day: CalendarDay, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.height(22.dp), contentAlignment = Alignment.Center) {
        if (!day.isInDisplayedMonth) return@Box
        val hasPayments = day.paymentCount > 0
        if (day.isToday) Box(Modifier.size(16.dp).border(1.5.dp, colors.primary, CircleShape))
        Box(
            Modifier
                .size(if (hasPayments) 8.dp else 5.dp)
                .background(if (hasPayments) colors.primary else colors.outlineVariant, CircleShape)
        )
    }
}

/** "This month, 8 payments" and "Scheduled, $122.91", read by TalkBack as one summary. */
@Composable
private fun MonthTotals(
    snapshot: CalendarMonthSnapshot,
    monthTotal: String,
    sideBySide: Boolean,
    modifier: Modifier = Modifier,
) {
    val count = pluralStringResource(R.plurals.payment_count, snapshot.paymentCount, snapshot.paymentCount)
    val summaryLabel = stringResource(R.string.calendar_month_summary)
    val semantics = Modifier.clearAndSetSemantics {
        contentDescription = summaryLabel
        stateDescription = "$count, $monthTotal"
    }
    if (sideBySide) {
        Row(modifier.fillMaxWidth().then(semantics), horizontalArrangement = Arrangement.SpaceBetween) {
            Total(stringResource(R.string.calendar_this_month), count, Alignment.Start)
            Total(stringResource(R.string.calendar_scheduled), monthTotal, Alignment.End, isAmount = true)
        }
    } else {
        Column(modifier.then(semantics), verticalArrangement = Arrangement.spacedBy(RecurDimens.space4)) {
            Total(stringResource(R.string.calendar_this_month), count, Alignment.Start)
            Total(stringResource(R.string.calendar_scheduled), monthTotal, Alignment.Start, isAmount = true)
        }
    }
}

@Composable
private fun Total(label: String, value: String, alignment: Alignment.Horizontal, isAmount: Boolean = false) {
    Column(horizontalAlignment = alignment) {
        Text(label, style = RecurType.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isAmount) {
            // An amount must never break in the middle of its digits. A long one,
            // such as a month of rupiah, gets smaller until it fits on one line.
            val style = RecurType.headlineSmallEmphasized
            Text(
                value,
                style = style,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
            )
        } else {
            // Two lines allowed: at large text sizes "9 payments" wraps rather than losing its noun.
            Text(value, style = RecurType.headlineSmallEmphasized, maxLines = 2)
        }
    }
}

/** The grab bar at the bottom of the card. Drag it, or tap it to switch states. */
@Composable
private fun CardHandle(isMinimized: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(if (isMinimized) R.string.calendar_expand else R.string.calendar_minimize)
    Box(
        modifier = modifier
            .width(96.dp)
            // A full 48dp target, even though the bar itself is only 4dp tall.
            .height(RecurDimens.tapMin)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onToggle,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 32.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.outline, CircleShape)
        )
    }
}
