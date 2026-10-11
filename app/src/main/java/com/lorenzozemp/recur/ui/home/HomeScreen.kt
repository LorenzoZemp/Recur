package com.lorenzozemp.recur.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.finalPaymentDate
import com.lorenzozemp.recur.domain.nextPaymentDate
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.paper.HeroAmount
import com.lorenzozemp.recur.ui.paper.RowEmoji
import com.lorenzozemp.recur.ui.paper.ScreenTitle
import com.lorenzozemp.recur.ui.paper.SectionHeader
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import com.lorenzozemp.recur.ui.titleRes
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * What is still due this month, then every payment in the chosen order.
 * Payments whose end date has passed wait in a section that opens on a tap.
 */
@Composable
fun HomeScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    onOpen: (UUID) -> Unit,
    onEdit: (UUID) -> Unit,
    onDelete: (UUID) -> Unit,
    /** Whether the ended payments are open. Kept by the caller so it survives a visit to another tab. */
    showEnded: Boolean,
    onShowEndedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isEmpty) {
        EmptyHome(contentPadding, modifier)
        return
    }
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "title") { ScreenTitle(stringResource(R.string.home_title), Modifier.gutter()) }
        item(key = "hero") { RemainingMonthHero(state, dates, Modifier.gutter()) }
        item(key = "header") { SectionHeader(stringResource(R.string.home_all_subscriptions), Modifier.gutter()) }
        val row: @Composable LazyItemScope.(Subscription) -> Unit = { subscription ->
            SwipeableSubscriptionRow(
                subscription = subscription,
                state = state,
                dates = dates,
                onOpen = { onOpen(subscription.id) },
                onEdit = { onEdit(subscription.id) },
                onDelete = { onDelete(subscription.id) },
                // Rows glide to their new place when the list is re-sorted or one is removed.
                modifier = Modifier.animateItem(),
            )
        }
        items(state.activeSubscriptions, key = { it.id }) { row(it) }

        // The section only exists while something has ended.
        val ended = state.endedSubscriptions
        if (ended.isNotEmpty()) {
            item(key = "ended header") {
                EndedHeader(ended.size, showEnded, onToggle = { onShowEndedChange(!showEnded) }, Modifier.animateItem())
            }
            if (showEnded) items(ended, key = { it.id }) { row(it) }
        }
    }
}

/** The heading that opens and closes the ended payments. It starts closed, so finished things stay out of the way. */
@Composable
private fun EndedHeader(count: Int, isOpen: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, label = "ended chevron")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = RecurDimens.space5)
            .padding(horizontal = RecurDimens.space3)
            .clip(RoundedCornerShape(RecurDimens.radiusCell))
            .clickable(
                onClickLabel = stringResource(if (isOpen) R.string.home_ended_hide else R.string.home_ended_show),
                role = Role.Button,
                onClick = onToggle,
            )
            .heightIn(min = RecurDimens.tapMin)
            .padding(horizontal = RecurDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
    ) {
        Text(
            stringResource(R.string.home_ended),
            style = RecurType.titleLargeEmphasized,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            count.toString(),
            style = RecurType.bodyLargeTabular,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(R.drawable.ic_arrow_drop_down),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.rotate(turn),
        )
    }
}

private fun Modifier.gutter() = padding(horizontal = RecurDimens.space6)

@Composable
private fun RemainingMonthHero(state: RecurUiState, dates: DateFormats, modifier: Modifier = Modifier) {
    val summary = state.billing.remainingMonth
    val amount = state.money.format(summary.total)
    val line = if (summary.paymentCount > 0) {
        pluralStringResource(R.plurals.scheduled_payments, summary.paymentCount, summary.paymentCount)
    } else {
        // Nothing left this month, so point at the next thing that will charge.
        val next = state.billing.nextPaidSubscriptionId?.let(state::subscription)
        val nextDate = next?.nextPaymentDate(state.today)
        when {
            next != null && nextDate != null -> stringResource(
                R.string.home_next_payment,
                next.name,
                state.money.format(next.price),
                dates.dayMonthWide(nextDate),
            )
            state.subscriptions.isEmpty() -> null
            else -> stringResource(R.string.home_no_paid_renewals)
        }
    }
    HeroAmount(
        eyebrow = stringResource(R.string.home_due_by, dates.dayMonthWide(summary.throughDate)),
        amount = amount,
        summaryLines = listOfNotNull(line),
        modifier = modifier,
    )
}

/**
 * Home with nothing added yet: just the title and a quiet prompt. The add
 * button in the toolbar is the one way in, so there is no second button here.
 */
@Composable
private fun EmptyHome(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxSize().padding(contentPadding).gutter()) {
        ScreenTitle(stringResource(R.string.home_title))
        Column(
            // Scrolls only when the screen is too short to fit it, such as a phone on its side.
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painterResource(R.drawable.ic_add_circle_filled),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(56.dp),
            )
            Text(
                stringResource(R.string.home_empty_title),
                style = RecurType.titleLargeEmphasized,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = RecurDimens.space5, bottom = RecurDimens.space2),
            )
            Text(
                stringResource(R.string.home_empty),
                style = RecurType.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
    }
}

/**
 * A row that slides right to edit and left to delete. Both actions are also
 * offered to TalkBack as named actions, since a swipe is hard to discover.
 */
@Composable
private fun SwipeableSubscriptionRow(
    subscription: Subscription,
    state: RecurUiState,
    dates: DateFormats,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    // The list remembers each row's swipe position by id. Without this, a row
    // brought back by Undo would return still swiped off the screen.
    LaunchedEffect(Unit) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) swipe.snapTo(SwipeToDismissBoxValue.Settled)
    }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        backgroundContent = { SwipeBackground(swipe.dismissDirection) },
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.EndToStart -> onDelete()
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEdit()
                    // Editing doesn't remove the row, so slide it back into place.
                    scope.launch { swipe.reset() }
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
    ) {
        SubscriptionRow(
            subscription = subscription,
            state = state,
            dates = dates,
            onOpen = onOpen,
            onEdit = onEdit,
            onDelete = onDelete,
        )
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue) {
    val colors = MaterialTheme.colorScheme
    val isDelete = direction == SwipeToDismissBoxValue.EndToStart
    if (direction == SwipeToDismissBoxValue.Settled) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = RecurDimens.space3)
            .clip(RoundedCornerShape(RecurDimens.radiusCell))
            .background(if (isDelete) colors.errorContainer else colors.secondaryContainer)
            .padding(horizontal = RecurDimens.space6),
        contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
        ) {
            val tint = if (isDelete) colors.onErrorContainer else colors.onSecondaryContainer
            Icon(
                painterResource(if (isDelete) R.drawable.ic_delete else R.drawable.ic_edit),
                contentDescription = null,
                tint = tint,
            )
            Text(
                stringResource(if (isDelete) R.string.action_delete else R.string.action_edit),
                style = RecurType.labelLargeEmphasized,
                color = tint,
            )
        }
    }
}

/** One payment: emoji, name, "Monthly · 8 Oct" (or "Monthly · Ended 8 Mar"), and the price. */
@Composable
private fun SubscriptionRow(
    subscription: Subscription,
    state: RecurUiState,
    dates: DateFormats,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val frequency = stringResource(subscription.frequency.titleRes)
    val nextPayment = subscription.nextPaymentDate(state.today)
    // With no payment left, the row says when the last one was instead.
    val lastPayment = subscription.finalPaymentDate ?: subscription.startDate
    val price = state.money.format(subscription.price)
    val spoken = if (nextPayment != null) {
        stringResource(R.string.row_state_description, frequency, dates.full(nextPayment), price)
    } else {
        stringResource(R.string.row_ended_state_description, frequency, dates.full(lastPayment), price)
    }
    val whenText = if (nextPayment != null) {
        dates.dayMonthShort(nextPayment)
    } else {
        stringResource(R.string.row_ended, dates.dayMonthShort(lastPayment))
    }
    val editLabel = stringResource(R.string.action_edit)
    val deleteLabel = stringResource(R.string.action_delete)
    // At large text sizes the name, date and price squeeze each other, so the
    // price moves under the name instead of being cut off.
    val stackPrice = LocalDensity.current.fontScale >= 1.5f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RecurDimens.space3)
            .clip(RoundedCornerShape(RecurDimens.radiusCell))
            .clickable(onClick = onOpen)
            .heightIn(min = RecurDimens.rowSubscription)
            .padding(horizontal = RecurDimens.space4, vertical = RecurDimens.space3)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = subscription.name
                stateDescription = spoken
                onClick { onOpen(); true }
                customActions = listOf(
                    CustomAccessibilityAction(editLabel) { onEdit(); true },
                    CustomAccessibilityAction(deleteLabel) { onDelete(); true },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        RowEmoji(subscription.emoji)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RecurDimens.space2)) {
            Text(subscription.name, style = RecurType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.row_frequency_and_date, frequency, whenText),
                style = RecurType.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (stackPrice) {
                Text(price, style = RecurType.bodyLargeTabular, color = colors.onSurfaceVariant)
            }
        }
        if (!stackPrice) {
            Text(price, style = RecurType.bodyLargeTabular, color = colors.onSurfaceVariant, maxLines = 1)
        }
    }
}
