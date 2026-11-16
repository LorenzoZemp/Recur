package com.lorenzozemp.recur.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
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
import com.lorenzozemp.recur.ui.theme.SquashSteps
import com.lorenzozemp.recur.ui.theme.SquashedSans
import com.lorenzozemp.recur.ui.titleRes
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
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
    listState: LazyListState = rememberLazyListState(),
) {
    if (state.isEmpty) {
        EmptyHome(contentPadding, modifier)
        return
    }
    val dates = remember(state.environment.locale) { DateFormats(state.environment.locale) }
    // Loads the narrower faces a swiped label squashes through ahead of the
    // first swipe, so that swipe doesn't stutter while they load.
    val fonts = LocalFontFamilyResolver.current
    LaunchedEffect(fonts) { SquashedSans.forEach { fonts.preload(it) } }
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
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
    // A slow swipe acts once it's past halfway, held still or still moving.
    // That matches targetValue, so the pill's colour and the haptic tell the
    // truth. (The stock 56dp only applies while the finger is still moving,
    // so the same spot could act or spring back.) A flick acts at any distance.
    val swipe = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance / 2f })
    val scope = rememberCoroutineScope()
    // The list remembers each row's swipe position by id. Without this, a row
    // brought back by Undo would return still swiped off the screen.
    LaunchedEffect(Unit) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) swipe.snapTo(SwipeToDismissBoxValue.Settled)
    }
    // A tick as the drag crosses the point where letting go acts, and another
    // if it's pulled back. Only while a finger is down, so the row springing
    // back after Edit or snapping back after Undo stays silent.
    val held = remember { mutableStateOf(false) }
    val view = LocalView.current
    LaunchedEffect(swipe) {
        snapshotFlow { swipe.targetValue }.collect { target ->
            if (!held.value) return@collect
            view.performHapticFeedback(
                if (target == SwipeToDismissBoxValue.Settled) HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
                else HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            )
        }
    }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier.trackHeld(held),
        backgroundContent = { SwipeAction(swipe) },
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

/** Keeps [held] true while a finger is down here, watching the touch without taking it from the swipe. */
private fun Modifier.trackHeld(held: MutableState<Boolean>) = pointerInput(held) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        held.value = true
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
            } while (event.changes.any { it.pressed })
        } finally {
            held.value = false
        }
    }
}

/**
 * The edit or delete pill behind a swiped row. It only fills the gap the row
 * has slid out of, so it never shows through the row's text, and rows can
 * stay clear so the paper grain runs unbroken. Its colour builds with the
 * drag, from a quiet tone to the action's colour at the point where letting
 * go acts.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwipeAction(swipe: SwipeToDismissBoxState) {
    // Through derivedStateOf, so this recomposes when the direction flips rather than on every frame of the drag.
    val direction by remember(swipe) { derivedStateOf { swipe.dismissDirection } }
    if (direction == SwipeToDismissBoxValue.Settled) return
    val isDelete = direction == SwipeToDismissBoxValue.EndToStart
    val colors = MaterialTheme.colorScheme
    val quiet = colors.surfaceContainerHigh
    val onQuiet = colors.onSurface
    val action = if (isDelete) colors.errorContainer else colors.primaryContainer
    val onAction = if (isDelete) colors.onErrorContainer else colors.onPrimaryContainer

    // How far the row is towards halfway, where letting go acts: 0 to 1.
    // Only read while drawing, so a drag redraws the pill without recomposing it.
    var rowWidth by remember { mutableIntStateOf(0) }
    fun reach() = if (rowWidth == 0) 0f else (abs(swipe.requireOffset()) / (rowWidth / 2f)).coerceIn(0f, 1f)

    // Once the pill is too narrow for the whole label, the label is pressed
    // into the icon rather than cut off mid-word: condensed along the font's
    // own width axis, heavier and taller. Three quarters squashed, it pops.
    // Springs carry all of it, so it lags, overshoots and settles like
    // something soft instead of tracking the finger exactly.
    val density = LocalDensity.current
    val gap = with(density) { RecurDimens.space2.toPx() }
    val labelText = stringResource(if (isDelete) R.string.action_delete else R.string.action_edit)
    val measurer = rememberTextMeasurer()
    val restWidth = remember(labelText, density) {
        measurer.measure(labelText, RecurType.labelLargeEmphasized).size.width.toFloat()
    }
    // Everything in the pill besides the label: padding at both ends, the icon and the space after it.
    val chrome = with(density) { (RecurDimens.space4 * 2 + ActionIconSize + RecurDimens.space3).toPx() }
    // How much of the label the pill can't fit: 1 when none of it does, below 0 when there's room to spare.
    fun shortfall() = (restWidth + chrome - (abs(swipe.requireOffset()) - gap)) / restWidth

    val motion = MaterialTheme.motionScheme
    val bouncy = motion.fastSpatialSpec<Float>()
    // Long enough for the swell to register, still quick.
    val fade = motion.defaultEffectsSpec<Float>()
    // Starts fully squashed and hidden, since the pill starts with no room at all.
    val squash = remember { Animatable(1f) }
    var popped by remember { mutableStateOf(true) }
    LaunchedEffect(swipe, restWidth, chrome) {
        val target = snapshotFlow { shortfall().coerceIn(0f, 1f) }
        // A little apart, so a finger resting right on the edge doesn't make it flicker.
        launch { target.collect { if (it >= PopAt) popped = true else if (it <= PopAt - 0.1f) popped = false } }
        // Each new target keeps the spring's speed, so it chases the pill instead of jumping.
        target.collectLatest { squash.animateTo(it, bouncy) }
    }
    // The pill's edge is a wall: the label can lag behind it while relaxing,
    // with a little overshoot into a wide, flat stretch, but never while
    // being pushed, so it's never cut off.
    fun pressed() = max(squash.value, shortfall()).coerceIn(-0.15f, 1f)
    // Only changes when the squash reaches the next narrower face, not every frame.
    // The narrowest face arrives right as it pops, so it's never just thinned by scaling.
    val face by remember {
        derivedStateOf { (pressed().coerceAtLeast(0f) / PopAt * SquashSteps).roundToInt().coerceAtMost(SquashSteps) }
    }

    val labelAlpha = remember { Animatable(0f) }
    val swell = remember { Animatable(1f) }
    val iconKick = remember { Animatable(1f) }
    LaunchedEffect(popped) {
        // Hidden from the start, so there's nothing to pop yet.
        if (popped && labelAlpha.value == 0f) return@LaunchedEffect
        // The icon takes the hit and springs back.
        launch { iconKick.animateTo(1f, bouncy, initialVelocity = 4f) }
        if (popped) {
            // A quick swell as it fades, like a bubble going.
            launch { labelAlpha.animateTo(0f, fade) }
            swell.animateTo(1.3f, bouncy)
        } else {
            // Back from small, overshooting its size before it settles.
            swell.snapTo(0.6f)
            launch { labelAlpha.animateTo(1f, fade) }
            swell.animateTo(1f, bouncy)
        }
    }
    var labelWidth by remember { mutableIntStateOf(0) }
    // Which way is towards the icon: the label sits before it on the delete side, after it on the edit side.
    val labelLeftOfIcon = isDelete != (LocalLayoutDirection.current == LayoutDirection.Rtl)

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rowWidth = it.width }
            .padding(horizontal = RecurDimens.space3)
    ) {
        Box(
            modifier = Modifier
                .align(if (isDelete) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .layout { measurable, constraints ->
                    // As wide as the gap the row has left, less a sliver of paper between the two.
                    // Read here rather than in composition, so the drag only re-measures the pill.
                    val width = (abs(swipe.requireOffset()) - gap).roundToInt().coerceIn(0, constraints.maxWidth)
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, placeable.height) { placeable.place(0, 0) }
                }
                .clip(CircleShape)
                .drawBehind { drawRect(lerp(quiet, action, reach())) },
            contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            // Laid out at full size against the screen edge, so the growing pill
            // uncovers the icon first, then the label. The icon lines up with
            // the row's emoji or price at rest.
            Row(
                modifier = Modifier
                    .wrapContentWidth(if (isDelete) Alignment.End else Alignment.Start, unbounded = true)
                    .drawTinted { lerp(onQuiet, onAction, reach()) }
                    .padding(horizontal = RecurDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
            ) {
                val icon = @Composable {
                    Icon(
                        painterResource(if (isDelete) R.drawable.ic_delete else R.drawable.ic_edit),
                        contentDescription = null,
                        tint = onQuiet,
                        modifier = Modifier.size(ActionIconSize).graphicsLayer {
                            scaleX = iconKick.value
                            scaleY = iconKick.value
                        },
                    )
                }
                val label = @Composable {
                    Text(
                        labelText,
                        style = RecurType.labelLargeEmphasized.copy(fontFamily = SquashedSans[face]),
                        color = onQuiet,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .onSizeChanged { labelWidth = it.width }
                            .graphicsLayer {
                                val pressed = pressed()
                                // The width axis moves in steps; scaling makes up the rest, so the
                                // label is always exactly as narrow as the squash says.
                                val fit = if (labelWidth == 0) 1f else (1f - pressed) * restWidth / labelWidth
                                transformOrigin = TransformOrigin(if (labelLeftOfIcon) 1f else 0f, 0.5f)
                                scaleX = fit.coerceIn(0f, 1.15f) * swell.value
                                // The bulge follows the spring, so it swells a moment after the
                                // squeeze and wobbles as it settles.
                                scaleY = (1f + 0.45f * squash.value.coerceIn(-0.15f, 1f)) * swell.value
                                // Closes the space between label and icon as it's pressed in.
                                translationX = (if (labelLeftOfIcon) 1f else -1f) *
                                    pressed.coerceAtLeast(0f) * RecurDimens.space3.toPx()
                                alpha = labelAlpha.value
                            },
                    )
                }
                if (isDelete) { label(); icon() } else { icon(); label() }
            }
        }
    }
}

/**
 * Draws everything inside in one colour, keeping its shapes and transparency.
 * The colour is read while drawing, so changing it every frame only redraws.
 */
private fun Modifier.drawTinted(color: () -> Color) = drawWithCache {
    val paint = Paint()
    onDrawWithContent {
        paint.colorFilter = ColorFilter.tint(color(), BlendMode.SrcIn)
        drawIntoCanvas { canvas ->
            // Room around the edges for content that's scaled up past its bounds.
            canvas.saveLayer(size.toRect().inflate(size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
}

/** How squashed the label is when it pops: three quarters of it no longer fits. */
private const val PopAt = 0.75f

/** The edit and delete icons, at Material's standard icon size. */
private val ActionIconSize = 24.dp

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
