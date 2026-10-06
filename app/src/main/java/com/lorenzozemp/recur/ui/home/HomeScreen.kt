package com.lorenzozemp.recur.ui.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.Subscription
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

/** What is still due this month, then every subscription in the chosen order. */
@Composable
fun HomeScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    onOpen: (UUID) -> Unit,
    onEdit: (UUID) -> Unit,
    onDelete: (UUID) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) {
        item(key = "title") { ScreenTitle(stringResource(R.string.home_title), Modifier.gutter()) }
        item(key = "hero") { RemainingMonthHero(state, dates, Modifier.gutter()) }
        item(key = "header") { SectionHeader(stringResource(R.string.home_all_subscriptions), Modifier.gutter()) }

        if (state.isLoaded && state.subscriptions.isEmpty()) {
            item(key = "empty") { EmptyState(onAdd, Modifier.gutter()) }
        }
        items(state.subscriptions, key = { it.id }) { subscription ->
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
    }
}

private fun Modifier.gutter() = padding(horizontal = RecurDimens.space6)

@Composable
private fun RemainingMonthHero(state: RecurUiState, dates: DateFormats, modifier: Modifier = Modifier) {
    val summary = state.billing.remainingMonth
    val amount = state.money.format(summary.total)
    val line = if (summary.paymentCount > 0) {
        stringResource(
            R.string.home_due_summary,
            pluralStringResource(R.plurals.scheduled_payments, summary.paymentCount, summary.paymentCount),
            pluralStringResource(R.plurals.subscription_count, summary.subscriptionCount, summary.subscriptionCount),
        )
    } else {
        // Nothing left this month, so point at the next thing that will charge.
        val next = state.billing.nextPaidSubscriptionId?.let(state::subscription)
        when {
            next != null -> stringResource(
                R.string.home_next_payment,
                next.name,
                state.money.format(next.price),
                dates.dayMonthWide(next.nextPaymentDate(state.today)),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyState(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = RecurDimens.space7),
        verticalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        Text(
            stringResource(R.string.home_empty),
            style = RecurType.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onAdd) {
            Text(stringResource(R.string.action_add_subscription))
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

/** One subscription: emoji, name, "Monthly · 8 Oct", and the price. */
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
    val price = state.money.format(subscription.price)
    val spoken = stringResource(R.string.row_state_description, frequency, dates.full(nextPayment), price)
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
                stringResource(R.string.row_frequency_and_date, frequency, dates.dayMonthShort(nextPayment)),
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
