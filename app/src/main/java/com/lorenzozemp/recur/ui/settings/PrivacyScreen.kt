package com.lorenzozemp.recur.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.paper.GroupLabel
import com.lorenzozemp.recur.ui.paper.PaperCard
import com.lorenzozemp.recur.ui.paper.SegmentGroup
import com.lorenzozemp.recur.ui.paper.SegmentPosition
import com.lorenzozemp.recur.ui.paper.SegmentRow
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType

private class PrivacyDetail(@param:DrawableRes val icon: Int, @param:StringRes val title: Int, @param:StringRes val body: Int)

private val details = listOf(
    PrivacyDetail(R.drawable.ic_smartphone, R.string.privacy_device_title, R.string.privacy_device_body),
    PrivacyDetail(R.drawable.ic_visibility_off, R.string.privacy_design_title, R.string.privacy_design_body),
    PrivacyDetail(R.drawable.ic_notifications, R.string.privacy_reminders_title, R.string.privacy_reminders_body),
    PrivacyDetail(R.drawable.ic_cloud_off, R.string.privacy_backup_title, R.string.privacy_backup_body),
    PrivacyDetail(R.drawable.ic_sports_bar, R.string.privacy_tips_title, R.string.privacy_tips_body),
    PrivacyDetail(R.drawable.ic_delete, R.string.privacy_delete_title, R.string.privacy_delete_body),
)

// The full policy lives on the web so it can be updated without an app release.
private const val PRIVACY_POLICY_URL = "https://lorenzomakes.app/recur-android/privacy"

/** Where Recur keeps data and what it does and doesn't do with it. The only screen pushed from Settings. */
@Composable
fun PrivacyScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(contentPadding),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = RecurDimens.space3, top = RecurDimens.space3),
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.privacy_title),
                style = RecurType.titleLargeEmphasized,
                modifier = Modifier.padding(start = RecurDimens.space2).semantics { heading() },
            )
        }

        Column(Modifier.padding(horizontal = RecurDimens.space6).padding(top = RecurDimens.space5)) {
            PaperCard {
                Icon(
                    painterResource(R.drawable.ic_front_hand),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    stringResource(R.string.privacy_headline),
                    style = RecurType.titleLargeEmphasized,
                    modifier = Modifier.padding(top = RecurDimens.space4, bottom = RecurDimens.space2),
                )
                Text(
                    stringResource(R.string.privacy_summary),
                    style = RecurType.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            GroupLabel(stringResource(R.string.privacy_details), Modifier.padding(top = RecurDimens.space7))
            SegmentGroup {
                details.forEachIndexed { index, detail ->
                    SegmentRow(
                        SegmentPosition.of(index, details.size + 1),
                        minHeight = RecurDimens.rowSubscription,
                        leadingIcon = detail.icon,
                        // One merged item per detail, so TalkBack reads the title with its explanation.
                        modifier = Modifier.semantics(mergeDescendants = true) { },
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(vertical = RecurDimens.space2),
                            verticalArrangement = Arrangement.spacedBy(RecurDimens.space1),
                        ) {
                            Text(stringResource(detail.title), style = RecurType.titleMedium)
                            Text(
                                stringResource(detail.body),
                                style = RecurType.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val uriHandler = LocalUriHandler.current
                SegmentRow(
                    SegmentPosition.Last,
                    leadingIcon = R.drawable.ic_description,
                    // openUri throws when no app can open web links, which shouldn't crash Privacy.
                    onClick = { runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) } },
                ) {
                    Text(
                        stringResource(R.string.privacy_policy_link),
                        style = RecurType.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painterResource(R.drawable.ic_open_in_new),
                        contentDescription = stringResource(R.string.privacy_policy_opens_browser),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
