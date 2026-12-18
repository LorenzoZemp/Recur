package com.lorenzozemp.recur.ui.paper

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.blur.hazeBlur

// The top of the screen has no bar. Once content scrolls under the status bar, a soft frost of
// the paper fades in over it, thinning to nothing just below, so no line marks where it ends.

// How far below the status bar the frost takes to fade to nothing.
private val FadeLength = 24.dp

/**
 * Whether the current screen's content sits under the top edge. The screen showing reports
 * its scroll with [follow]; the top edge reads [scrolled].
 */
@Stable
class TopEdgeState {
    private var target: Any? by mutableStateOf(null)

    val scrolled: Boolean
        get() = when (val current = target) {
            is LazyListState -> current.firstVisibleItemIndex > 0 || current.firstVisibleItemScrollOffset > 0
            is ScrollState -> current.value > 0
            else -> false
        }

    fun follow(list: LazyListState) {
        target = list
    }

    fun follow(scroll: ScrollState) {
        target = scroll
    }

    /** For screens with nothing to scroll, like empty Home. */
    fun followNothing() {
        target = null
    }
}

/**
 * The frost over the status bar, fading in once [edge] reports scrolled content.
 * Place it over the paper, at the top.
 *
 * @param pinned how much is pinned at the top under the frost: the status bar, plus any row
 *   that stays put, like a sheet's header.
 */
@Composable
fun TopEdge(
    edge: TopEdgeState,
    modifier: Modifier = Modifier,
    state: GlassState? = LocalGlassState.current,
    pinned: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
    paper: Color = MaterialTheme.colorScheme.surface,
) {
    // Derived here rather than in the caller so scrolling only recomposes TopEdge when the
    // scrolled flag flips, instead of invalidating the root screen on every scroll pixel.
    val scrolled by remember(edge) { derivedStateOf { edge.scrolled } }
    val shownState = animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "top edge",
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(pinned + FadeLength)
            .edgeFrost(state, pinned, paper, shownState),
    )
}

// Full strength over what's pinned, then fading out over FadeLength: the blur thins while the
// mask fades its tint. Solid glass fades the paper colour instead.
@Composable
private fun Modifier.edgeFrost(
    state: GlassState?,
    pinned: Dp,
    paper: Color,
    shownState: State<Float>,
): Modifier {
    val fadeStart = pinned / (pinned + FadeLength)
    if (state == null || LocalOpaqueGlass.current) {
        val brush = remember(paper, fadeStart) {
            Brush.verticalGradient(0f to paper, fadeStart to paper, 1f to paper.copy(alpha = 0f))
        }
        return graphicsLayer { alpha = shownState.value }.background(brush)
    }
    val (startY, endY) = with(LocalDensity.current) { pinned.toPx() to (pinned + FadeLength).toPx() }
    val style = remember(paper, startY, endY, fadeStart, shownState) {
        val progressive = HazeProgressive.verticalGradient(LinearEasing, startY, 1f, endY, 0f)
        val mask = Brush.verticalGradient(0f to Color.Black, fadeStart to Color.Black, 1f to Color.Transparent)
        GlassDefaults.frost(paper).then {
            progressive(progressive)
            mask(mask)
            alpha(shownState.value)
        }
    }
    return hazeBlur(HazeInput.Sources(state.haze), style)
}
