package com.lorenzozemp.recur.ui.calendar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenzozemp.recur.R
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

private val SelectedDayShape = RoundedCornerShape(RecurDimens.radiusCell)
private val YearHeaderStyle = RecurType.titleLargeEmphasized.copy(fontWeight = FontWeight.Normal)
private val DayNumberStyle = RecurType.bodyLargeTabular.copy(fontWeight = FontWeight.Normal, lineHeight = 20.sp)
private val DayNumberSelectedStyle = RecurType.bodyLargeTabular.copy(fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
private val DayBadgeStyle = RecurType.labelMediumEmphasized.copy(fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold)
private val AmountAutoSize = TextAutoSize.StepBased(
    minFontSize = 12.sp,
    maxFontSize = RecurType.headlineSmallEmphasized.fontSize,
    stepSize = 1.sp,
)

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
    val travel = remember { FloatArray(1) { 1f } }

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
        val flick = -velocityPxPerSecond / travel[0]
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
            onTravelMeasured = { travel[0] = it.coerceAtLeast(1f) },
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
                        scope.launch { progress.snapTo((progress.value - delta / travel[0]).coerceIn(-0.04f, 1.04f)) }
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
                style = YearHeaderStyle,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedBody(
    snapshot: CalendarMonthSnapshot,
    selectedDate: LocalDate?,
    monthTotal: String,
    dates: DateFormats,
    isActive: Boolean,
    onSelectDate: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val faintTextColor = LocalRecurExtraColors.current.textFaint
    val fastSpatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val currentIsActive by rememberUpdatedState(isActive)
    val currentOnSelectDate by rememberUpdatedState(onSelectDate)
    val currentSelectedDate by rememberUpdatedState(selectedDate)
    val handleSelectDate = remember(haptics) {
        { date: LocalDate ->
            if (currentIsActive) {
                if (date != currentSelectedDate) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
                currentOnSelectDate(date)
            }
        }
    }

    Column(modifier = if (isActive) Modifier else Modifier.clearAndSetSemantics { }) {
        WeekdayHeader(snapshot.weekdaySymbols)
        val days = snapshot.days
        for (weekStart in days.indices step 7) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                val weekEnd = minOf(weekStart + 7, days.size)
                for (i in weekStart until weekEnd) {
                    val day = days[i]
                    DayCell(
                        date = day.date,
                        dayNumber = day.dayNumber,
                        isInMonth = day.isInDisplayedMonth,
                        isToday = day.isToday,
                        paymentCount = day.paymentCount,
                        isSelected = day.isInDisplayedMonth && day.date == selectedDate,
                        dates = dates,
                        primaryColor = colors.primary,
                        onPrimaryColor = colors.onPrimary,
                        onSurfaceColor = colors.onSurface,
                        faintTextColor = faintTextColor,
                        fastSpatialSpec = fastSpatialSpec,
                        onSelectDate = handleSelectDate,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        HorizontalDivider(
            color = colors.outlineVariant,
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
@Composable
private fun DayCell(
    date: LocalDate,
    dayNumber: Int,
    isInMonth: Boolean,
    isToday: Boolean,
    paymentCount: Int,
    isSelected: Boolean,
    dates: DateFormats,
    primaryColor: Color,
    onPrimaryColor: Color,
    onSurfaceColor: Color,
    faintTextColor: Color,
    fastSpatialSpec: FiniteAnimationSpec<Dp>,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Selecting morphs the shape from a circle to a rounded square.
    val cornerState = if (isInMonth) {
        animateDpAsState(
            targetValue = if (isSelected) RecurDimens.radiusCell else 24.dp,
            animationSpec = fastSpatialSpec,
            label = "day corner",
        )
    } else {
        null
    }
    val contentColor = when {
        !isInMonth -> faintTextColor
        isSelected -> onPrimaryColor
        else -> onSurfaceColor
    }
    val markColor = if (isSelected) onPrimaryColor else primaryColor

    val interactionAndSemantics = if (isInMonth) {
        val weekdayFull = remember(date, dates) { dates.weekdayFull(date) }
        val label = if (isToday) stringResource(R.string.calendar_today_label, weekdayFull) else weekdayFull
        val payments = if (paymentCount > 0) {
            pluralStringResource(R.plurals.payment_count, paymentCount, paymentCount)
        } else {
            stringResource(R.string.calendar_no_scheduled_payments)
        }
        Modifier
            .clip(if (isSelected) SelectedDayShape else CircleShape)
            .selectable(selected = isSelected, role = Role.Button) { onSelectDate(date) }
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = payments
                // Announced as "selected", so the choice isn't shown by colour alone.
                selected = isSelected
                role = Role.Button
                onClick { onSelectDate(date); true }
            }
    } else {
        // Days from neighbouring months are shown for context only.
        Modifier.clearAndSetSemantics { }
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
                .then(
                    if (cornerState != null) {
                        Modifier.drawBehind {
                            val r = cornerState.value.toPx()
                            if (isSelected) {
                                drawRoundRect(
                                    color = primaryColor,
                                    cornerRadius = CornerRadius(r, r),
                                )
                            } else if (isToday) {
                                // Today is marked by a ring as well as by the selection, never by colour alone.
                                val stroke = 2.dp.toPx()
                                val half = stroke / 2f
                                val innerRadius = (r - half).coerceAtLeast(0f)
                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(half, half),
                                    size = Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = CornerRadius(innerRadius, innerRadius),
                                    style = Stroke(width = stroke),
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .then(interactionAndSemantics),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                dayNumber.toString(),
                style = if (isSelected) DayNumberSelectedStyle else DayNumberStyle,
                color = contentColor,
            )
            Box(Modifier.height(8.dp), contentAlignment = Alignment.Center) {
                when {
                    paymentCount in 1..3 -> Row(horizontalArrangement = Arrangement.spacedBy(RecurDimens.space1)) {
                        repeat(paymentCount) {
                            Box(Modifier.size(RecurDimens.paymentDot).background(markColor, CircleShape))
                        }
                    }
                    paymentCount > 3 -> Text(
                        paymentCount.toString(),
                        style = DayBadgeStyle,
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
    val overview = stringResource(R.string.calendar_overview)
    val expandLabel = stringResource(R.string.calendar_expand)
    val noPaymentsText = stringResource(R.string.calendar_no_payments_month)
    val paymentDatesText = remember(snapshot, dates) {
        val paymentDays = snapshot.paymentDays
        if (paymentDays.isEmpty()) null
        else paymentDays.joinToString(", ") { dates.dayMonthWide(it.date) }
    }
    val spokenDays = if (paymentDatesText == null) {
        noPaymentsText
    } else {
        stringResource(R.string.calendar_payments_on, paymentDatesText)
    }
    val days = snapshot.days
    val weekCount = (days.size + 6) / 7
    val primaryColor = colors.primary
    val outlineVariantColor = colors.outlineVariant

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
                .clip(SelectedDayShape)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp * weekCount)
                    .drawWithCache {
                        val cellHeight = 22.dp.toPx()
                        val ringStrokeWidth = 1.5.dp.toPx()
                        val todayRingStroke = Stroke(width = ringStrokeWidth)
                        val todayRingRadius = (16.dp.toPx() - ringStrokeWidth) / 2f
                        val paymentDotRadius = 4.dp.toPx()
                        val plainDotRadius = 2.5.dp.toPx()
                        onDrawBehind {
                            val cellWidth = size.width / 7f
                            for (index in days.indices) {
                                val day = days[index]
                                if (!day.isInDisplayedMonth) continue
                                val row = index / 7
                                val col = index % 7
                                val center = Offset((col + 0.5f) * cellWidth, (row + 0.5f) * cellHeight)
                                if (day.isToday) {
                                    drawCircle(
                                        color = primaryColor,
                                        radius = todayRingRadius,
                                        center = center,
                                        style = todayRingStroke,
                                    )
                                }
                                val hasPayments = day.paymentCount > 0
                                drawCircle(
                                    color = if (hasPayments) primaryColor else outlineVariantColor,
                                    radius = if (hasPayments) paymentDotRadius else plainDotRadius,
                                    center = center,
                                )
                            }
                        }
                    },
            )
        }
        VerticalDivider(color = outlineVariantColor, modifier = Modifier.fillMaxHeight().padding(vertical = RecurDimens.space3))
        MonthTotals(snapshot, monthTotal, sideBySide = false, modifier = Modifier.weight(1f))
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
            Text(
                value,
                style = RecurType.headlineSmallEmphasized,
                maxLines = 1,
                softWrap = false,
                autoSize = AmountAutoSize,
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
