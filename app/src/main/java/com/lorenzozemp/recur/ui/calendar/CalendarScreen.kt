package com.lorenzozemp.recur.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.CalendarPayment
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.paper.GlassDefaults
import com.lorenzozemp.recur.ui.paper.RowEmoji
import com.lorenzozemp.recur.ui.paper.ScreenTitle
import com.lorenzozemp.recur.ui.paper.SectionHeader
import com.lorenzozemp.recur.ui.paper.glass
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/** Everything the calendar can ask the view model to do. */
class CalendarActions(
    val onMoveMonth: (Int) -> Unit,
    val onSelectDate: (LocalDate) -> Unit,
    val onMinimizedChange: (Boolean) -> Unit,
    val onToday: () -> Unit,
    val onOpen: (UUID) -> Unit,
)

/**
 * The month card, then payments: every payment in the month while the card
 * is minimised, or just the selected day's while it shows the full grid.
 */
@Composable
fun CalendarScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    actions: CalendarActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val calendar = state.calendar
    val snapshot = calendar.snapshot
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    val paymentDays = snapshot.paymentDays

    // Counts taps on Today. Scrolling from an effect, rather than from the tap,
    // means it runs against this month's list even when Today was pressed
    // while browsing another month.
    var todayRequests by remember { mutableIntStateOf(0) }
    LaunchedEffect(todayRequests, snapshot.month) {
        if (todayRequests == 0 || snapshot.month != YearMonth.from(state.today)) return@LaunchedEffect
        val index = paymentDays.indexOfFirst { it.date == snapshot.nextPaymentDay?.date }
        listState.animateScrollToItem(if (index >= 0) HEADER_ITEMS + index else 0)
        todayRequests = 0
    }

    LazyColumn(modifier = modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        item(key = "title") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = RecurDimens.space6),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ScreenTitle(stringResource(R.string.calendar_title))
                FilledTonalButton(
                    onClick = {
                        actions.onToday()
                        // The minimised card has no selected day to show, so Today
                        // brings the next payment into view instead. The scroll waits
                        // for the month to change first (see the effect below).
                        if (calendar.isMinimized) todayRequests++
                    },
                    // Glass, like the toolbar. It scrolls with the list, inside the paper the
                    // glass blurs, so its tint is solid, with the lit hairline and soft shadow.
                    modifier = Modifier
                        .padding(top = RecurDimens.space5)
                        .glass(null, GlassDefaults.style(), CircleShape),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Text(stringResource(R.string.calendar_today))
                }
            }
        }
        item(key = "card") {
            CalendarCard(
                calendar = calendar,
                monthTotal = state.money.format(snapshot.total),
                dates = dates,
                onPreviousMonth = { actions.onMoveMonth(-1) },
                onNextMonth = { actions.onMoveMonth(1) },
                onSelectDate = actions.onSelectDate,
                onMinimizedChange = actions.onMinimizedChange,
                modifier = Modifier.padding(horizontal = RecurDimens.space6).padding(top = RecurDimens.space3),
            )
        }

        if (calendar.isMinimized) {
            if (paymentDays.isEmpty()) {
                item(key = "empty month") { Note(stringResource(R.string.calendar_no_payments_month)) }
            }
            // One list item per day keeps "scroll to the next payment" a simple index.
            items(paymentDays.size, key = { paymentDays[it].date.toEpochDay() }) { index ->
                val day = paymentDays[index]
                // No fade out: changing month swaps every row, and a fade still running when
                // Today scrolls the list leaves the old month's rows stuck half-drawn.
                Column(Modifier.animateItem(fadeOutSpec = null)) {
                    Text(
                        dates.weekdayDayMonth(day.date),
                        style = RecurType.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = RecurDimens.space6)
                            .padding(top = RecurDimens.space5)
                            .semantics { heading() },
                    )
                    for (payment in day.payments) PaymentRow(payment, state, actions.onOpen)
                }
            }
        } else {
            val selected = calendar.selectedDay
            item(key = "selected day") {
                Column(Modifier.padding(top = RecurDimens.space7)) {
                    if (selected == null) {
                        SectionHeader(stringResource(R.string.calendar_select_day_title), Modifier.gutter())
                        Note(stringResource(R.string.calendar_select_day_body), topPadding = false)
                    } else {
                        SectionHeader(dates.weekdayFull(selected.date), Modifier.gutter())
                        if (selected.payments.isEmpty()) {
                            Note(stringResource(R.string.calendar_no_payments_day), topPadding = false)
                        }
                        for (payment in selected.payments) PaymentRow(payment, state, actions.onOpen)
                    }
                }
            }
        }
    }
}

/** The title row and the card come before the payment days in the list. */
private const val HEADER_ITEMS = 2

private fun Modifier.gutter() = padding(horizontal = RecurDimens.space6)

@Composable
private fun Note(text: String, topPadding: Boolean = true) {
    Text(
        text,
        style = RecurType.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.gutter().padding(top = if (topPadding) RecurDimens.space7 else RecurDimens.space2),
    )
}

/** One payment: emoji, name, "Payment 12 · Upcoming", and the amount. */
@Composable
private fun PaymentRow(payment: CalendarPayment, state: RecurUiState, onOpen: (UUID) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val amount = state.money.format(payment.amount)
    val status = stringResource(if (payment.isPaid) R.string.calendar_paid else R.string.calendar_upcoming)
    val spoken = stringResource(R.string.calendar_payment_spoken, payment.paymentNumber, amount, status)
    val stackAmount = LocalDensity.current.fontScale >= 1.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RecurDimens.space3)
            .clip(RoundedCornerShape(RecurDimens.radiusCell))
            .clickable { onOpen(payment.subscriptionId) }
            .heightIn(min = RecurDimens.rowSubscription)
            .padding(horizontal = RecurDimens.space4, vertical = RecurDimens.space3)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = payment.name
                stateDescription = spoken
                onClick { onOpen(payment.subscriptionId); true }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        RowEmoji(payment.emoji)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RecurDimens.space2)) {
            Text(payment.name, style = RecurType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.calendar_payment_status, payment.paymentNumber, status),
                style = RecurType.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (stackAmount) Text(amount, style = RecurType.bodyLargeTabular, color = colors.onSurfaceVariant)
        }
        if (!stackAmount) Text(amount, style = RecurType.bodyLargeTabular, color = colors.onSurfaceVariant, maxLines = 1)
    }
}
