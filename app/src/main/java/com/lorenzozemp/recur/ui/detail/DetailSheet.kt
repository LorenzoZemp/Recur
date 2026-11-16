package com.lorenzozemp.recur.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.domain.Subscription
import com.lorenzozemp.recur.domain.finalPaymentDate
import com.lorenzozemp.recur.domain.nextPaymentDate
import com.lorenzozemp.recur.ui.DateFormats
import com.lorenzozemp.recur.ui.RecurUiState
import com.lorenzozemp.recur.ui.paper.EmojiHero
import com.lorenzozemp.recur.ui.paper.GlassButton
import com.lorenzozemp.recur.ui.paper.GlassDefaults
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import com.lorenzozemp.recur.ui.titleRes

/** The read-only facts about one subscription, with Edit and Delete. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailSheetContent(
    subscription: Subscription,
    state: RecurUiState,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            // The sheet runs to the bottom edge; this keeps Delete clear of the gesture bar.
            .navigationBarsPadding()
            .padding(horizontal = RecurDimens.space6)
            .padding(bottom = RecurDimens.space7),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pulled left so the icon, not its 48dp touch area, lines up with the gutter.
            IconButton(onClick = onClose, modifier = Modifier.padding(start = 0.dp)) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close))
            }
            // Glass, one step off the sheet's own glass tint, like Save in the editor it opens.
            GlassButton(
                onClick = onEdit,
                tint = GlassDefaults.raisedTint(),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.action_edit), modifier = Modifier.padding(start = RecurDimens.space3))
            }
        }

        EmojiHero(subscription.emoji, modifier = Modifier.padding(top = RecurDimens.space2, bottom = RecurDimens.space4))
        Text(
            subscription.name,
            style = RecurType.titleLargeEmphasized,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(
                R.string.row_frequency_and_date,
                stringResource(subscription.frequency.titleRes),
                state.money.format(subscription.price),
            ),
            style = RecurType.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = RecurDimens.space5),
        )

        Fact(stringResource(R.string.detail_started), dates.full(subscription.startDate))
        // Once the end date has passed there is no next payment to show.
        subscription.nextPaymentDate(state.today)?.let { Fact(stringResource(R.string.detail_next_payment), dates.full(it)) }
        subscription.finalPaymentDate?.let { Fact(stringResource(R.string.detail_final_payment), dates.full(it)) }
        Fact(stringResource(R.string.detail_paid_so_far), state.money.format(state.billing.paidSoFar(subscription.id)))

        TextButton(
            onClick = onDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
            modifier = Modifier.padding(top = RecurDimens.space3),
        ) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.action_delete_subscription), modifier = Modifier.padding(start = RecurDimens.space3))
        }
    }
}

/** A label and its value on one line; TalkBack reads the pair together. */
@Composable
private fun Fact(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RecurDimens.tapMin)
            .semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = RecurType.bodyLarge)
        Text(value, style = RecurType.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
