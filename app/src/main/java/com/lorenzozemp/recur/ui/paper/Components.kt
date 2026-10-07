package com.lorenzozemp.recur.ui.paper

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType

/** True when system animations are switched off; springs then snap and numbers don't roll. */
@Composable
fun animationsEnabled(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) != 0f
    }
}

/** The large title at the top of each of the four main screens. It scrolls with the content. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = RecurType.headlineLargeEmphasized,
        modifier = modifier
            .padding(top = RecurDimens.space7, bottom = RecurDimens.space3)
            .semantics { heading() },
    )
}

/** A heading above a list, such as "All subscriptions". */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = RecurType.titleLargeEmphasized,
        modifier = modifier.padding(bottom = RecurDimens.space2).semantics { heading() },
    )
}

/**
 * The one big number on a screen, with a small label above it and plain
 * words below. TalkBack reads it as a single item.
 */
@Composable
fun HeroAmount(
    eyebrow: String,
    amount: String,
    summaryLines: List<String>,
    modifier: Modifier = Modifier,
    /** What TalkBack reads after the eyebrow; defaults to the amount and summary. */
    spokenValue: String = (listOf(amount) + summaryLines).joinToString(", "),
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = RecurDimens.space5, bottom = RecurDimens.space7)
            .clearAndSetSemantics {
                contentDescription = eyebrow
                stateDescription = spokenValue
            }
    ) {
        Text(
            text = eyebrow,
            style = RecurType.labelMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = RecurDimens.space3),
        )
        RollingAmount(amount)
        for (line in summaryLines) {
            Text(
                text = line,
                style = RecurType.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = RecurDimens.space2),
            )
        }
    }
}

/** The hero figure. It cross-fades when the value changes and shrinks rather than truncating. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RollingAmount(amount: String) {
    // A long amount steps down from 48 to 40 to 34 before it would ever be cut off.
    val style = when {
        amount.length > 12 -> RecurType.displayMedium.copy(fontSize = 34.sp, lineHeight = 42.sp)
        amount.length > 9 -> RecurType.displayMedium.copy(fontSize = 40.sp, lineHeight = 48.sp)
        else -> RecurType.displayMedium
    }
    if (!animationsEnabled()) {
        Text(amount, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    AnimatedContent(
        targetState = amount,
        transitionSpec = { fadeIn(spec) togetherWith fadeOut(spec) },
        label = "hero amount",
    ) { value ->
        Text(value, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A subscription's emoji in a fixed-width column, so names line up down a list. */
@Composable
fun RowEmoji(emoji: String, modifier: Modifier = Modifier) {
    // Sized in dp, not sp: the glyph is a picture, and the text beside it
    // already grows with the font-size setting.
    val size = with(LocalDensity.current) { RecurDimens.emojiRow.toSp() }
    Box(modifier = modifier.width(40.dp), contentAlignment = Alignment.Center) {
        Text(text = emoji, fontSize = size, modifier = Modifier.clearAndSetSemantics { })
    }
}

/**
 * The emoji on a soft nine-sided cookie, heading the detail sheet and the
 * editor. The cookie gives a quarter turn whenever the emoji changes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmojiHero(emoji: String, modifier: Modifier = Modifier, description: String? = null) {
    val turn = remember { Animatable(0f) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val animate = animationsEnabled()
    // The emoji the hero opened with is simply shown; only a change earns the turn.
    var shown by remember { mutableStateOf(emoji) }
    LaunchedEffect(emoji) {
        if (emoji == shown) return@LaunchedEffect
        shown = emoji
        val target = turn.targetValue + 90f
        if (animate) turn.animateTo(target, spring) else turn.snapTo(target)
    }
    val glyphSize = with(LocalDensity.current) { 48.dp.toSp() }
    Box(
        modifier = modifier
            .size(RecurDimens.emojiHero)
            .then(
                if (description != null) Modifier.semantics { contentDescription = description }
                else Modifier.clearAndSetSemantics { }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .rotate(turn.value)
                .background(MaterialTheme.colorScheme.secondaryContainer, MaterialShapes.Cookie9Sided.toShape())
        )
        Text(text = emoji, fontSize = glyphSize)
    }
}

/** The one opaque container for grouped content, such as the calendar month. */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(RecurDimens.space7),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RecurDimens.radiusCard))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(contentPadding),
        content = content,
    )
}

/** The small label above a group of settings or form rows. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = RecurType.labelLargeEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(start = RecurDimens.space5, bottom = RecurDimens.space3)
            .semantics { heading() },
    )
}

/** Where a row sits in its group, which decides which corners are fully rounded. */
enum class SegmentPosition {
    First, Middle, Last, Only;

    companion object {
        fun of(index: Int, count: Int) = when {
            count == 1 -> Only
            index == 0 -> First
            index == count - 1 -> Last
            else -> Middle
        }
    }
}

/**
 * One row of a segmented group. Rows in a group sit 2dp apart with small
 * corners where they meet and large corners on the outside, instead of
 * dividers inside one card.
 */
@Composable
fun SegmentRow(
    position: SegmentPosition,
    modifier: Modifier = Modifier,
    minHeight: Dp = RecurDimens.rowSettings,
    leadingIcon: Int? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val outer = RecurDimens.radiusGroup
    val seam = RecurDimens.radiusSeam
    val shape = when (position) {
        SegmentPosition.First -> RoundedCornerShape(outer, outer, seam, seam)
        SegmentPosition.Middle -> RoundedCornerShape(seam)
        SegmentPosition.Last -> RoundedCornerShape(seam, seam, outer, outer)
        SegmentPosition.Only -> RoundedCornerShape(outer)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            // After the clip, so the press ripple keeps the row's rounded corners.
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = minHeight)
            .padding(horizontal = RecurDimens.space5, vertical = RecurDimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecurDimens.space5),
    ) {
        if (leadingIcon != null) {
            Icon(painterResource(leadingIcon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        content()
    }
}

/** Stacks [SegmentRow]s with the 2dp seam between them. */
@Composable
fun SegmentGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RecurDimens.space1), content = content)
}

/** An inline error under a form group. */
@Composable
fun ValidationMessage(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = RecurDimens.space5, top = RecurDimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_error_filled),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
        )
        Text(text, style = RecurType.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
