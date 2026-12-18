package com.lorenzozemp.recur.ui.paper

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.graphics.shapes.Morph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import androidx.compose.ui.graphics.drawOutline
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
fun animationsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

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
fun RowEmoji(
    emoji: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit? = null,
) {
    // Sized in dp, not sp: the glyph is a picture, and the text beside it
    // already grows with the font-size setting.
    val resolvedSize = fontSize ?: with(LocalDensity.current) { RecurDimens.emojiRow.toSp() }
    Text(
        text = emoji,
        fontSize = resolvedSize,
        textAlign = TextAlign.Center,
        modifier = modifier.width(40.dp).clearAndSetSemantics { },
    )
}

/** The morph pairs between the shapes the editor's hero drifts through, built lazily once. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val HeroMorphs by lazy {
    val shapes = listOf(
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Cookie12Sided,
        MaterialShapes.Square,
        MaterialShapes.Flower,
    )
    shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) }
}

/** The hero starts a new morph this often, counting from the start of the last one. */
private const val HERO_MORPH_EVERY_MILLIS = 2_000L

/** How far the hero's shape turns during each morph, in degrees. */
private const val HERO_TURN_PER_MORPH = 30f

/**
 * The emoji on a soft nine-sided cookie, heading the detail sheet and the
 * editor. The emoji pops whenever it changes.
 *
 * With [morphing] the cookie morphs through [HeroMorphs], turning a little
 * each time, and with [onClick] the whole hero becomes a button. Between
 * morphs it rests completely still, so nothing redraws while it waits.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmojiHero(
    emoji: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    morphing: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    val motion = MaterialTheme.motionScheme
    val animate = animationsEnabled()
    val color = MaterialTheme.colorScheme.secondaryContainer

    // The emoji the hero opened with is simply shown; only a change earns the pop.
    val pop = remember { Animatable(1f) }
    val popSpec = motion.defaultSpatialSpec<Float>()
    var shown by remember { mutableStateOf(emoji) }
    LaunchedEffect(emoji) {
        if (emoji == shown) return@LaunchedEffect
        shown = emoji
        if (animate) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, popSpec)
        }
    }

    // Morph number n runs from shape n to the one after it. `morphsDone` only
    // ever counts up, so the turn keeps going the same way round.
    var morphsDone by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    val morphSpec = motion.slowSpatialSpec<Float>()
    if (morphing && animate) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(HERO_MORPH_EVERY_MILLIS)
                // Run the morph alongside the wait, so its length doesn't stretch the rhythm.
                launch {
                    progress.animateTo(1f, morphSpec)
                    morphsDone += 1
                    progress.snapTo(0f)
                }
            }
        }
    } else if (progress.value != 0f) {
        // Stopped part-way through a morph: settle on the shape it was heading for.
        LaunchedEffect(Unit) {
            morphsDone += 1
            progress.snapTo(0f)
        }
    }

    val interaction = if (onClick != null) remember { MutableInteractionSource() } else null
    val squeezeState = if (interaction != null) {
        val pressed by interaction.collectIsPressedAsState()
        animateFloatAsState(
            targetValue = if (pressed && animate) 0.92f else 1f,
            animationSpec = motion.fastSpatialSpec(),
            label = "squeeze",
        )
    } else null

    val glyphSize = with(LocalDensity.current) { 48.dp.toSp() }
    Box(
        modifier = modifier
            .size(RecurDimens.emojiHero)
            .then(
                if (squeezeState != null) {
                    Modifier.graphicsLayer {
                        val s = squeezeState.value
                        scaleX = s
                        scaleY = s
                    }
                } else Modifier
            )
            .then(
                if (onClick != null && interaction != null) Modifier.clickable(
                    interactionSource = interaction,
                    // The shapes poke outside a circle, so the ripple is a soft unbounded one.
                    indication = ripple(bounded = false, radius = RecurDimens.emojiHero / 2),
                    role = Role.Button,
                    onClickLabel = onClickLabel,
                    onClick = onClick,
                ) else Modifier
            )
            .then(
                if (description != null) Modifier.semantics { contentDescription = description }
                else Modifier.clearAndSetSemantics { }
            ),
        contentAlignment = Alignment.Center,
    ) {
        val useMorphs = morphing || morphsDone > 0
        val staticShape = if (!useMorphs) MaterialShapes.Cookie9Sided.toShape() else null
        Box(
            Modifier
                .matchParentSize()
                // Read inside the layer and draw blocks, so each frame redraws without recomposing.
                .then(
                    if (useMorphs) {
                        Modifier.graphicsLayer { rotationZ = (morphsDone + progress.value) * HERO_TURN_PER_MORPH }
                    } else Modifier
                )
                .drawWithCache {
                    if (staticShape != null) {
                        val outline = staticShape.createOutline(size, layoutDirection, this)
                        onDrawBehind {
                            drawOutline(outline, color)
                        }
                    } else {
                        val path = Path()
                        // Material's shapes are one unit across; stretch them to the hero's size.
                        val stretch = Matrix().apply { scale(x = size.width, y = size.height) }
                        val morphs = HeroMorphs
                        onDrawBehind {
                            path.rewind()
                            morphs[morphsDone % morphs.size].toPath(progress = progress.value, path = path)
                            path.transform(stretch)
                            path.translate(size.center - path.getBounds().center)
                            drawPath(path, color)
                        }
                    }
                }
        )
        Text(
            text = emoji,
            fontSize = glyphSize,
            // The hero's own description already names the emoji.
            modifier = Modifier
                .graphicsLayer {
                    val s = pop.value
                    scaleX = s
                    scaleY = s
                }
                .clearAndSetSemantics { },
        )
    }
}

private val PaperCardShape = RoundedCornerShape(RecurDimens.radiusCard)
private val SegmentFirstShape = RoundedCornerShape(
    RecurDimens.radiusGroup,
    RecurDimens.radiusGroup,
    RecurDimens.radiusSeam,
    RecurDimens.radiusSeam,
)
private val SegmentMiddleShape = RoundedCornerShape(RecurDimens.radiusSeam)
private val SegmentLastShape = RoundedCornerShape(
    RecurDimens.radiusSeam,
    RecurDimens.radiusSeam,
    RecurDimens.radiusGroup,
    RecurDimens.radiusGroup,
)
private val SegmentOnlyShape = RoundedCornerShape(RecurDimens.radiusGroup)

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
            .clip(PaperCardShape)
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
    val shape = when (position) {
        SegmentPosition.First -> SegmentFirstShape
        SegmentPosition.Middle -> SegmentMiddleShape
        SegmentPosition.Last -> SegmentLastShape
        SegmentPosition.Only -> SegmentOnlyShape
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
