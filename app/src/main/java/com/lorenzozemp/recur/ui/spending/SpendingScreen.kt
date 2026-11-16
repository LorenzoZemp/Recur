package com.lorenzozemp.recur.ui.spending

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.SpendingContribution
import com.lorenzozemp.recur.domain.UpcomingContribution
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.paper.HeroAmount
import com.lorenzozemp.recur.ui.paper.RowEmoji
import com.lorenzozemp.recur.ui.paper.ScreenTitle
import com.lorenzozemp.recur.ui.paper.SectionHeader
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import java.text.NumberFormat
import java.util.UUID

/** The projected yearly cost, and each subscription's share of it. */
@Composable
fun SpendingScreen(
    state: RecurUiState,
    contentPadding: PaddingValues,
    onOpen: (UUID) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    val billing = state.billing
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        item(key = "title") { ScreenTitle(stringResource(R.string.spending_title), Modifier.gutter()) }
        item(key = "hero") { SpendingHero(state, dates, Modifier.gutter()) }
        item(key = "header") { SectionHeader(stringResource(R.string.spending_cost_breakdown), Modifier.gutter()) }

        if (state.isLoaded && billing.spendingContributions.isEmpty() && billing.upcomingContributions.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.spending_empty),
                    style = RecurType.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.gutter().padding(vertical = RecurDimens.space7),
                )
            }
        }
        items(billing.spendingContributions, key = { it.subscriptionId }) { contribution ->
            ContributionRow(contribution, state, onOpen = { onOpen(contribution.subscriptionId) }, Modifier.animateItem())
        }
        // Subscriptions that haven't started sit at the end with no heading:
        // visible, but clearly not part of the total yet.
        items(billing.upcomingContributions, key = { it.subscriptionId }) { upcoming ->
            UpcomingRow(upcoming, state, dates, onOpen = { onOpen(upcoming.subscriptionId) }, Modifier.animateItem())
        }
    }
}

private fun Modifier.gutter() = padding(horizontal = RecurDimens.space6)

@Composable
private fun SpendingHero(state: RecurUiState, dates: DateFormats, modifier: Modifier = Modifier) {
    val billing = state.billing
    val money = state.money
    val upcoming = billing.upcomingContributions
    val upcomingLine = when {
        upcoming.isEmpty() -> null
        // One upcoming subscription names its start date. Several show a
        // count, because one date would suggest the whole amount starts then.
        upcoming.size == 1 -> stringResource(
            R.string.spending_upcoming_one,
            money.format(upcoming.first().annualSpend),
            dates.shortStart(upcoming.first().startDate, state.today),
        )
        else -> pluralStringResource(
            R.plurals.spending_upcoming_many, upcoming.size,
            money.format(upcoming.sumOf { it.annualSpend }), upcoming.size,
        )
    }
    HeroAmount(
        eyebrow = stringResource(R.string.spending_projected_per_year),
        amount = money.format(billing.annualizedSpend),
        summaryLines = listOfNotNull(
            stringResource(
                R.string.spending_month_and_day,
                money.format(billing.normalizedMonthlySpend),
                money.format(billing.perDayCost),
            ),
            pluralStringResource(
                R.plurals.spending_across_paid,
                billing.spendingContributions.size, billing.spendingContributions.size,
            ),
            upcomingLine,
        ),
        modifier = modifier,
    )
}

/** A short start date; the year is added only when it isn't this year. */
private fun DateFormats.shortStart(date: java.time.LocalDate, today: java.time.LocalDate): String =
    if (date.year == today.year) dayMonthShort(date) else full(date)

private fun Modifier.spendingRow(onOpen: () -> Unit, minHeight: androidx.compose.ui.unit.Dp) = this
    .fillMaxWidth()
    .padding(horizontal = RecurDimens.space3)
    .clip(RoundedCornerShape(RecurDimens.radiusCell))
    .clickable(onClick = onOpen)
    .heightIn(min = minHeight)
    .padding(horizontal = RecurDimens.space4, vertical = RecurDimens.space3)

/** One subscription's yearly cost, its share of the total, and a bar for that share. */
@Composable
private fun ContributionRow(
    contribution: SpendingContribution,
    state: RecurUiState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val perYear = stringResource(R.string.spending_per_year, state.money.format(contribution.annualSpend))
    val percent = remember(contribution.share, state.environment.locale) {
        NumberFormat.getPercentInstance(state.environment.locale)
            .apply { maximumFractionDigits = contribution.shareFractionDigits }
            .format(contribution.share)
    }
    val share = stringResource(R.string.spending_share, percent)
    Row(
        modifier = modifier
            .spendingRow(onOpen, RecurDimens.rowContribution)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = contribution.name
                stateDescription = "$perYear, $share"
                onClick { onOpen(); true }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        RowEmoji(contribution.emoji)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RecurDimens.space2)) {
            NameAndAmount(contribution.name, perYear, colors.onSurface)
            Text(share, style = RecurType.bodySmall, color = colors.onSurfaceVariant)
            // The flat bar on purpose: Material's wavy one means "working on it".
            LinearProgressIndicator(
                progress = { contribution.share.toFloat() },
                modifier = Modifier.fillMaxWidth().height(RecurDimens.shareBar).padding(top = 0.dp),
                color = colors.primary,
                trackColor = colors.secondaryContainer,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/** A subscription that hasn't started: softened, with no share or bar, but still tappable. */
@Composable
private fun UpcomingRow(
    upcoming: UpcomingContribution,
    state: RecurUiState,
    dates: DateFormats,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val amount = state.money.format(upcoming.annualSpend)
    val spoken = stringResource(R.string.spending_upcoming_spoken, dates.dayMonthWide(upcoming.startDate), amount)
    Row(
        modifier = modifier
            .spendingRow(onOpen, RecurDimens.rowSubscription)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = upcoming.name
                stateDescription = spoken
                onClick { onOpen(); true }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        RowEmoji(
            upcoming.emoji,
            // Greyed and faded so the picture reads as "not yet" as well as the words.
            Modifier.graphicsLayer {
                alpha = 0.5f
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            },
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RecurDimens.space2)) {
            NameAndAmount(upcoming.name, stringResource(R.string.spending_per_year, amount), colors.onSurfaceVariant)
            Text(
                stringResource(R.string.spending_starting, dates.shortStart(upcoming.startDate, state.today)),
                style = RecurType.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * A name beside its yearly amount. A long name is cut short so the amount
 * stays whole; at large text sizes the amount moves underneath instead.
 */
@Composable
private fun NameAndAmount(name: String, amount: String, nameColor: androidx.compose.ui.graphics.Color) {
    val colors = MaterialTheme.colorScheme
    if (LocalDensity.current.fontScale >= 1.5f) {
        Text(name, style = RecurType.titleMedium, color = nameColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(amount, style = RecurType.bodyMediumTabular, color = colors.onSurfaceVariant)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(RecurDimens.space4)) {
            Text(
                name, style = RecurType.titleMedium, color = nameColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            Text(
                amount, style = RecurType.bodyMediumTabular, color = colors.onSurfaceVariant,
                maxLines = 1, modifier = Modifier.alignByBaseline(),
            )
        }
    }
}
