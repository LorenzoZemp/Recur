package com.lorenzozemp.recur.ui.paper

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.RecurDimens
import com.lorenzozemp.recur.ui.theme.RecurType
import com.lorenzozemp.recur.ui.theme.SquashSteps
import com.lorenzozemp.recur.ui.theme.SquashedSans
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val SquashedLabelStyles = SquashedSans.map { RecurType.labelLargeEmphasized.copy(fontFamily = it) }

private class HeldFlag(var value: Boolean = false)

/**
 * Loads the narrower faces a swiped label squashes through ahead of the
 * first swipe, so that swipe doesn't stutter while they load.
 */
@Composable
fun PreloadSwipeFonts() {
    val fonts = LocalFontFamilyResolver.current
    LaunchedEffect(fonts) { SquashedSans.forEach { fonts.preload(it) } }
}

/**
 * A row that slides right to edit and left to delete. Callers should also
 * offer both actions to TalkBack as named actions, since a swipe is hard to
 * discover.
 */
@Composable
fun SwipeablePaymentRow(
    view: View,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    // A slow swipe acts once it's past halfway, held still or still moving.
    // That matches targetValue, so the pill's colour and the haptic tell the
    // truth. (The stock 56dp only applies while the finger is still moving,
    // so the same spot could act or spring back.) A flick acts at any distance.
    val swipe = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance / 2f })
    val scope = rememberCoroutineScope()
    // The list remembers each row's swipe position by id. Without this, a row
    // brought back by Undo would return still swiped off the screen.
    // Read without observation so an active swipe never triggers a snap back
    // before SwipeToDismissBox invokes onDismiss.
    val initialNeedsReset = remember(swipe) {
        Snapshot.withoutReadObservation { swipe.currentValue != SwipeToDismissBoxValue.Settled }
    }
    if (initialNeedsReset) {
        LaunchedEffect(swipe) { swipe.snapTo(SwipeToDismissBoxValue.Settled) }
    }
    val held = remember { HeldFlag() }
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier.trackHeld(held),
        backgroundContent = { SwipeAction(swipe, held, view) },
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
        content = content,
    )
}

/** Keeps [held] true while a finger is down here, watching the touch without taking it from the swipe. */
private fun Modifier.trackHeld(held: HeldFlag) = pointerInput(held) {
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
private fun SwipeAction(swipe: SwipeToDismissBoxState, held: HeldFlag, view: View) {
    // Through derivedStateOf, so this recomposes when the direction flips rather than on every frame of the drag.
    val direction by remember(swipe) { derivedStateOf { swipe.dismissDirection } }
    if (direction == SwipeToDismissBoxValue.Settled) return
    val isDelete = direction == SwipeToDismissBoxValue.EndToStart

    // A tick as the drag crosses the point where letting go acts, and another
    // if it's pulled back. Only while a finger is down, so the row springing
    // back after Edit or snapping back after Undo stays silent.
    LaunchedEffect(swipe, view, held) {
        var last = SwipeToDismissBoxValue.Settled
        snapshotFlow { swipe.targetValue }.collect { target ->
            if (target == last) return@collect
            last = target
            if (!held.value) return@collect
            view.performHapticFeedback(
                if (target == SwipeToDismissBoxValue.Settled) HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
                else HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            )
        }
    }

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
    LaunchedEffect(swipe, restWidth, chrome, gap) {
        snapshotFlow { shortfall().coerceIn(0f, 1f) }.collectLatest { target ->
            // A little apart, so a finger resting right on the edge doesn't make it flicker.
            if (target >= PopAt) popped = true else if (target <= PopAt - 0.1f) popped = false
            // Each new target keeps the spring's speed, so it chases the pill instead of jumping.
            squash.animateTo(target, bouncy)
        }
    }
    // The pill's edge is a wall: the label can lag behind it while relaxing,
    // with a little overshoot into a wide, flat stretch, but never while
    // being pushed, so it's never cut off.
    fun pressed() = max(squash.value, shortfall()).coerceIn(-0.15f, 1f)
    // Only changes when the squash reaches the next narrower face, not every frame.
    // The narrowest face arrives right as it pops, so it's never just thinned by scaling.
    val face by remember(swipe, restWidth, chrome, gap) {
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
    val tintColor = remember(onQuiet, onAction, swipe) {
        ColorProducer { lerp(onQuiet, onAction, reach()) }
    }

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
                    .padding(horizontal = RecurDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RecurDimens.space3),
            ) {
                val icon = @Composable {
                    Icon(
                        painter = painterResource(if (isDelete) R.drawable.ic_delete else R.drawable.ic_edit),
                        tint = tintColor,
                        contentDescription = null,
                        modifier = Modifier.size(ActionIconSize).graphicsLayer {
                            scaleX = iconKick.value
                            scaleY = iconKick.value
                        },
                    )
                }
                val label = @Composable {
                    BasicText(
                        text = labelText,
                        style = SquashedLabelStyles[face],
                        color = tintColor,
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

/** How squashed the label is when it pops: three quarters of it no longer fits. */
private const val PopAt = 0.75f

/** The edit and delete icons, at Material's standard icon size. */
private val ActionIconSize = 24.dp
